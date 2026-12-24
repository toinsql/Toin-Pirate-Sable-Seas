package com.toin.piratesableseas.mixin;

import com.toin.piratesableseas.anchor.AnchorBlockEntity;
import com.toin.piratesableseas.anchor.AnchorHeadBlockEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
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
        if (!(level.getBlockEntity(start.blockAttachment()) instanceof AnchorBlockEntity mount)
                || !(level.getBlockEntity(end.blockAttachment()) instanceof AnchorHeadBlockEntity head)) return;
        var body = Sable.HELPER.getContaining(level, end.blockAttachment());
        if (!(body instanceof ServerSubLevel headBody)) return;
        Vec3 local = head.getAttachmentPoint(end.blockAttachment(), head.getBlockState());
        ServerRopeStrand strand = (ServerRopeStrand) (Object) this;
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
        // Slack cable caught under the head can shoot it up like a cork, once in hundreds of drops. Nothing lifts an anchor that fast.
        RigidBodyHandle anchor = RigidBodyHandle.of(headBody);
        if (!anchor.isValid()) return;
        Vector3d speed = anchor.getLinearVelocity(new Vector3d()), ship = new Vector3d();
        if (Sable.HELPER.getContaining(level, start.blockAttachment()) instanceof ServerSubLevel hull) {
            RigidBodyHandle deck = RigidBodyHandle.of(hull);
            if (deck.isValid()) deck.getLinearVelocity(ship);
        }
        if (speed.y - ship.y > 10) anchor.addLinearAndAngularVelocity(ship.sub(speed), new Vector3d());
    }
}
