package com.toin.piratesableseas.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.flood.FloodEntityMath;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.ReturnCurrentMath;
import com.toin.piratesableseas.ocean.WaveVec3;
import com.toin.piratesableseas.surf.SurfForces;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import it.unimi.dsi.fastutil.objects.Object2DoubleMap;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.fluids.FluidType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Core hydrodynamics mixin for all Entity instances in Minecraft NeoForge 1.21.1.
 * <p>
 * Replaces vanilla flat block-based water detection with the analytical Gerstner wave spectrum:
 * <ul>
 *   <li><b>isInWater:</b> True when entity is below the local dynamic wave height.</li>
 *   <li><b>isEyeInFluid:</b> True when eye position is submerged beneath the wave height.</li>
 *   <li><b>getFluidHeight:</b> Submersion height relative to the dynamic wave surface.</li>
 *   <li><b>updateFluidHeightAndDoFluidPushing:</b> Gentle Archimedean buoyancy and lateral swell drift.</li>
 * </ul>
 * <b>100% vanilla swimming freedom:</b> Zero artificial elevator pushes. Entities can dive,
 * swim, and tread water naturally like Physics Mod Ocean.
 */
@Mixin(Entity.class)
public abstract class EntityWaveMixin {

    @Inject(method = "tick", at = @At("HEAD"))
    private void sableseas$returnCurrent(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        Level world = self.level();
        if (self instanceof ItemEntity && world.dimension() == Level.OVERWORLD && SurfForces.item(self)) return;
        if (!(self instanceof ItemEntity) || world.isClientSide() || world.dimension() != Level.OVERWORLD
                || !self.isInWater() || self.getY() < GerstnerOcean.getSeaLevel() - 3.0) return;
        if (HullInteriorQuery.isFloodInterior(world, self.getX(), self.getY() + 0.1, self.getZ())) return;
        double[] coastal = ReturnCurrentMath.sample(world, self.getX(), self.getZ(), world.getGameTime(), 0.0f);
        double speed = ReturnCurrentMath.speed(coastal);
        if (speed > 0.0) self.setDeltaMovement(self.getDeltaMovement().add(-coastal[5] * speed, 0.0, -coastal[6] * speed));
    }

    @Shadow public abstract Level level();
    @Shadow public abstract double getX();
    @Shadow public abstract double getY();
    @Shadow public abstract double getZ();
    @Shadow public abstract double getEyeY();
    @Shadow public abstract Vec3 getDeltaMovement();
    @Shadow public abstract void setDeltaMovement(Vec3 motion);
    @Shadow public abstract void resetFallDistance();
    @Shadow public abstract void clearFire();
    @Shadow public abstract AABB getBoundingBox();
    @Shadow protected Object2DoubleMap<TagKey<Fluid>> fluidHeight;
    @Shadow(remap = false) protected Object2DoubleMap<FluidType> forgeFluidTypeHeight;

    @Unique
    private boolean sableSeas$isDryAt(double y) {
        return HullInteriorQuery.isDryInterior(this.level(), this.getX(), y, this.getZ())
                || HullInteriorQuery.isFloodInterior(this.level(), this.getX(), y, this.getZ());
    }

    @Unique private float sableSeas$floodFeet() {
        return HullInteriorQuery.floodLevelAt(this.level(), this.getX(), this.getY() + 0.1, this.getZ());
    }

    @Inject(method = "doWaterSplashEffect", at = @At("HEAD"), cancellable = true)
    private void sableSeas$skipDrySplash(CallbackInfo ci) {
        if (HullInteriorQuery.isDryForWaterTransition((Entity) (Object) this, false)) ci.cancel();
    }

    /**
     * Checks if the entity is within the sea-level ocean water column.
     */
    private boolean isInsideOceanWaterColumn(double posY) {
        Level world = this.level();
        if (world == null || world.dimension() != Level.OVERWORLD) {
            return false;
        }
        double seaLevel = GerstnerOcean.getSeaLevel();
        if (posY > seaLevel + 30.0 || posY < seaLevel - 40.0) {
            return false;
        }
        if (!GerstnerOcean.isWaveColumn(world, this.getX(), this.getZ())) {
            return false;
        }
        BlockPos checkPos = BlockPos.containing(this.getX(), seaLevel - 1.0, this.getZ());
        if (!world.hasChunk(checkPos.getX() >> 4, checkPos.getZ() >> 4)) {
            return false;
        }
        return world.getFluidState(checkPos).is(FluidTags.WATER);
    }

