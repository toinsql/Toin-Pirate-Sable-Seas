package com.toin.piratesableseas.compat.aeronautics;

import com.toin.piratesableseas.hull.HullDamageManager;
import com.toin.piratesableseas.navigation.Fittings;
import dev.ryanhcode.sable.api.physics.callback.BlockSubLevelCollisionCallback;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import net.minecraft.core.BlockPos;
import org.joml.Vector3d;

/** Native Sable contact callback. Leaves collision response and existing special callbacks intact. */
public final class HullCollisionCallback implements BlockSubLevelCollisionCallback {
    public static final HullCollisionCallback INSTANCE = new HullCollisionCallback();
    private HullCollisionCallback() {}
    private static double blow(net.minecraft.world.level.block.state.BlockState by) {
        if (Fittings.ram(by)) return com.toin.piratesableseas.hull.BreachMath.RAM;
        return Math.min(2, Math.max(0.2, Math.sqrt(Math.max(0, by.getBlock().getExplosionResistance()) / 3)));
    }
    @Override public CollisionResult sable$onCollision(BlockPos pos, BlockPos other, Vector3d normal, double speed) {
        try {
            var system = SubLevelPhysicsSystem.getCurrentlySteppingSystem();
            if (system != null && Math.abs(speed) > 2) {
                var level = system.getLevel();
                var struck = level.getBlockState(pos);
                double strength = other == null ? 1 : blow(level.getBlockState(other));
                // The ram takes the shock of its own blow.
                if (!Fittings.ram(struck)) level.getServer().execute(() -> HullDamageManager.impact(level, pos, other, speed, strength));
                if (other != null && !Fittings.ram(level.getBlockState(other))) {
                    double reverseStrength = blow(struck);
                    level.getServer().execute(() -> HullDamageManager.impact(level, other, pos, speed, reverseStrength));
                }
            }
        } catch (Throwable ignored) {}
        return CollisionResult.NONE;
    }
}
