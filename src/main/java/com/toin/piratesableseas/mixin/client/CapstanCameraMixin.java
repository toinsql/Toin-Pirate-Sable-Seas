package com.toin.piratesableseas.mixin.client;

import com.toin.piratesableseas.network.CapstanControlPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The server smoothly turns an attached operator with the capstan. */
@Mixin(Entity.class)
public abstract class CapstanCameraMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void sableseas$lockOperatorLook(double yaw, double pitch, CallbackInfo callback) {
        if (CapstanControlPayload.clientActive && (Object) this == Minecraft.getInstance().player) callback.cancel();
    }
}
