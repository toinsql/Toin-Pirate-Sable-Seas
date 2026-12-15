package com.toin.piratesableseas.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hooks Wakes' fluid height query and effect emitters so entities on the Overworld ocean sample
 * the dynamic Gerstner wave surface, while entities swimming underwater are strictly prevented
 * from generating surface wakes, splashes, or trails.
 */
@Mixin(targets = "com.leclowndu93150.wakes.utils.WakesUtils", remap = false)
public abstract class WakesUtilsMixin {

    @Unique
    private static boolean sableseas$isEntityUnderwater(Level world, Entity entity) {
        if (entity == null || world == null) {
            return false;
        }
        if (HullInteriorQuery.isDryInterior(world, entity.getX(), entity.getY() + 0.1, entity.getZ())) {
            return true;
        }
        double maxY = entity.getBoundingBox().maxY;

        if (world.dimension() == Level.OVERWORLD) {
            double seaLevel = GerstnerOcean.getSeaLevel();
            if (entity.getY() <= seaLevel + 30.0 && entity.getY() >= seaLevel - 40.0) {
                net.minecraft.core.BlockPos checkPos = net.minecraft.core.BlockPos.containing(entity.getX(), seaLevel - 1.0, entity.getZ());
                if (world.hasChunk(checkPos.getX() >> 4, checkPos.getZ() >> 4)
                        && world.getFluidState(checkPos).is(net.minecraft.tags.FluidTags.WATER)) {
                    float waveY = GerstnerOcean.getVisualSurfaceHeight(entity.getX(), entity.getZ(), world.getGameTime());
                    if (maxY < waveY - 0.15) {
                        return true;
                    }
                }
            }
        }

        // Vanilla water submersion check (rivers, lakes, flooded caves, or deep water)
        net.minecraft.core.BlockPos headPos = net.minecraft.core.BlockPos.containing(entity.getX(), maxY + 0.1, entity.getZ());
        if (world.hasChunk(headPos.getX() >> 4, headPos.getZ() >> 4)
                && world.getFluidState(headPos).is(net.minecraft.tags.FluidTags.WATER)) {
            return true;
        }

        return false;
    }

    @Inject(method = "getFluidLevel(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;)F", at = @At("HEAD"), cancellable = true, remap = false)
    private static void sableseas$getWaveLevel(Level world, Entity entityInFluid, CallbackInfoReturnable<Float> cir) {
        if (world != null && world.dimension() == Level.OVERWORLD && entityInFluid != null) {
            double posY = entityInFluid.getY();
            double seaLevel = GerstnerOcean.getSeaLevel();
            if (posY <= seaLevel + 30.0 && posY >= seaLevel - 40.0) {
                net.minecraft.core.BlockPos checkPos = net.minecraft.core.BlockPos.containing(entityInFluid.getX(), seaLevel - 1.0, entityInFluid.getZ());
                if (world.hasChunk(checkPos.getX() >> 4, checkPos.getZ() >> 4) && world.getFluidState(checkPos).is(net.minecraft.tags.FluidTags.WATER)) {
                    float waveY = GerstnerOcean.getVisualSurfaceHeight(entityInFluid.getX(), entityInFluid.getZ(), world.getGameTime());
                    if (entityInFluid.getBoundingBox().maxY < waveY - 0.15 || entityInFluid.getBoundingBox().minY > waveY + 0.5) {
                        return;
                    }
                    cir.setReturnValue(waveY);
                }
            }
        }
    }

    @Inject(method = "placeWakeTrail(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true, remap = false)
    private static void sableseas$cancelUnderwaterWakeTrail(Entity entity, CallbackInfo ci) {
        if (entity != null && sableseas$isEntityUnderwater(entity.level(), entity)) {
            ci.cancel();
        }
    }

    @Inject(method = "placeFallSplash(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true, remap = false)
    private static void sableseas$cancelUnderwaterFallSplash(Entity entity, CallbackInfo ci) {
        if (entity != null && sableseas$isEntityUnderwater(entity.level(), entity)) {
            ci.cancel();
        }
    }

    @Inject(method = "spawnSplashPlane(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true, remap = false)
    private static void sableseas$cancelUnderwaterSplashPlane(Level level, Entity entity, CallbackInfo ci) {
        if (entity != null && sableseas$isEntityUnderwater(level, entity)) {
            ci.cancel();
        }
    }

    @WrapOperation(
            method = "placeWakeTrail(Lnet/minecraft/world/entity/Entity;)V",
            at = @At(value = "INVOKE", target = "Lcom/leclowndu93150/wakes/duck/ProducesWake;wakes$wakeHeight()Ljava/lang/Float;"),
            remap = false
    )
    private static Float sableseas$oceanSimY(com.leclowndu93150.wakes.duck.ProducesWake producer,
            Operation<Float> original) {
        if (producer instanceof Entity entity && entity.level().dimension() == Level.OVERWORLD) {
            if (sableseas$isEntityUnderwater(entity.level(), entity)) {
                return null;
            }
            double posY = entity.getY();
            double seaLevel = GerstnerOcean.getSeaLevel();
            if (posY <= seaLevel + 30.0 && posY >= seaLevel - 40.0) {
                net.minecraft.core.BlockPos checkPos = net.minecraft.core.BlockPos.containing(entity.getX(), seaLevel - 1.0, entity.getZ());
                if (entity.level().hasChunk(checkPos.getX() >> 4, checkPos.getZ() >> 4)
                        && entity.level().getFluidState(checkPos).is(net.minecraft.tags.FluidTags.WATER)) {
                    return (float) seaLevel;
                }
            }
        }
        return original.call(producer);
    }
}
