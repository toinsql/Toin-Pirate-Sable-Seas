package com.toin.piratesableseas.mixin;

import com.toin.piratesableseas.SableSeasConfig;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Create Deep Seas floats the same hulls on a flat sea and brakes them against the water. Sable Seas already
 * solves both, so only its forces are dropped; its afloat state keeps feeding its sails, oars and engines.
 */
@Pseudo
@Mixin(targets = "com.maxenonyme.highseas.BoatBuoyancySystem", remap = false)
public abstract class DeepSeasBuoyancyMixin {
    @Unique private static boolean sableseas$owns() { return SableSeasConfig.displacement.get(); }

    @Redirect(method = "apply", at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/api/physics/handle/RigidBodyHandle;applyImpulseAtPoint(Lorg/joml/Vector3dc;Lorg/joml/Vector3dc;)V"), remap = false, require = 0)
    private static void sableseas$lift(RigidBodyHandle body, Vector3dc point, Vector3dc impulse) {
        if (!sableseas$owns()) body.applyImpulseAtPoint(point, impulse);
    }

    @Redirect(method = "apply", at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/api/physics/handle/RigidBodyHandle;applyLinearImpulse(Lorg/joml/Vector3dc;)V"), remap = false, require = 0)
    private static void sableseas$drag(RigidBodyHandle body, Vector3dc impulse) {
        if (!sableseas$owns()) body.applyLinearImpulse(impulse);
    }

    @Redirect(method = "apply", at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/api/physics/handle/RigidBodyHandle;addLinearAndAngularVelocity(Lorg/joml/Vector3dc;Lorg/joml/Vector3dc;)V"), remap = false, require = 0)
    private static void sableseas$righting(RigidBodyHandle body, Vector3dc linear, Vector3dc angular) {
        if (!sableseas$owns()) body.addLinearAndAngularVelocity(linear, angular);
    }
}
