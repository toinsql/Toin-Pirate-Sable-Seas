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
        if (!(level.getBlockEntity(end.blockAttachment()) instanceof AnchorHeadBlockEntity head)) return;
        var body = Sable.HELPER.getContaining(level, end.blockAttachment());
        if (!(body instanceof ServerSubLevel headBody)) return;
        Vec3 local = head.getAttachmentPoint(end.blockAttachment(), head.getBlockState());
        if (mount.trial != 3 && mount.isPayingOut(level.getGameTime())) {
            Vector3d world = headBody.logicalPose().transformPosition(new Vector3d(local.x, local.y, local.z));
            // Tied to the world, the end still collides with the head. On the eye itself it shoved the head aside all the way down.
            world.y += 0.75;
            strand.setAttachment(RopeHandle.AttachmentPoint.END, world, null);
            // A cable that runs out freely pulls neither the head nor the ship.
            if (mount.trial == 1 || mount.trial == 2) strand.setAttachment(RopeHandle.AttachmentPoint.START, sableseas$outlet(mount, start, level, true), null);
            sableseas$freeFalling = true;
        } else if (sableseas$freeFalling) {
            strand.setAttachment(RopeHandle.AttachmentPoint.END, new Vector3d(local.x, local.y, local.z), headBody);
            if (mount.trial == 1 || mount.trial == 2) strand.setAttachment(RopeHandle.AttachmentPoint.START, sableseas$outlet(mount, start, level, false),
                    Sable.HELPER.getContaining(level, start.blockAttachment()) instanceof ServerSubLevel ship ? ship : null);
            sableseas$freeFalling = false;
        }
    }

    @Unique
    private static Vector3d sableseas$outlet(AnchorBlockEntity mount, RopeAttachment start, ServerLevel level, boolean world) {
        Vec3 local = mount.getAttachmentPoint(start.blockAttachment(), mount.getBlockState());
        Vector3d outlet = new Vector3d(local.x, local.y, local.z);
        return world && Sable.HELPER.getContaining(level, start.blockAttachment()) instanceof ServerSubLevel ship
                ? ship.logicalPose().transformPosition(outlet) : outlet;
    }
}
