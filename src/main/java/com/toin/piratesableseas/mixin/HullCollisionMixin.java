package com.toin.piratesableseas.mixin;

import com.toin.piratesableseas.compat.aeronautics.HullCollisionCallback;
import dev.ryanhcode.sable.api.physics.callback.BlockSubLevelCollisionCallback;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.api.block.BlockWithSubLevelCollisionCallback", remap = false)
public interface HullCollisionMixin {
    @Inject(method = "sable$getCallback(Lnet/minecraft/world/level/block/state/BlockState;)Ldev/ryanhcode/sable/api/physics/callback/BlockSubLevelCollisionCallback;", at = @At("RETURN"), cancellable = true, remap = false)
    private static void sableseas$hullContact(BlockState state, CallbackInfoReturnable<BlockSubLevelCollisionCallback> cir) {
        if (cir.getReturnValue() == null && state.blocksMotion()) cir.setReturnValue(HullCollisionCallback.INSTANCE);
    }
}
