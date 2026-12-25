package com.toin.piratesableseas.flood;

import com.toin.piratesableseas.SableSeasConfig;
import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import com.toin.piratesableseas.hull.HullInteriorManager;
import com.toin.piratesableseas.hull.HullInteriorMap;
import com.toin.piratesableseas.hull.HullTransformMath;
import com.toin.piratesableseas.network.FloodSyncPayload;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server-thread flood state, isolated by dimension and persistent sublevel id. */
public final class ShipFloodManager {
    private static final Map<ServerLevel, Map<String, ShipFlood>> LEVELS = new WeakHashMap<>();

    private static final class ShipFlood {
        HullInteriorMap map;
        FloodGrid grid;
        boolean changed,lava;
        final double[] load=new double[4];
        int submergedFaces;
        long lastSeen;
        long nextWaterSound;
        byte[] sent;
        int sentRevision = -1;
        FloodGrid sentGrid;
        final com.toin.piratesableseas.hull.HullInteriorMap.SolidQuery solid;
        int minX, minY, minZ, sizeX, sizeY, sizeZ;
        double worldX, worldY, worldZ;
        final double[] pose = new double[10];
        final double[] previousRimPose = new double[10];
        long lastRimSample = Long.MIN_VALUE;
        boolean hasPose;
        final Set<UUID> receivers = new HashSet<>();
        boolean tooLargeReported;
        com.toin.piratesableseas.hull.HullCrestMask impactMask;
        long[] nextImpact;
        int impactCursor;
        final List<Pour> pours = new ArrayList<>();
        ShipFlood(ServerLevel level, HullInteriorMap map) {
            this.map = map;
            grid = new FloodGrid(map);
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            solid = (x, y, z) -> !level.hasChunk(x >> 4, z >> 4) || level.getBlockState(pos.set(x, y, z)).blocksMotion();
        }
    }
    private record Pour(long due, int x, int y, int z, float amount) {}

    private ShipFloodManager() {}
    public static double[] load(ServerLevel level,String id) {
        var s=LEVELS.getOrDefault(level,Map.of()).get(id);
        return s==null || !SableSeasConfig.floodingEnabled.get()?new double[4]:s.load.clone();
    }
    /** Part of the hold that is under water, from 0 to 1. */
    public static double share(ServerLevel level,String id) {
        var s=LEVELS.getOrDefault(level,Map.of()).get(id);
        return s==null?0:Math.min(1,s.grid.totalVolume()/(double)Math.max(1,s.map.interiorCount()));
    }
    public static boolean admits(ServerLevel level,String id,boolean lava) {
        var ship=LEVELS.getOrDefault(level,Map.of()).get(id);
        if(ship==null)return false;
        if(ship.lava!=lava){
            if(ship.grid.totalVolume()>0 || !ship.pours.isEmpty())return false;
            ship.lava=lava; ship.changed=true; ship.sent=null;
        }
        return true;
    }
    public static boolean molten(ServerLevel level,String id) {
        var s=LEVELS.getOrDefault(level,Map.of()).get(id);
        return s!=null && s.lava;
    }

    // One positional splash or leak at a time per ship, even for a long row of breaches.
    public static void ingressSound(ServerLevel level,String id,double[] world,boolean splash) {
        var ships=LEVELS.get(level);
        var ship=ships==null?null:ships.get(id);
        if(ship==null || level.getGameTime()<ship.nextWaterSound) return;
        ship.nextWaterSound=level.getGameTime()+(splash?22:34);
        level.playSound(null,world[0],world[1],world[2],
                ship.lava?net.minecraft.sounds.SoundEvents.LAVA_POP:splash?net.minecraft.sounds.SoundEvents.GENERIC_SPLASH:net.minecraft.sounds.SoundEvents.WATER_AMBIENT,
                net.minecraft.sounds.SoundSource.BLOCKS,splash?.46f:.67f,.84f+level.random.nextFloat()*.33f);
    }

    public static float addWater(ServerLevel level, String id, int x, int y, int z, float amount) {
        Map<String, ShipFlood> ships = LEVELS.get(level);
        ShipFlood ship = ships == null ? null : ships.get(id);
        if (ship == null) return 0;
        if(ship.lava)return 0;
        float added = ship.grid.add(x, y, z, amount);
        if (added > 0) ship.changed = true;
        return added;
    }

