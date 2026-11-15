package com.toin.piratesableseas.mixin.client;

import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.flood.FloodEntityMath;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import net.minecraft.client.Camera;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Ensures player vision transitions to full underwater visuals whenever the camera
 * is submerged beneath the dynamic 3D Gerstner wave surface.
 * <p>
 * This drives:
 * <ul>
 *   <li>Vanilla & Sodium underwater fog color and distance.</li>
 *   <li>Iris & shaderpack underwater uniforms (isEyeInWater = 1).</li>
 *   <li>Underwater screen overlays, caustics, and ambient muffled audio.</li>
 * </ul>
 */
@Mixin(Camera.class)
public abstract class CameraWaveMixin {

    @Shadow public abstract Vec3 getPosition();
    @Shadow public abstract Entity getEntity();
    @Shadow public abstract boolean isInitialized();

    /**
     * Overrides camera fluid detection: returns FogType.WATER whenever the camera position
     * is below the local 3D undulating wave surface in an ocean water column.
     */
    @Inject(method = "getFluidInCamera", at = @At("HEAD"), cancellable = true)
    private void injectWaveFluidInCamera(CallbackInfoReturnable<FogType> cir) {
        if (!this.isInitialized()) {
            return;
        }

        Entity entity = this.getEntity();
        if (entity == null) {
            return;
        }

        Level level = entity.level();
        if (level == null || level.dimension() != Level.OVERWORLD) {
            return;
        }

        Vec3 pos = this.getPosition();
        if (FloodEntityMath.eyesInWater(HullInteriorQuery.floodLevelAt(level, pos.x, pos.y, pos.z))) {
            cir.setReturnValue(FogType.WATER);
            return;
        }
        if (HullInteriorQuery.isDryInterior(level, pos.x, pos.y, pos.z)
                || HullInteriorQuery.isFloodInterior(level, pos.x, pos.y, pos.z)) {
            return;
        }
        double seaLevel = GerstnerOcean.getSeaLevel();

        // Check if camera is in the vertical envelope of ocean waves
        if (pos.y > seaLevel + 30.0 || pos.y < seaLevel - 40.0) {
            return;
        }

        // Verify water column exists below
        BlockPos checkPos = BlockPos.containing(pos.x, seaLevel - 1.0, pos.z);
        if (!level.hasChunk(checkPos.getX() >> 4, checkPos.getZ() >> 4)) {
            return;
        }

        if (!level.getFluidState(checkPos).is(FluidTags.WATER)) {
            return;
        }

        long worldTime = level.getGameTime();
        float partialTick = GerstnerOcean.getCurrentPartialTick();
        float waveHeight = GerstnerOcean.getVisualSurfaceHeight(pos.x, pos.z, worldTime, partialTick);

        if (pos.y < waveHeight) {
            cir.setReturnValue(FogType.WATER);
        }
    }

    @Inject(method = "getFluidInCamera", at = @At("RETURN"), cancellable = true)
    private void sableSeas$dryHullCamera(CallbackInfoReturnable<FogType> cir) {
        if (cir.getReturnValue() != FogType.WATER || !this.isInitialized()) return;
        Entity entity = this.getEntity();
        if (entity == null) return;
        Vec3 pos = this.getPosition();
        if ((HullInteriorQuery.isDryInterior(entity.level(), pos.x, pos.y, pos.z)
                || HullInteriorQuery.isFloodInterior(entity.level(), pos.x, pos.y, pos.z))
                && !FloodEntityMath.eyesInWater(HullInteriorQuery.floodLevelAt(entity.level(), pos.x, pos.y, pos.z))) {
            cir.setReturnValue(FogType.NONE);
        }
    }
}
