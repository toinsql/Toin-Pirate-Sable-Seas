package com.toin.calmaria.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.toin.calmaria.client.Looks;
import dev.ryanhcode.sable.SableClientConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The three looks that Sable reads here are the ones that the light profile leaves out. What the player wrote stays as it is. */
@Mixin(value=SableClientConfig.class,remap=false)
public abstract class SableLooksMixin {
    @ModifyExpressionValue(method="onUpdate",at=@At(value="INVOKE",target="Lnet/neoforged/neoforge/common/ModConfigSpec$BooleanValue;getAsBoolean()Z"))
    private static boolean calmaria$plain(boolean wanted) { return wanted && !Looks.plain(); }
}