    public static float breach(ServerLevel l,String id,int x,int y,int z,float amount){
        var ship=LEVELS.getOrDefault(l,Map.of()).get(id);
        if(ship==null)return 0;
        float added=ship.grid.add(x,y,z,amount);
        ship.changed|=added>0;
        return added;
    }
    /** An iron bucket removes one unit. A partial scoop cools in the bucket without creating a lava source. */
    public static void removeLava(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e){
        if(!e.getItemStack().is(net.minecraft.world.item.Items.BUCKET) || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isShiftKeyDown() || e.getFace()==null || !p.mayBuild() || !p.serverLevel().mayInteract(p,e.getPos()))return;
        var level=p.serverLevel();
        var vessel=dev.ryanhcode.sable.Sable.HELPER.getContaining(level,e.getPos());
        if(vessel==null)return;
        String id=vessel.getUniqueId().toString();
        if(!molten(level,id))return;
        var ship=LEVELS.get(level).get(id);
        var cell=e.getPos().relative(e.getFace());
        float amount=FloodBucketMath.collect(ship.grid,ship.map,cell.getX(),cell.getY(),cell.getZ());
        if(amount<=0)return;
        ship.changed=true;
        if(amount>=1 && !p.hasInfiniteMaterials()){
            var filled=new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LAVA_BUCKET);
            e.getItemStack().shrink(1);
            if(e.getItemStack().isEmpty())p.setItemInHand(e.getHand(),filled);
            else if(!p.getInventory().add(filled))p.drop(filled,false);
        }
        level.playSound(null,p.blockPosition(),net.minecraft.sounds.SoundEvents.BUCKET_FILL_LAVA,
                net.minecraft.sounds.SoundSource.PLAYERS,1,1);
        e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        e.setCanceled(true);
    }
    public static boolean hasShip(ServerLevel level, String id) {
        Map<String, ShipFlood> ships = LEVELS.get(level);
        return ships != null && ships.containsKey(id);
    }

    /** Server-thread lookup in plot coordinates; never builds or copies a grid. */
    public static float levelAt(ServerLevel level, String id, int x, int y, int z) {
        Map<String, ShipFlood> ships = LEVELS.get(level);
        ShipFlood ship = ships == null ? null : ships.get(id);
        if (ship == null || !ship.map.isInterior(x, y, z)) return 0;
        return ship.grid.get(x, y, z);
    }

    /** Removes water from one cell; the next network update sends changed levels. */
    public static float drain(ServerLevel level, String shipId, int cellIndex, float amount) {
        Map<String, ShipFlood> ships = LEVELS.get(level);
        ShipFlood ship = ships == null ? null : ships.get(shipId);
        if (ship == null) return 0;
        float removed = ship.grid.drain(cellIndex, amount);
        if (removed > 0) ship.changed = true;
        return removed;
    }

    /** Pumps water out of the lowest part of the hold. Lava stays where it is. */
    public static float bail(ServerLevel level, String shipId, float amount) {
        ShipFlood ship = LEVELS.getOrDefault(level, Map.of()).get(shipId);
        if (ship == null || ship.lava) return 0;
        float removed = ship.grid.bail(amount);
        ship.changed |= removed > 0;
        return removed;
    }
    /** Lets water out of one cell, given in plot coordinates. */
    public static float drainAt(ServerLevel level, String shipId, int x, int y, int z, float amount) {
        ShipFlood ship = LEVELS.getOrDefault(level, Map.of()).get(shipId);
        if (ship == null || ship.lava || !ship.map.isInterior(x, y, z)) return 0;
        float removed = ship.grid.drain(ship.grid.index(x, y, z), amount);
        ship.changed |= removed > 0;
        return removed;
    }
    /** Whether that cell belongs to the dry inside of the hull. */
    public static boolean inside(ServerLevel level, String shipId, int x, int y, int z) {
        ShipFlood ship = LEVELS.getOrDefault(level, Map.of()).get(shipId);
        return ship != null && ship.map.isInterior(x, y, z);
    }

    /** Collects up to one cell-volume, including a partially filled neighbourhood. */
    public static boolean scoop(ServerLevel level, String shipId, int x, int y, int z) {
        return scoopVolume(level, shipId, x, y, z) > 0;
    }

    public static float scoopVolume(ServerLevel level, String shipId, int x, int y, int z) {
        Map<String, ShipFlood> ships = LEVELS.get(level);
        ShipFlood ship = ships == null ? null : ships.get(shipId);
        if (ship == null) return 0;
        if(ship.lava)return 0;
        float removed = FloodBucketMath.collect(ship.grid, ship.map, x, y, z);
        if (removed > 0) ship.changed = true;
        return removed;
    }

    /** Updates flood weight and returns the flotation available to the hull this tick. */
    public static FloodBuoyancyMath.Hydrostatics tick(ServerLevel level, Object subLevel, long gameTime) {
        if (!(subLevel instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel body)) return FloodBuoyancyMath.DRY;
        if (!SableSeasConfig.floodingEnabled.get() || SableSubLevelHandler.isRemoved(subLevel)) return FloodBuoyancyMath.DRY;
        try {
            String id = body.getUniqueId().toString();
            HullInteriorMap map = HullInteriorManager.getOrComputeFloodInterior(level, subLevel, gameTime);
            if (map == null) return FloodBuoyancyMath.DRY;
            Map<String, ShipFlood> ships = LEVELS.computeIfAbsent(level, ignored -> new HashMap<>());
            ShipFlood ship = ships.get(id);
            if (ship == null) {
                ship = new ShipFlood(level, map);
                restore(ship, FloodSavedData.get(level).get(id));
                ships.put(id, ship);
            } else if (ship.map != map) {
                FloodGrid next = new FloodGrid(map);
                next.load(FloodGrid.remap(ship.map, ship.grid.snapshot(), map));
                ship.grid = next;
                ship.map = map;
                ship.changed = true;
            }
            ship.lastSeen = gameTime;
            double[] pose = ship.pose;
            ship.hasPose = SableSubLevelHandler.getInteriorTransform(subLevel, pose);
            if (!ship.hasPose) return FloodBuoyancyMath.DRY;
            double[] center = new double[3];
            transform(pose, ((double) map.minX() + map.maxX() + 1) * 0.5,
                    ((double) map.minY() + map.maxY() + 1) * 0.5,
                    ((double) map.minZ() + map.maxZ() + 1) * 0.5, center);
            ship.worldX = center[0]; ship.worldY = center[1]; ship.worldZ = center[2];
            ShipFlood current = ship;
            for (var it = ship.pours.iterator(); it.hasNext();) {
                Pour pour = it.next();
                if (pour.due > gameTime) continue;
                float remaining = pour.amount;
                for (int y = pour.y; y <= map.maxY() && remaining > 0; y++) {
                    if (!map.isInterior(pour.x, y, pour.z) || level.getBlockState(BlockPos.containing(pour.x, y, pour.z)).blocksMotion()) break;
                    float added = ship.grid.add(pour.x, y, pour.z, remaining);
                    remaining -= added;
                    if (added > 0) ship.changed = true;
                }
                if(remaining<pour.amount && gameTime>=ship.nextWaterSound) {
                    transform(pose,pour.x+.5,pour.y+.5,pour.z+.5,center);
                    ingressSound(level,id,center,true);
                }
                it.remove();
            }
            // A dry hold far from everybody is looked at twice a second until something gets in.
            boolean rests = ship.grid.totalVolume() == 0 && ship.pours.isEmpty() && ship.submergedFaces == 0
                    && com.toin.piratesableseas.hull.SeaField.far(level, body);
            if (gameTime % (rests ? 10 : 2) == 0) {
                current.submergedFaces=0;
                double[] world = new double[3];
                double[] opening = new double[3];
                boolean[] wetOpening = {false};
                float volumeBefore = ship.grid.totalVolume();
                int revision = ship.grid.revision();
                HullInteriorMap.SolidQuery solid = ship.solid;
                // The structural map is replaced whenever a block opens or closes, and brings a new grid with it.
                ship.grid.freeze(solid);
                var sea = com.toin.piratesableseas.hull.SeaField.of(level, body);
                var crest = map.crestMask();
                if (ship.impactMask != crest) {
                    ship.impactMask = crest;
                    if (ship.nextImpact == null || ship.nextImpact.length != crest.rims().size()) ship.nextImpact = new long[crest.rims().size()];
                }
                int impacts = 0;
                double[] normal = new double[3];
                long elapsed = gameTime - ship.lastRimSample;
                int rimCount = crest.rims().size(), start = ship.impactCursor;
                for (int visited = 0; visited < rimCount && impacts < 8; visited++) {
                    int i = (start + visited) % rimCount;
                    ship.impactCursor = (i + 1) % rimCount;
                    if (gameTime < ship.nextImpact[i]) continue;
                    var rim = crest.rims().get(i);
                    double head = 0;
                    boolean molten = false;
                    // The middle first. With the sea well below it neither end of the edge is under water.
                    for (int point = 0; point < 3; point++) {
                        int sample = point == 0 ? 0 : point * 2 - 3;
                        double side = sample * 0.49;
                        transform(pose, rim.x() + rim.dx() * 0.04 + rim.dz() * side, rim.y(),
                                rim.z() + rim.dz() * 0.04 - rim.dx() * side, world);
                        if (sea.at(world[0], world[1], world[2])) {
                            head = Math.max(head, sea.y - world[1]);
                            molten = sea.lava;
                            if (point == 0 && sea.y - world[1] < -1.5) break;
                        }
                    }
                    if (head <= 0.01) continue;
                    if(!admits(level,id,molten))continue;
                    var overflow = WaveImpactMath.overflow(map, rim);
                    if (overflow != null) {
                        double receiver = WaveImpactMath.receivingSurface(map, solid, ship.grid::get, overflow);
                        head = WaveImpactMath.inflowHead(head, rim.y(), receiver);
                        if (head <= 0.01) continue;
                    }
                    transform(pose, rim.x() + rim.dx(), rim.y(), rim.z() + rim.dz(), normal);
                    transform(pose, rim.x(), rim.y(), rim.z(), world);
                    double nx = normal[0] - world[0], nz = normal[2] - world[2];
                    double vx = 0, vz = 0;
                    if (elapsed > 0 && elapsed <= 4) {
                        transform(ship.previousRimPose, rim.x(), rim.y(), rim.z(), normal);
                        vx = (world[0] - normal[0]) * 20 / elapsed;
                        vz = (world[2] - normal[2]) * 20 / elapsed;
                    }
                    var water = GerstnerOcean.getWaterFlowVelocity(level, world[0], world[2], gameTime, 0);
                    double speed = WaveImpactMath.impactSpeed(vx - water.x(), vz - water.z(), nx, nz);
                    ship.nextImpact[i] = gameTime + WaveImpactMath.COOLDOWN_TICKS; impacts++;
                    if (ship.pours.size() >= 256) continue;
                    var landing = speed > 0 ? WaveImpactMath.landing(map, solid, rim, head) : null;
                    if (landing != null && landing.interior()) {
                        ship.pours.add(new Pour(gameTime + Math.max(1, (long) Math.ceil(landing.time() * 20)),
                                landing.x(), landing.y(), landing.z(), WaveImpactMath.volume(head, SableSeasConfig.floodRate.get())));
                    } else if (overflow != null && !solid.isSolid(overflow.x(), overflow.y(), overflow.z())) {
                        // Water still spills over an open lip when the projected splash misses the deck.
                        double fall = Math.max(0, rim.y() - overflow.y());
                        long delay = Math.max(1, (long) Math.ceil(20 * Math.sqrt(2 * fall / WaveImpactMath.GRAVITY)));
                        float amount = WaveImpactMath.volume(Math.min(head, WaveImpactMath.RIM_OVERFLOW), SableSeasConfig.floodRate.get());
                        ship.pours.add(new Pour(gameTime + delay, overflow.x(), overflow.y(), overflow.z(), amount));
                    }
                }
                System.arraycopy(pose, 0, ship.previousRimPose, 0, pose.length);
                ship.lastRimSample = gameTime;
                ship.grid.step(solid,
                        (x, y, z) -> {
                            transform(pose, x + 0.5, y + 0.5, z + 0.5, world);
                            if (!sea.at(world[0], world[1], world[2])) return 0;
                            double head = Math.max(0, sea.y - (world[1] - 0.5));
                            if(head>0 && !admits(level,id,sea.lava))return 0;
                            if (head > .5) current.submergedFaces++;
                            if (head > 0 && !wetOpening[0]) {
                                System.arraycopy(world, 0, opening, 0, 3);
                                wetOpening[0] = true;
                            }
                            return head;
                        }, 0.1, SableSeasConfig.floodRate.get(), false);
                if(SableSeasConfig.displacement.get()){
                    double a=2*(pose[3]*pose[4]+pose[5]*pose[6]),b=1-2*(pose[3]*pose[3]+pose[5]*pose[5]);
                    double c=2*(pose[4]*pose[5]-pose[3]*pose[6]);
                    ship.grid.tilt(solid,a,b,c);
                }
                current.changed |= revision != ship.grid.revision();
                if (gameTime % 4 == 0 && wetOpening[0] && ship.grid.totalVolume() > volumeBefore + 0.00001f) {
                    ingressSound(level,id,opening,false);
                    double vx = ship.worldX - opening[0], vy = ship.worldY - opening[1], vz = ship.worldZ - opening[2];
                    double distance = Math.max(0.001, Math.sqrt(vx * vx + vy * vy + vz * vz));
                    for (int i = 0; i < 8; i++) level.sendParticles(ship.lava?net.minecraft.core.particles.ParticleTypes.LAVA:net.minecraft.core.particles.ParticleTypes.SPLASH,
                            opening[0], opening[1], opening[2], 0, vx / distance * 0.3,
                            vy / distance * 0.15 + 0.1, vz / distance * 0.3, 1);
                }
            }
            if (gameTime % 4 == 0) syncNearby(level, id, ship);
            double[] held = ship.grid.contents();
            double volume = held[0], cx = held[1], cy = held[2], cz = held[3];
            double massScale = SableSeasConfig.waterMassPerCell.get();
            double waterLoad = FloodBuoyancyMath.waterLoad(volume, massScale);
            double rho=(ship.lava?1.6:1)*massScale/1000;
            ship.load[0]=rho*volume; ship.load[1]=rho*cx;ship.load[2]=rho*cy;ship.load[3]=rho*cz;
            if (waterLoad > 0 && !SableSeasConfig.displacement.get()) {
                double[] world = new double[3];
                transform(pose, cx / volume, cy / volume, cz / volume, world);
                double waterMass = waterLoad * SableSubLevelHandler.floodHullMass(subLevel);
                SableSubLevelHandler.applyFloodWeight(level, subLevel, waterMass, world[0], world[1], world[2]);
            }
            if (gameTime % 100 == 0) {
                for (var entry : ships.entrySet()) {
                    ShipFlood s = entry.getValue();
                    if (s.changed) { FloodSavedData.get(level).put(entry.getKey(), snapshot(s)); s.changed = false; }
                }
                ships.entrySet().removeIf(e -> gameTime - e.getValue().lastSeen > 200);
            }
            return FloodBuoyancyMath.hydrostatics(volume, map.interiorCount(), massScale, waterLoad,ship.submergedFaces);
        } catch (Throwable ignored) {
            return FloodBuoyancyMath.DRY;
        }
    }

    public record DebugStatus(String id, int interiorCells, float volume, int openings) {}

    /** Closest active ship by distance to its oriented plot box. */
    public static String nearest(ServerLevel level, double x, double y, double z, double range) {
        Map<String, ShipFlood> ships = LEVELS.get(level);
        if (ships == null || !Double.isFinite(range) || range < 0) return null;
        String closest = null;
        double best = range * range;
        double[] local = new double[3];
        for (var entry : ships.entrySet()) {
            ShipFlood ship = entry.getValue();
            if (!ship.hasPose || ship.map.interiorCount() == 0 || level.getGameTime() - ship.lastSeen > 2) continue;
            double[] p = ship.pose;
            HullTransformMath.worldToLocal(x, y, z, p[0], p[1], p[2], p[3], p[4], p[5], p[6], local);
            HullInteriorMap m = ship.map;
            double dx = outside(local[0], m.minX() * p[7], ((double) m.maxX() + 1) * p[7]);
            double dy = outside(local[1], m.minY() * p[8], ((double) m.maxY() + 1) * p[8]);
            double dz = outside(local[2], m.minZ() * p[9], ((double) m.maxZ() + 1) * p[9]);
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance <= best) { closest = entry.getKey(); best = distance; }
        }
        return closest;
    }

    private static double outside(double value, double a, double b) {
        return Math.max(0, Math.max(Math.min(a, b) - value, value - Math.max(a, b)));
    }

    public static boolean fill(ServerLevel level, String id, float amount) {
        Map<String, ShipFlood> ships = LEVELS.get(level);
        ShipFlood ship = ships == null ? null : ships.get(id);
        if (ship == null) return false;
        ship.grid.fill(amount);
        ship.changed = true;
        return true;
    }

    public static DebugStatus status(ServerLevel level, String id) {
        Map<String, ShipFlood> ships = LEVELS.get(level);
        ShipFlood ship = ships == null ? null : ships.get(id);
        if (ship == null) return null;
        int openings = ship.grid.countOpenings(ship.solid);
        return new DebugStatus(id, ship.map.interiorCount(), ship.grid.totalVolume(), openings);
    }

    public static void unload(ServerLevel level) {
        Map<String, ShipFlood> ships = LEVELS.remove(level);
        if (ships != null) for (var entry : ships.entrySet())
            if (entry.getValue().changed) FloodSavedData.get(level).put(entry.getKey(), snapshot(entry.getValue()));
    }

    /** Existing ships are sent on login; ships loaded later are sent when they become nearby. */
    public static void syncPlayer(ServerPlayer player) {
        Map<String, ShipFlood> ships = LEVELS.get(player.serverLevel());
        if (ships == null) return;
        for (var entry : ships.entrySet()) {
            ShipFlood ship = entry.getValue();
            if (!near(player, ship)) continue;
            FloodSavedData.Snapshot data = snapshot(ship);
            if (data.levels().length > FloodSyncPayload.MAX_CELLS) continue;
            try {
                PacketDistributor.sendToPlayer(player, payload(entry.getKey(), data, true, new int[0], data.levels()));
                // The next periodic update sends a full snapshot as well if bounds changed.
                if (sameBounds(ship, data)) ship.receivers.add(player.getUUID());
            } catch (Throwable ignored) { ship.receivers.remove(player.getUUID()); }
        }
    }

    private static void syncNearby(ServerLevel level, String id, ShipFlood ship) {
        Set<UUID> audience = new HashSet<>();
        for (ServerPlayer player : level.players()) if (near(player, ship)) audience.add(player.getUUID());
        HullInteriorMap m = ship.map;
        int cells = (m.maxX() - m.minX() + 1) * (m.maxY() - m.minY() + 1) * (m.maxZ() - m.minZ() + 1);
        if (cells > FloodSyncPayload.MAX_CELLS) {
            if (!ship.tooLargeReported) {
                com.mojang.logging.LogUtils.getLogger().warn("Flood sync skipped for ship {}: {} cells exceeds {}",
                        id, cells, FloodSyncPayload.MAX_CELLS);
                ship.tooLargeReported = true;
            }
            ship.sent = null;
            ship.receivers.clear();
            return;
        }
        // Nothing to send while the water is still and the same players are watching.
        if (audience.isEmpty()) { ship.receivers.clear(); ship.sent = null; return; }
        if (ship.sent != null && ship.sentRevision == ship.grid.revision() && ship.sentGrid == ship.grid
                && audience.equals(ship.receivers)) return;
        ship.sentRevision = ship.grid.revision();
        ship.sentGrid = ship.grid;
        FloodSavedData.Snapshot data = snapshot(ship);
        byte[] values = data.levels();
        ship.tooLargeReported = false;
        boolean reset = !sameBounds(ship, data) || ship.sent == null;
        int[] indices = new int[64];
        byte[] changedValues = new byte[64];
        int count = 0;
        // Water in a rolling hold never comes to rest. Less than a centimetre waits for the next full round.
        int least = level.getGameTime() % 40 == 0 ? 1 : 3;
        byte[] shown = values;
        boolean left = false;
        if (!reset) {
            shown = ship.sent.clone();
            for (int i = 0; i < values.length; i++) {
                int now = values[i] & 255, last = shown[i] & 255;
                if (now == last) continue;
                if (Math.abs(now - last) < least && now != 0 && last != 0) { left = true; continue; }
                if (count == indices.length) {
                    indices = Arrays.copyOf(indices, count * 4);
                    changedValues = Arrays.copyOf(changedValues, count * 4);
                }
                indices[count] = i;
                shown[i] = changedValues[count++] = values[i];
            }
            if (left) ship.sentRevision = -1;
        }
        FloodSyncPayload full = payload(id, data, true, new int[0], values);
        FloodSyncPayload delta = count == 0 ? null : payload(id, data, false,
                Arrays.copyOf(indices, count), Arrays.copyOf(changedValues, count));
        Set<UUID> nearby = new HashSet<>();
        for (ServerPlayer player : level.players()) {
            if (!near(player, ship)) continue;
            UUID playerId = player.getUUID();
            nearby.add(playerId);
            try {
                if (reset || !ship.receivers.contains(playerId)) PacketDistributor.sendToPlayer(player, full);
                else if (delta != null) PacketDistributor.sendToPlayer(player, delta);
                ship.receivers.add(playerId);
            } catch (Throwable ignored) { ship.receivers.remove(playerId); }
        }
        ship.receivers.retainAll(nearby);
        ship.sent = shown;
        ship.minX = data.minX(); ship.minY = data.minY(); ship.minZ = data.minZ();
        ship.sizeX = data.sizeX(); ship.sizeY = data.sizeY(); ship.sizeZ = data.sizeZ();
    }

    private static boolean sameBounds(ShipFlood ship, FloodSavedData.Snapshot data) {
        return ship.minX == data.minX() && ship.minY == data.minY() && ship.minZ == data.minZ()
                && ship.sizeX == data.sizeX() && ship.sizeY == data.sizeY() && ship.sizeZ == data.sizeZ();
    }

    private static boolean near(ServerPlayer player, ShipFlood ship) {
        Vec3 position = player.position();
        try { position = dev.ryanhcode.sable.Sable.HELPER.projectOutOfSubLevel(player.serverLevel(), position); }
        catch (Throwable ignored) {}
        double x = position.x - ship.worldX, y = position.y - ship.worldY, z = position.z - ship.worldZ;
        return x * x + y * y + z * z <= 128.0 * 128.0;
    }

    private static FloodSyncPayload payload(String id, FloodSavedData.Snapshot data,
            boolean full, int[] indices, byte[] values) {
        return new FloodSyncPayload(id, data.minX(), data.minY(), data.minZ(), data.sizeX(), data.sizeY(),
                data.sizeZ(), full, indices, values,data.lava());
    }

    private static void transform(double[] p, double x, double y, double z, double[] out) {
        HullTransformMath.localToWorld(x * p[7], y * p[8], z * p[9], p[0], p[1], p[2], p[3], p[4], p[5], p[6], out);
    }

    private static FloodSavedData.Snapshot snapshot(ShipFlood ship) {
        HullInteriorMap m = ship.map;
        byte[] bytes = ship.grid.bytes();
        return new FloodSavedData.Snapshot(m.minX(), m.minY(), m.minZ(), m.maxX() - m.minX() + 1,
                m.maxY() - m.minY() + 1, m.maxZ() - m.minZ() + 1, bytes,ship.lava);
    }

    private static void restore(ShipFlood ship, FloodSavedData.Snapshot saved) {
        if (saved == null) return;
        ship.lava=saved.lava();
        HullInteriorMap m = ship.map;
        for (int y = m.minY(); y <= m.maxY(); y++) for (int z = m.minZ(); z <= m.maxZ(); z++)
            for (int x = m.minX(); x <= m.maxX(); x++) {
                int a = x - saved.minX(), b = y - saved.minY(), c = z - saved.minZ();
                if (a < 0 || b < 0 || c < 0 || a >= saved.sizeX() || b >= saved.sizeY() || c >= saved.sizeZ()
                        || !m.isInterior(x, y, z)) continue;
                int i = (b * saved.sizeZ() + c) * saved.sizeX() + a;
                ship.grid.set(x, y, z, (saved.levels()[i] & 255) / 255.0f);
            }
    }
}
