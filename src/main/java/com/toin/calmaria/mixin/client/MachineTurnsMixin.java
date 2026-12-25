package com.toin.calmaria.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.toin.calmaria.client.Idle;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Level.class)
public abstract class MachineTurnsMixin {
    @ModifyExpressionValue(method="tickBlockEntities",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;shouldTickBlocksAt(Lnet/minecraft/core/BlockPos;)Z"),require=0)
    private boolean calmaria$idle(boolean turn,@Local TickingBlockEntity machine) {
        var level=(Level)(Object)this;
        return turn && !(level.isClientSide && Idle.skips(level,machine.getPos()));
    }
}