    private float getSyncedWaveHeight(double x, double z) {
        Level world = this.level();
        long worldTime = world != null ? world.getGameTime() : 0L;
        if (world != null && world.isClientSide()) {
            return GerstnerOcean.getVisualSurfaceHeight(world, x, z, worldTime, GerstnerOcean.getCurrentPartialTick());
        }
        return GerstnerOcean.getVisualSurfaceHeightFast(world, x, z, worldTime, 0.0f);
    }

    /**
     * Returns true when the entity's body is below the dynamic Gerstner wave height.
     */
    @Inject(method = "isInWater", at = @At("HEAD"), cancellable = true)
    private void injectDynamicOceanIsInWater(CallbackInfoReturnable<Boolean> cir) {
        if (sableSeas$isDryAt(this.getY() + 0.1)) {
            cir.setReturnValue(FloodEntityMath.inWater(sableSeas$floodFeet()));
            return;
        }
        double posY = this.getY();
        if (isInsideOceanWaterColumn(posY)) {
            cir.setReturnValue(posY < (float) GerstnerOcean.getRestSurfaceHeight()
                    || posY < getSyncedWaveHeight(this.getX(), this.getZ()));
        }
    }

    /**
     * Prevents drowning when head is in the air trough of a wave, and ensures drowning begins
     * only when the head is actually submerged below the dynamic wave surface.
     */
    @Inject(method = "isEyeInFluid", at = @At("HEAD"), cancellable = true)
    private void injectDynamicOceanIsEyeInFluid(TagKey<Fluid> fluidTag, CallbackInfoReturnable<Boolean> cir) {
        if (fluidTag == FluidTags.WATER) {
            double eyeY = this.getEyeY();
            if (sableSeas$isDryAt(eyeY)) {
                cir.setReturnValue(FloodEntityMath.eyesInWater(
                        HullInteriorQuery.floodLevelAt(this.level(), this.getX(), eyeY, this.getZ())));
                return;
            }
            if (isInsideOceanWaterColumn(eyeY)) {
                cir.setReturnValue(eyeY < (float) GerstnerOcean.getRestSurfaceHeight()
                        || eyeY < getSyncedWaveHeight(this.getX(), this.getZ()));
            }
        }
    }

    /**
     * Accurately reports fluid submersion height based on the dynamic wave surface.
     */
    @Inject(method = "getFluidHeight", at = @At("HEAD"), cancellable = true)
    private void injectDynamicOceanFluidHeight(TagKey<Fluid> fluidTag, CallbackInfoReturnable<Double> cir) {
        if (fluidTag == FluidTags.WATER) {
            if (sableSeas$isDryAt(this.getY() + 0.1)) {
                float feet = sableSeas$floodFeet();
                cir.setReturnValue(FloodEntityMath.inWater(feet) ? (double) feet : 0.0);
                return;
            }
            double posY = this.getY();
            if (isInsideOceanWaterColumn(posY)) {
                float waveHeight = getSyncedWaveHeight(this.getX(), this.getZ());
                double submersion = waveHeight - posY;
                if (submersion > 0.0) {
                    double maxSubmersion = this.getBoundingBox().getYsize();
                    cir.setReturnValue(Math.min(submersion, maxSubmersion));
                } else {
                    cir.setReturnValue(0.0);
                }
            }
        }
    }

