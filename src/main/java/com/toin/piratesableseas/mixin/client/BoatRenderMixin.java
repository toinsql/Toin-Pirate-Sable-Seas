package com.toin.piratesableseas.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.WaveBoatAccess;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.BoatRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.LightLayer;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client mixin for BoatRenderer:
 * <ul>
 *   <li>Guarantees natural daytime skylight illumination so boat is never rendered black.</li>
 *   <li>Suppresses vanilla waterMask depth patch that causes black shading with custom shaders.</li>
 *   <li>Applies sub-tick vertical glue translation, lifting hull cleanly above wave surface.</li>
 *   <li>Applies sub-tick pitch and roll with correct left/right orientation.</li>
 * </ul>
 */
@Mixin(BoatRenderer.class)
public abstract class BoatRenderMixin {

    @Unique private static final double HULL_HALF_LENGTH = 0.85;
    @Unique private static final double HULL_HALF_WIDTH = 0.55;
    @Unique private static final double EQUILIBRIUM_DRAFT = -0.08; // Lifted slightly above wave surface

    /**
     * Ensures boat is naturally illuminated by the open sky when on ocean waves,
     * preventing dark water column probe coordinates from making the boat fully black.
     */
    @ModifyVariable(
            method = "render(Lnet/minecraft/world/entity/vehicle/Boat;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private int ensureBoatBrightLight(int packedLight, Boat boat) {
        if (boat instanceof WaveBoatAccess waveBoat && (waveBoat.sableSeas$isInOceanWaves() || waveBoat.sableSeas$isTiltHeld())) {
            BlockPos probePos = BlockPos.containing(boat.getX(), GerstnerOcean.getSeaLevel() + 5.0, boat.getZ());
            int blockLight = boat.level().getBrightness(LightLayer.BLOCK, probePos);
            int skyLight = Math.max(boat.level().getBrightness(LightLayer.SKY, probePos), 15);
            return LightTexture.pack(blockLight, skyLight);
        }
        return packedLight;
    }

    /**
     * Prevents vanilla waterMask / waterPatch from rendering in ocean waves.
     * In shaders/Iris and custom translucent geometry, waterMask can render as an opaque black box
     * and is completely redundant because wave geometry is rendered dynamically.
     */
    @Redirect(
            method = "render(Lnet/minecraft/world/entity/vehicle/Boat;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/vehicle/Boat;isUnderWater()Z")
    )
    private boolean redirectIsUnderWater(Boat boat) {
        if (boat instanceof WaveBoatAccess waveBoat && (waveBoat.sableSeas$isInOceanWaves() || waveBoat.sableSeas$isTiltHeld())) {
            return true; // Bypass waterMask rendering
        }
        return boat.isUnderWater();
    }

    @Inject(
            method = "render(Lnet/minecraft/world/entity/vehicle/Boat;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionf;)V",
                    ordinal = 0,
                    shift = At.Shift.AFTER
            ),
            require = 1
    )
    private void injectWaveRollAndPitch(Boat boat, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        if (boat instanceof WaveBoatAccess waveBoat && (waveBoat.sableSeas$isInOceanWaves() || waveBoat.sableSeas$isTiltHeld())) {
            double renderX = Mth.lerp(partialTicks, boat.xOld, boat.getX());
            double renderY = Mth.lerp(partialTicks, boat.yOld, boat.getY());
            double renderZ = Mth.lerp(partialTicks, boat.zOld, boat.getZ());
            float yawRadians = (float) Math.toRadians(entityYaw);
            long worldTime = boat.level().getGameTime();

            double forwardX = -Math.sin(yawRadians);
            double forwardZ = Math.cos(yawRadians);
            double starboardX = Math.cos(yawRadians);
            double starboardZ = Math.sin(yawRadians);

            double bowX = renderX + forwardX * HULL_HALF_LENGTH;
            double bowZ = renderZ + forwardZ * HULL_HALF_LENGTH;
            double sternX = renderX - forwardX * HULL_HALF_LENGTH;
            double sternZ = renderZ - forwardZ * HULL_HALF_LENGTH;
            double stbdX = renderX + starboardX * HULL_HALF_WIDTH;
            double stbdZ = renderZ + starboardZ * HULL_HALF_WIDTH;
            double portX = renderX - starboardX * HULL_HALF_WIDTH;
            double portZ = renderZ - starboardZ * HULL_HALF_WIDTH;

            float yBow = GerstnerOcean.getVisualSurfaceHeightRaw(bowX, bowZ, worldTime, partialTicks);
            float yStern = GerstnerOcean.getVisualSurfaceHeightRaw(sternX, sternZ, worldTime, partialTicks);
            float yStbd = GerstnerOcean.getVisualSurfaceHeightRaw(stbdX, stbdZ, worldTime, partialTicks);
            float yPort = GerstnerOcean.getVisualSurfaceHeightRaw(portX, portZ, worldTime, partialTicks);

            boolean isAirborne = waveBoat.sableSeas$isAirborne();
            boolean isTiltHeld = waveBoat.sableSeas$isTiltHeld();

            // Sub-tick vertical glue alignment: only when attached to the water!
            if (!isAirborne) {
                double targetWaterLevel = (yBow + yStern + yStbd + yPort) * 0.25;
                double targetBoatY = targetWaterLevel - EQUILIBRIUM_DRAFT;
                double deltaY = targetBoatY - renderY;
                poseStack.translate(0.0F, (float) deltaY, 0.0F);
            }

            float pitch;
            float roll;
            if (isAirborne || isTiltHeld) {
                pitch = Mth.lerp(partialTicks, waveBoat.sableSeas$getPrevWavePitch(), waveBoat.sableSeas$getWavePitch());
                roll = Mth.lerp(partialTicks, waveBoat.sableSeas$getPrevWaveRoll(), waveBoat.sableSeas$getWaveRoll());
            } else {
                // Longitudinal pitch: bow higher -> nose up
                double deltaYPitch = yBow - yStern;
                float targetPitch = (float) Math.toDegrees(Math.atan2(deltaYPitch, HULL_HALF_LENGTH * 2.0));

                // Transverse roll: starboard higher -> tilt right; port higher -> tilt left
                double deltaYRoll = yPort - yStbd;
                float targetRoll = (float) Math.toDegrees(Math.atan2(deltaYRoll, HULL_HALF_WIDTH * 2.0));

                pitch = Mth.lerp(0.85f, Mth.lerp(partialTicks, waveBoat.sableSeas$getPrevWavePitch(), waveBoat.sableSeas$getWavePitch()), targetPitch);
                roll = Mth.lerp(0.85f, Mth.lerp(partialTicks, waveBoat.sableSeas$getPrevWaveRoll(), waveBoat.sableSeas$getWaveRoll()), targetRoll);
            }

            poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(roll));
        }
    }
}
