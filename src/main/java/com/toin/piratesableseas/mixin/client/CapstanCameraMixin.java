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
    @Inject(method = "turn", at = @At("RETURN"))
    private void sableseas$limitWheelLook(double yaw, double pitch, CallbackInfo callback) {
        var player=Minecraft.getInstance().player;
        if ((Object)this==player) com.toin.piratesableseas.navigation.WheelControl.constrain(player);
    }

    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void sableseas$lockOperatorLook(double yaw, double pitch, CallbackInfo callback) {
        var mc = Minecraft.getInstance();
        if ((Object)this==mc.player && com.toin.piratesableseas.client.DeckCinema.locked()) { callback.cancel(); return; }
        if (!CapstanControlPayload.clientActive || (Object) this != mc.player) return;
        if (CapstanControlPayload.clientApproaching || mc.options.keyUp.isDown()) {
            callback.cancel();
            return;
        }
        float body = com.toin.piratesableseas.client.CapstanAnimation.bodyYaw;
        float offset = net.minecraft.util.Mth.wrapDegrees(mc.player.getYRot() + (float) yaw * 0.15F - body);
        mc.player.setYRot(body + net.minecraft.util.Mth.clamp(offset, -65.0F, 65.0F));
        mc.player.setXRot(net.minecraft.util.Mth.clamp(mc.player.getXRot() + (float) pitch * 0.15F, -45.0F, 55.0F));
        callback.cancel();
    }
}
