package com.toin.piratesableseas.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.toin.piratesableseas.network.CapstanControlPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class CapstanBodyRenderMixin {
    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"))
    private void sableseas$body(LivingEntity entity, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (entity instanceof net.minecraft.world.entity.player.Player player
                && com.toin.piratesableseas.navigation.WheelControl.alignBody(player)) return;
        if (entity != Minecraft.getInstance().player) {
            var state = com.toin.piratesableseas.network.CapstanAnimationPayload.get(entity);
            if (state != null && !state.approaching()) {
                entity.yBodyRot = net.minecraft.util.Mth.rotLerp(0.35F, entity.yBodyRot, state.yaw());
                entity.yBodyRotO = entity.yBodyRot;
            }
            return;
        }
        if (!CapstanControlPayload.clientActive) return;
        entity.yBodyRot = com.toin.piratesableseas.client.CapstanAnimation.bodyYaw;
        entity.yBodyRotO = com.toin.piratesableseas.client.CapstanAnimation.previousBodyYaw;
    }
}