    /**
     * Hooks fluid pushing to apply realistic Archimedean buoyancy at the surface and lateral
     * swell drift along wave gradients.
     */
    @Inject(method = "updateFluidHeightAndDoFluidPushing(Lnet/minecraft/tags/TagKey;D)Z", at = @At("HEAD"), cancellable = true)
    private void injectDynamicOceanFluidPhysics(TagKey<Fluid> fluidTag, double motionScale, CallbackInfoReturnable<Boolean> cir) {
        if (fluidTag == FluidTags.WATER) {
            if (sableSeas$isDryAt(this.getY() + 0.1)) {
                // NeoForge computes all fluid types in the no-argument overload: retain lava and other fluids.
                ((Entity) (Object) this).updateFluidHeightAndDoFluidPushing();
                float feet = sableSeas$floodFeet();
                boolean inWater = FloodEntityMath.inWater(feet);
                this.fluidHeight.put(FluidTags.WATER, inWater ? feet : 0.0);
                if (inWater) this.forgeFluidTypeHeight.put(NeoForgeMod.WATER_TYPE.value(), feet);
                else this.forgeFluidTypeHeight.removeDouble(NeoForgeMod.WATER_TYPE.value());
                cir.setReturnValue(inWater);
                return;
            }
            double posY = this.getY();
            if (isInsideOceanWaterColumn(posY)) {
                Level world = this.level();
                long worldTime = world.getGameTime();
                double posX = this.getX();
                double posZ = this.getZ();

                float waveHeight = getSyncedWaveHeight(posX, posZ);
                double submersion = waveHeight - posY;

                if (submersion > 0.0) {
                    this.resetFallDistance();
                    this.clearFire();

                    Vec3 motion = this.getDeltaMovement();

                    // Subtle horizontal wave current along surface gradient with depth attenuation
                    float partialTick = (world != null && world.isClientSide()) ? GerstnerOcean.getCurrentPartialTick() : 0.0f;
                    WaveVec3 normal = GerstnerOcean.getSurfaceNormal(world, posX, posZ, worldTime, partialTick);
                    double depthWarp = GerstnerOcean.getDepthWarp(posY);
                    double driftScale = Math.min(submersion, 1.0) * 0.012 * depthWarp;
                    double driftX = -normal.x() * driftScale;
                    double driftZ = -normal.z() * driftScale;

                    // ZERO vertical forces: motion.y is preserved 100% as-is.
                    // Allows complete vanilla swimming freedom to dive down to seabed without elevator pull.
                    this.setDeltaMovement(new Vec3(
                            motion.x + driftX,
                            motion.y,
                            motion.z + driftZ
                    ));

                    cir.setReturnValue(true);
                }
            }
        }
    }

    @Inject(method = "updateFluidHeightAndDoFluidPushing()V", at = @At("HEAD"))
    private void sableSeas$clearDryWaterType(CallbackInfo ci) {
        if (sableSeas$isDryAt(this.getY() + 0.1)) {
            this.fluidHeight.put(FluidTags.WATER, 0.0);
            this.forgeFluidTypeHeight.removeDouble(NeoForgeMod.WATER_TYPE.value());
            this.fluidHeight.put(FluidTags.LAVA,0);
            this.forgeFluidTypeHeight.removeDouble(NeoForgeMod.LAVA_TYPE.value());
        }
    }

    @Inject(method = "updateFluidHeightAndDoFluidPushing()V", at = @At("RETURN"))
    private void sableSeas$setFloodWaterType(CallbackInfo ci) {
        if (!sableSeas$isDryAt(this.getY() + 0.1)) return;
        double heat=HullInteriorQuery.lavaDepth(this.level(),this.getX(),this.getY(),this.getZ());
        if(heat>0){
            this.fluidHeight.put(FluidTags.LAVA,heat);
            this.forgeFluidTypeHeight.put(NeoForgeMod.LAVA_TYPE.value(),heat);
        }
        float feet = sableSeas$floodFeet();
        if (FloodEntityMath.inWater(feet)) {
            this.fluidHeight.put(FluidTags.WATER, feet);
            this.forgeFluidTypeHeight.put(NeoForgeMod.WATER_TYPE.value(), feet);
        }
    }

    // NeoForge scans all fluid types together; exclude exterior fluids before flow and height are accumulated.
    @WrapOperation(method = "updateFluidHeightAndDoFluidPushing()V", at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/world/level/material/FluidState;getFluidType()Lnet/neoforged/neoforge/fluids/FluidType;"))
    private FluidType sableSeas$dryBodyFluidType(FluidState state, Operation<FluidType> original) {
        if ((state.is(FluidTags.WATER) || state.is(FluidTags.LAVA)) && sableSeas$isDryAt(this.getY() + 0.1)) return NeoForgeMod.EMPTY_TYPE.value();
        return original.call(state);
    }

    @WrapOperation(method = "updateFluidOnEyes", at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/world/level/material/FluidState;getFluidType()Lnet/neoforged/neoforge/fluids/FluidType;"))
    private FluidType sableSeas$dryEyeFluidType(FluidState state, Operation<FluidType> original) {
        if ((state.is(FluidTags.WATER) || state.is(FluidTags.LAVA)) && sableSeas$isDryAt(this.getEyeY())) return NeoForgeMod.EMPTY_TYPE.value();
        return original.call(state);
    }
}

