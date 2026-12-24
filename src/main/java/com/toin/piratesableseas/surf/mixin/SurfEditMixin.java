package com.toin.piratesableseas.surf.mixin;

import com.toin.piratesableseas.client.SurfWorld;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The beach is only read again when one of its blocks changes. */
@Mixin(ClientLevel.class)
public abstract class SurfEditMixin {
    @Inject(method = "sendBlockUpdated", at = @At("HEAD"))
    private void sableseas$beachChanged(BlockPos pos, BlockState before, BlockState after, int flags, CallbackInfo info) {
        if (before != after) SurfWorld.edited(pos);
    }
}
