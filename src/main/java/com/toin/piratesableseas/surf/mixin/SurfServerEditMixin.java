package com.toin.piratesableseas.surf.mixin;

import com.toin.piratesableseas.surf.SurfServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Digging a channel or raising a wall changes the waves for the physics too. */
@Mixin(ServerLevel.class)
public abstract class SurfServerEditMixin {
    @Inject(method = "sendBlockUpdated", at = @At("HEAD"))
    private void sableseas$beachChanged(BlockPos pos, BlockState before, BlockState after, int flags, CallbackInfo info) {
        if (before != after) SurfServer.edited((ServerLevel) (Object) this, pos);
    }
}
