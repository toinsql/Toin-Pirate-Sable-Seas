package com.toin.piratesableseas.mixin;

import com.toin.piratesableseas.anchor.AnchorBlockEntity;
import dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachment;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachmentPoint;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerRopeStrand;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps Simulated's rope while releasing its body-to-body damping during free fall. */
@Mixin(value = ServerRopeStrand.class, remap = false)
public abstract class SteelRopeFreeFallMixin {
    @Shadow private PhysicsConstraintHandle constraint;
    @Shadow public abstract RopeAttachment getAttachment(RopeAttachmentPoint point);
    @Unique private PhysicsConstraintHandle sableseas$configuredConstraint;
    @Unique private boolean sableseas$wasLowering;

    @Inject(method = "prePhysicsTick", at = @At("TAIL"), require = 0)
    private void sableseas$updateAnchorDamping(SubLevelPhysicsSystem system, ServerLevel level,
            double timeStep, CallbackInfo callback) {
        RopeAttachment start = getAttachment(RopeAttachmentPoint.START);
        if (start == null || !(level.getBlockEntity(start.blockAttachment()) instanceof AnchorBlockEntity anchor)
                || constraint == null || !constraint.isValid()) {
            sableseas$configuredConstraint = null;
            return;
        }
        boolean lowering = anchor.getAnchorState() == AnchorBlockEntity.State.LOWERING;
        if (constraint == sableseas$configuredConstraint && lowering == sableseas$wasLowering) return;
        double damping = lowering ? 0.0 : 0.25;
        for (ConstraintJointAxis axis : ConstraintJointAxis.LINEAR) {
            constraint.setMotor(axis, 0.0, 0.0, damping, false, 0.0);
        }
        sableseas$configuredConstraint = constraint;
        sableseas$wasLowering = lowering;
    }
}
