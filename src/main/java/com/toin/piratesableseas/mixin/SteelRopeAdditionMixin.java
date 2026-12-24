package com.toin.piratesableseas.mixin;

import com.toin.piratesableseas.anchor.AnchorRope;
import dev.ryanhcode.sable.api.physics.object.rope.RopePhysicsObject;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The anchor cable enters the physics with the radius it was tuned for, since its weight follows the radius. */
@Mixin(value = RopePhysicsObject.class, remap = false)
public abstract class SteelRopeAdditionMixin {
    @Shadow @Final @Mutable protected double collisionRadius;

    @Inject(method = "onAddition", at = @At("HEAD"))
    private void sableseas$keepAnchorCable(SubLevelPhysicsSystem physics, CallbackInfo callback) {
        if (AnchorRope.radius > 0 && AnchorRope.holds((RopePhysicsObject) (Object) this, physics.getLevel()))
            collisionRadius = AnchorRope.thin > 0 ? AnchorRope.thin : AnchorRope.radius;
    }
}
