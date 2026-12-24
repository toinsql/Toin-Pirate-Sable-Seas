package com.toin.piratesableseas.hull;

import com.toin.piratesableseas.SableSeasConfig;
import com.toin.piratesableseas.navigation.Fittings;
import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import com.toin.piratesableseas.flood.ShipFloodManager;
import com.toin.piratesableseas.network.HullDamagePayload;
import com.toin.piratesableseas.network.HullLeakPayload;
import com.toin.piratesableseas.registry.ModItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class HullDamageManager {
    private HullDamageManager() {}
    public static void impact(ServerLevel level, BlockPos pos, BlockPos other, double speed, double strength) {
        if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) return;
        var state = level.getBlockState(pos);
        double hardness = state.getDestroySpeed(level, pos), resistance = state.getBlock().getExplosionResistance();
        if (!state.blocksMotion() || !BreachMath.punctures(hardness, resistance, speed, strength)) return;
        // Rope fenders give way before the planks do.
        if (Fittings.fended(level, pos) && !BreachMath.punctures(hardness, resistance, speed, strength * BreachMath.FENDER)) return;
        var data=HullDamageData.get(level);
        long now=level.getGameTime();
        if (now-data.lastImpact.getOrDefault(pos.asLong(),-100L)<12) return;
        if (puncture(level,pos,null,true)) {
            if(data.lastImpact.size()>=HullDamageData.LIMIT) data.lastImpact.clear();
            data.lastImpact.put(pos.asLong(),now);
        }
    }

    /** Debug uses the same saved/synced damage as impacts, bypassing only impact strength. */
    public static boolean puncture(ServerLevel level, BlockPos pos, Direction preferredFace, boolean reopen) {
        if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) return false;
        var state = level.getBlockState(pos);
        if (!state.blocksMotion()) return false;
        try {
            var ship = dev.ryanhcode.sable.Sable.HELPER.getContaining(level, pos);
            if (ship == null) return false;
            HullDamageData data = HullDamageData.get(level);
            var previous = data.damage.get(pos.asLong());
            if (previous != null) {
                if (!reopen || !previous.shipId().equals(ship.getUniqueId().toString())) return false;
                data.put(previous.reopen());
                return true;
            }
            if (data.damage.size() >= HullDamageData.LIMIT) return false;
            var map = HullInteriorManager.getOrComputeFloodInterior(level, ship, level.getGameTime());
            if (map == null) return false;
            // At corners, try the clicked axis first (from either inside or outside).
            Direction[] faces = preferredFace != null && preferredFace.getAxis().isHorizontal()
                    ? new Direction[]{preferredFace, preferredFace.getOpposite(), preferredFace.getClockWise(), preferredFace.getCounterClockWise()}
                    : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
            for (Direction outside : faces) {
                BlockPos inside = pos.relative(outside.getOpposite()), exterior = pos.relative(outside);
                if (!map.isInterior(inside.getX(), inside.getY(), inside.getZ()) || map.isInterior(exterior.getX(), exterior.getY(), exterior.getZ())) continue;
                data.put(new HullDamageData.Damage(pos.asLong(), ship.getUniqueId().toString(), outside, 0, BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString()));
                double[] p = new double[10], world = new double[3];
                if (SableSubLevelHandler.getInteriorTransform(ship, p)) {
                    transform(p, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, world);
                    level.playSound(null, world[0], world[1], world[2], state.getSoundType().getBreakSound(), SoundSource.BLOCKS, 0.8f, 0.8f);
                }
                return true; // Only the contacted block, never a radius of artificial damage.
            }
        } catch (Throwable ignored) {}
        return false;
    }
    public static void projectile(ProjectileImpactEvent event) {
        if (!(event.getProjectile().level() instanceof ServerLevel level) || !(event.getRayTraceResult() instanceof BlockHitResult hit)
                || event.getProjectile() instanceof com.toin.piratesableseas.entity.ThrownWaterEntity) return;
        var projectile = event.getProjectile();
        double strength = projectile instanceof ThrownTrident ? 0.9 : projectile instanceof AbstractArrow ? 0.35
                : projectile instanceof ThrowableItemProjectile ? 0.025 : Math.min(2, Math.max(0.25, projectile.getBbWidth() * projectile.getBbHeight() * 4));
        impact(level, hit.getBlockPos(), null, projectile.getDeltaMovement().length() * 20, strength);
    }
    public static void edited(BlockEvent event) {
        if (event.getLevel() instanceof ServerLevel level) HullDamageData.get(level).remove(event.getPos().asLong());
    }
    public static void repair(PlayerInteractEvent.RightClickBlock event) {
        boolean thermal=event.getItemStack().is(NavalParts.PATCH.get());
        if (!thermal && !event.getItemStack().is(ModItems.REPAIR_PLANK.get())) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var level = player.serverLevel(); var data = HullDamageData.get(level);
        var d = data.damage.get(event.getPos().asLong()); Direction face = event.getFace();
        if (d == null || (face != d.outside() && face != d.outside().getOpposite()) || d.patched(face)
                || !player.mayUseItemAt(event.getPos(), face, event.getItemStack()) || !level.mayInteract(player, event.getPos())) return;
        if (!thermal && (ShipFloodManager.molten(level,d.shipId()) || level.getBlockState(event.getPos()).is(HullShape.THERMAL)))return;
        data.put(d.repair(face,thermal));
        if (!player.hasInfiniteMaterials()) event.getItemStack().shrink(1);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1, 0.85f);
        player.swing(event.getHand(), true);
        event.setCancellationResult(InteractionResult.SUCCESS); event.setCanceled(true);
    }
    public static void sync(ServerPlayer player) {
        var data = HullDamageData.get(player.serverLevel());
        PacketDistributor.sendToPlayer(player, new HullDamagePayload(List.copyOf(data.damage.values())));
        data.receivers.add(player.getUUID());
    }
    public static void tick(ServerLevel level) {
        HullDamageData data = HullDamageData.get(level);
        if (level.getGameTime() % 4 == 0) {
            boolean changed = data.syncedRevision != data.revision;
            for (ServerPlayer player : level.players()) if (changed || !data.receivers.contains(player.getUUID())) sync(player);
            data.syncedRevision = data.revision;
            data.receivers.removeIf(id -> level.players().stream().noneMatch(player -> player.getUUID().equals(id)));
        }
        if (level.getGameTime() % 6 == 0 && SableSeasConfig.floodingEnabled.get()) {
            for (var d : List.copyOf(data.damage.values())) {
                BlockPos pos = BlockPos.of(d.pos());
                if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) continue;
                if (!BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString().equals(d.blockId())) { data.remove(d.pos()); continue; }
                if (!d.leaks()) continue;
                try {
                    var ship = dev.ryanhcode.sable.Sable.HELPER.getContaining(level, pos);
                    if (ship == null || !ship.getUniqueId().toString().equals(d.shipId())) continue;
                    double[] p = new double[10], world = new double[3];
                    if (!SableSubLevelHandler.getInteriorTransform(ship, p)) continue;
                    Direction out = d.outside();
                    transform(p, pos.getX() + 0.5 + out.getStepX() * 0.54, pos.getY() + 0.5, pos.getZ() + 0.5 + out.getStepZ() * 0.54, world);
                    double head = SableSubLevelHandler.floodWaterSurface(level, world[0], world[1], world[2], level.getGameTime()) - world[1];
                    if (!Double.isFinite(head) || head <= 0) continue;
                    if(!ShipFloodManager.admits(level,d.shipId(),NavalPhysics.surface(level,world[0],world[1],world[2]).lava()))continue;
                    BlockPos inside = pos.relative(out.getOpposite());
                    float added = ShipFloodManager.breach(level, d.shipId(), inside.getX(), inside.getY(), inside.getZ(), BreachMath.inflow(head, SableSeasConfig.floodRate.get()*(1+.45*d.grade())));
                    if (added <= 0) continue;
                    ShipFloodManager.ingressSound(level,d.shipId(),world,false);
                    if(ShipFloodManager.molten(level,d.shipId()))continue;
                    var leak = new HullLeakPayload(d.shipId(), d.pos(), (float) Math.min(head, 4));
                    for (ServerPlayer player : level.players()) {
                        if (player.distanceToSqr(world[0], world[1], world[2]) < 128 * 128)
                            PacketDistributor.sendToPlayer(player, leak);
                    }
                } catch (Throwable ignored) {}
            }
        }
    }
    private static void transform(double[] p, double x, double y, double z, double[] out) {
        HullTransformMath.localToWorld(x * p[7], y * p[8], z * p[9], p[0], p[1], p[2], p[3], p[4], p[5], p[6], out);
    }
}
