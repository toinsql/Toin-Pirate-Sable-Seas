package com.toin.piratesableseas.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Invisible authoritative bucket parcel; custom spray is rendered separately. */
public final class ThrownWaterEntity extends ThrowableProjectile {
    private float floodVolume = 1;
    public ThrownWaterEntity(EntityType<? extends ThrownWaterEntity> type, Level level) { super(type, level); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
    @Override protected double getDefaultGravity() { return 0.06; }
    @Override protected boolean canHitEntity(net.minecraft.world.entity.Entity entity) { return false; }
    public void setFloodVolume(float volume) { floodVolume = com.toin.piratesableseas.flood.BucketPourMath.volume(volume); }
    @Override protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("FloodVolume", floodVolume);
    }
    @Override protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setFloodVolume(tag.contains("FloodVolume") ? tag.getFloat("FloodVolume") : 1);
    }

    @Override public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server && isAlive()) {
            if (tickCount > 100) { discard(); return; }
            if (!com.toin.piratesableseas.hull.HullInteriorQuery.isDryInterior(server, getX(), getY(), getZ())
                    && com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.floodWaterSurface(server, getX(), getY(), getZ(), server.getGameTime()) >= getY()) discard();
        }
    }

    @Override protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel server)) return;
        Vec3 point = position();
        if (!com.toin.piratesableseas.hull.HullInteriorQuery.isDryInterior(server, point.x, point.y, point.z)
                && com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.floodWaterSurface(server, point.x, point.y, point.z, server.getGameTime()) >= point.y) {
            discard(); return;
        }
        server.playSound(null, point.x, point.y, point.z, SoundEvents.GENERIC_SPLASH, SoundSource.NEUTRAL, 1.0f, 1.0f);
        BlockPos pos = hit instanceof BlockHitResult block ? block.getBlockPos() : BlockPos.containing(point);
        if (hit instanceof BlockHitResult block) {
            BlockPos target = pos.relative(block.getDirection());
            if (!server.getFluidState(target).is(net.minecraft.tags.FluidTags.WATER)) {
                float remaining = floodVolume;
                try {
                    var ship = dev.ryanhcode.sable.Sable.HELPER.getContaining(server, pos);
                    if (ship != null) remaining -= com.toin.piratesableseas.flood.ShipFloodManager.addWater(server,
                            ship.getUniqueId().toString(), target.getX(), target.getY(), target.getZ(), remaining);
                } catch (Throwable ignored) {}
                if (remaining > 0) com.toin.piratesableseas.flood.SurfaceFloodData.add(server, target, remaining);
            }
        } else com.toin.piratesableseas.flood.SurfaceFloodData.add(server, BlockPos.containing(point), floodVolume);
        extinguish(server, pos);
        for (Direction direction : Direction.values()) extinguish(server, pos.relative(direction));
        discard();
    }

    private static void extinguish(ServerLevel level, BlockPos pos) {
        if (level.getBlockState(pos).is(Blocks.FIRE)) level.removeBlock(pos, false);
    }
}
