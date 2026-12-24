package com.toin.piratesableseas.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.toin.piratesableseas.client.ShipDetail;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Level.class)
public abstract class ShipTickMixin {
    @ModifyExpressionValue(method = "tickBlockEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;shouldTickBlocksAt(Lnet/minecraft/core/BlockPos;)Z"), require = 0)
    private boolean sableseas$restingShips(boolean active, @Local TickingBlockEntity machine) {
        var level = (Level) (Object) this;
        return active && !(level.isClientSide && ShipDetail.resting(level, machine.getPos()));
    }
}
