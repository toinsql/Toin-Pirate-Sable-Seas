package com.toin.piratesableseas.client;

import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import com.toin.piratesableseas.hull.HullInteriorManager;
import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.UUID;

/** Client-only wake sources. No world displacement, packets, particles or additional draw calls. */
final class OceanTrails {
    static final TrailField FIELD = new TrailField();
    private static final HashMap<UUID, TrailField.Track> tracks = new HashMap<>();
    private static final org.joml.Vector3d edge = new org.joml.Vector3d();
    private static ClientLevel world;
    private static long simulationTick;
    private static long previous = Long.MIN_VALUE;

    static void tick(Minecraft mc, java.util.List<Object> ships) {
        ClientLevel level = mc.level;
        long now = level == null ? 0 : level.getGameTime();
        if (level != world) {
            tracks.clear();
            FIELD.begin(0,0);
            world = level;
            previous = Long.MIN_VALUE;
        }
        if (level == null || level.dimension() != Level.OVERWORLD || previous == now) return;
        // Client game time is periodically corrected by the server, including backwards.
        // Use a monotonic age for trail samples so a correction never erases the entire wake.
        previous = now;
        simulationTick++;
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        // The sea reads this picture once per full reading, and never further out than its two finer meshes and the foam go.
        boolean paint = simulationTick % Quality.now().seaTicks() == 0;
        int reach = Math.max(com.toin.piratesableseas.SableSeasConfig.Resolved.midRadius(),com.toin.piratesableseas.SableSeasConfig.Resolved.foamDistance())+24;
        int eyeX = (int)Math.floor(camera.x), eyeZ = (int)Math.floor(camera.z);
        if (paint) FIELD.begin(eyeX,eyeZ,reach);
        for (Object raw : ships) {
            if (!(raw instanceof ClientSubLevel ship) || SableSubLevelHandler.isRemoved(ship)) continue;
            var pose = ship.logicalPose();
            var center = pose.position();
            double x = center.x(), z = center.z();
            if (!near(camera,x,z) || !GerstnerOcean.isWaveColumn(level,x,z)) continue;
            double y = GerstnerOcean.getVisualSurfaceHeight(level,x,z,now,1);
            var box = ship.boundingBox();
            if (box.minY() > y+.45 || box.maxY() < y-.45) continue;
            // Reuse the cached hull mask. Masts and yards above the water do not widen the wake.
            var map = HullInteriorManager.getOrCompute(level,ship,now);
            if (map == null) continue;
            double local = pose.transformPositionInverse(new Vec3(x,y,z)).y;
            double loX = Double.POSITIVE_INFINITY, loZ = loX, hiX = -loX, hiZ = -loX;
            for (var b : map.renderBoxes()) {
                if (b.minY() > local+.5 || b.maxY() < local-.5) continue;
                loX = Math.min(loX,b.minX()); hiX = Math.max(hiX,b.maxX());
                loZ = Math.min(loZ,b.minZ()); hiZ = Math.max(hiZ,b.maxZ());
            }
            // Flat rafts without a dry volume have no render boxes.
            double beam = loX <= hiX ? Math.min(hiX-loX,hiZ-loZ)*.5
                    : Math.min(map.maxX()-map.minX()+1, map.maxZ()-map.minZ()+1)*.5;
            var track = move(ship.getUniqueId(),simulationTick,x,z,beam,1);
            if (track == null) continue;
            MarineAudio.vessel(camera,ship.getUniqueId(),x,y,z,beam,track,true);
            float strength = track.contactStrength();
            if (strength <= 0 || !paint) continue;
            double half = Math.max(box.maxX()-box.minX(),box.maxZ()-box.minZ());
            if (Math.abs(camera.x-x) > reach+half || Math.abs(camera.z-z) > reach+half) continue;
            // Project the already extracted outer rim to the waterline, not the deck or the yards.
            var rims = map.crestMask().rims();
            int stride = Math.max(1,(rims.size()+255)/256);
            for (int i=0; i<rims.size(); i+=stride) {
                var rim = rims.get(i);
                edge.set(rim.x()+.36*rim.dx(),local,rim.z()+.36*rim.dz());
                pose.transformPosition(edge);
                float broken = (float)(.85 + .15*Math.sin(1.8*edge.x+2.1*edge.z+.09*simulationTick));
                FIELD.contact(edge.x,edge.z,strength*broken);
            }
        }
        for (var entity : level.entitiesForRendering()) {
            boolean boat = entity instanceof Boat;
            if (!boat && !(entity instanceof Player)) continue;
            if (entity.isPassenger() || entity.isSpectator() || !entity.isAlive()) continue;
            double x = entity.getX(), z = entity.getZ();
            if (!near(camera,x,z) || !GerstnerOcean.isWaveColumn(level,x,z)) continue;
            double sea = GerstnerOcean.getVisualSurfaceHeight(level,x,z,now,1);
            if (entity.getY() > sea+.3 || entity.getBoundingBox().maxY < sea-.25
                    || HullInteriorQuery.isDryInterior(level,x,entity.getY()+.1,z)) continue;
            var track=move(entity.getUUID(),simulationTick,x,z,boat?.72:.3,boat?.88:.42);
            if (boat && track!=null) MarineAudio.vessel(camera,entity.getUUID(),x,sea,z,.72,track,false);
        }
        if (!paint) return;
        tracks.values().removeIf(track -> !track.draw(FIELD,simulationTick));
        com.toin.piratesableseas.water.LiveWater.foam(level,FIELD::cell,eyeX-reach,eyeZ-reach,eyeX+reach,eyeZ+reach);
    }

    private static boolean near(Vec3 camera, double x, double z) {
        return Math.abs(camera.x-x) < 112 && Math.abs(camera.z-z) < 112;
    }

    private static TrailField.Track move(UUID id, long now, double x, double z, double beam, double power) {
        if (tracks.size() >= 32 && !tracks.containsKey(id)) return null;
        var track = tracks.computeIfAbsent(id, k -> new TrailField.Track());
        track.move(now,x,z,beam,power);
        return track;
    }
}
