package com.toin.piratesableseas.mixin;

import com.toin.piratesableseas.anchor.AnchorBlockEntity;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachment;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachmentPoint;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerRopeStrand;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the native rope without a second joint at the head's block centre. */
@Mixin(value = ServerRopeStrand.class, remap = false)
public abstract class SteelRopeFreeFallMixin {
    @Shadow public abstract RopeAttachment getAttachment(RopeAttachmentPoint point);
    @Shadow public abstract void removeConstraints();

    @Inject(method = "reattachConstraints", at = @At("HEAD"), cancellable = true)
    private void sableseas$omitAnchorCentreJoint(ServerLevel level, CallbackInfo callback) {
        RopeAttachment start = getAttachment(RopeAttachmentPoint.START);
        if (start != null && level.getBlockEntity(start.blockAttachment()) instanceof AnchorBlockEntity) {
            removeConstraints();
            callback.cancel();
        }
    }
}
