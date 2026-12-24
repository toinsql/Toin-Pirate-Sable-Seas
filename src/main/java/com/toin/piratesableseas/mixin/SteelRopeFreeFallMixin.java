package com.toin.piratesableseas.mixin;

import com.toin.piratesableseas.anchor.AnchorBlockEntity;
import com.toin.piratesableseas.anchor.AnchorHeadBlockEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.object.rope.RopeHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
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
import org.joml.Vector3d;
import net.minecraft.world.phys.Vec3;

/** Keeps the native rope without a second joint at the head's block centre. */
@Mixin(value = ServerRopeStrand.class, remap = false)
public abstract class SteelRopeFreeFallMixin {
    @Shadow public abstract RopeAttachment getAttachment(RopeAttachmentPoint point);
    @Shadow public abstract void removeConstraints();
    @Unique private boolean sableseas$freeFalling;

    @Inject(method = "reattachConstraints", at = @At("HEAD"), cancellable = true)
    private void sableseas$omitAnchorCentreJoint(ServerLevel level, CallbackInfo callback) {
        RopeAttachment start = getAttachment(RopeAttachmentPoint.START);
        if (start != null && level.getBlockEntity(start.blockAttachment()) instanceof AnchorBlockEntity) {
            removeConstraints();
            callback.cancel();
        }
    }

    @Inject(method = "prePhysicsTick", at = @At("TAIL"))
    private void sableseas$followFallingHead(SubLevelPhysicsSystem physics, ServerLevel level,
            double timeStep, CallbackInfo callback) {
        RopeAttachment start = getAttachment(RopeAttachmentPoint.START);
        RopeAttachment end = getAttachment(RopeAttachmentPoint.END);
        if (start == null || end == null) return;
        ServerRopeStrand strand = (ServerRopeStrand) (Object) this;
        if (!(level.getBlockEntity(start.blockAttachment()) instanceof AnchorBlockEntity mount)) return;
        if (mount.getBehavior() != null && mount.getBehavior().getOwnedStrand() != strand) {
            // A ship that left the world can leave its cable behind. The next ship on the same plot would hang from both.
            physics.removeObject(strand);
            com.toin.piratesableseas.anchor.AnchorRope.stale++;
            return;
        }
        if (!(level.getBlockEntity(end.blockAttachment()) instanceof AnchorHeadBlockEntity head)) return;
        var body = Sable.HELPER.getContaining(level, end.blockAttachment());
        if (!(body instanceof ServerSubLevel headBody)) return;
        Vec3 local = head.getAttachmentPoint(end.blockAttachment(), head.getBlockState());
        if (mount.isPayingOut(level.getGameTime())) {
            Vector3d world = headBody.logicalPose().transformPosition(new Vector3d(local.x, local.y, local.z));
            // Tied to the world, the end still collides with the head. On the eye itself it shoved the head aside all the way down.
            world.y += 0.75;
            strand.setAttachment(RopeHandle.AttachmentPoint.END, world, null);
            sableseas$freeFalling = true;
        } else if (sableseas$freeFalling) {
            strand.setAttachment(RopeHandle.AttachmentPoint.END, new Vector3d(local.x, local.y, local.z), headBody);
            sableseas$freeFalling = false;
        }
    }
}
