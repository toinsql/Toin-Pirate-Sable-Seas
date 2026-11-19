package com.toin.piratesableseas.compat.aeronautics;

import com.toin.piratesableseas.hull.HullDamageManager;
import dev.ryanhcode.sable.api.physics.callback.BlockSubLevelCollisionCallback;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import net.minecraft.core.BlockPos;
import org.joml.Vector3d;

/** Native Sable contact callback. Leaves collision response and existing special callbacks intact. */
public final class HullCollisionCallback implements BlockSubLevelCollisionCallback {
    public static final HullCollisionCallback INSTANCE = new HullCollisionCallback();
    private HullCollisionCallback() {}
    @Override public CollisionResult sable$onCollision(BlockPos pos, BlockPos other, Vector3d normal, double speed) {
        try {
            var system = SubLevelPhysicsSystem.getCurrentlySteppingSystem();
            if (system != null && Math.abs(speed) > 2) {
                var level = system.getLevel();
                double strength = other == null ? 1 : Math.min(2, Math.max(0.2, Math.sqrt(Math.max(0, level.getBlockState(other).getBlock().getExplosionResistance()) / 3)));
                level.getServer().execute(() -> HullDamageManager.impact(level, pos, other, speed, strength));
                if (other != null) {
                    double reverseStrength = Math.min(2, Math.max(0.2, Math.sqrt(Math.max(0, level.getBlockState(pos).getBlock().getExplosionResistance()) / 3)));
                    level.getServer().execute(() -> HullDamageManager.impact(level, other, pos, speed, reverseStrength));
                }
            }
        } catch (Throwable ignored) {}
        return CollisionResult.NONE;
    }
}
