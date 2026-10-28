package com.toin.piratesableseas.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.toin.piratesableseas.ocean.WaveBoatAccess;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.Boat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tilts riders (player, animals, mobs) sitting in a boat on ocean waves
 * so that they dynamically match the boat hull's pitch and roll in third person.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class BoatRiderRenderMixin<T extends LivingEntity, M extends EntityModel<T>> {

    @Inject(
            method = "setupRotations",
            at = @At("RETURN")
    )
    private void injectBoatWaveRiderRotations(T entity, PoseStack poseStack, float bob, float bodyYaw, float partialTick, float scale, CallbackInfo ci) {
        if (entity.isPassenger() && entity.getVehicle() instanceof Boat boat && boat instanceof WaveBoatAccess waveBoat && (waveBoat.sableSeas$isInOceanWaves() || waveBoat.sableSeas$isTiltHeld())) {
            float pitch = Mth.lerp(partialTick, waveBoat.sableSeas$getPrevWavePitch(), waveBoat.sableSeas$getWavePitch());
            float roll = Mth.lerp(partialTick, waveBoat.sableSeas$getPrevWaveRoll(), waveBoat.sableSeas$getWaveRoll());
            poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(roll));
        }
    }
}
