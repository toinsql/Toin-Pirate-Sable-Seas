package com.toin.piratesableseas.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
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

/** Water thrown away as a projectile; impacts never place or create fluid. */
public final class ThrownWaterEntity extends ThrowableProjectile {
    public ThrownWaterEntity(EntityType<? extends ThrownWaterEntity> type, Level level) { super(type, level); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
    @Override protected double getDefaultGravity() { return 0.06; }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide && isAlive()) {
            Vec3 motion = getDeltaMovement();
            for (int i = 0; i < 12; i++) {
                double t = i / 12.0;
                double spread = 0.025 + tickCount * 0.003;
                level().addParticle(ParticleTypes.SPLASH,
                        getX() - motion.x * t, getY() - motion.y * t, getZ() - motion.z * t,
                        motion.x * 0.15 + random.nextGaussian() * spread,
                        motion.y * 0.15 + random.nextGaussian() * spread,
                        motion.z * 0.15 + random.nextGaussian() * spread);
            }
        }
    }

    @Override protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel server)) return;
        Vec3 point = hit.getLocation();
        server.sendParticles(ParticleTypes.SPLASH, point.x, point.y, point.z, 20, 0.25, 0.15, 0.25, 0.1);
        server.playSound(null, point.x, point.y, point.z, SoundEvents.GENERIC_SPLASH, SoundSource.NEUTRAL, 1.0f, 1.0f);
        BlockPos pos = hit instanceof BlockHitResult block ? block.getBlockPos() : BlockPos.containing(point);
        extinguish(server, pos);
        for (Direction direction : Direction.values()) extinguish(server, pos.relative(direction));
        discard();
    }

    private static void extinguish(ServerLevel level, BlockPos pos) {
        if (level.getBlockState(pos).is(Blocks.FIRE)) level.removeBlock(pos, false);
    }
}
