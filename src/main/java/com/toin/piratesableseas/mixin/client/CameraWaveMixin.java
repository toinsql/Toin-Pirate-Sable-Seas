package com.toin.piratesableseas.mixin.client;

import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.flood.FloodEntityMath;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.OceanEnvironment;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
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
    @Shadow protected abstract void setPosition(double x, double y, double z);

    // Use the same interpolated pivot as the wheel, before vanilla applies third-person zoom.
    @Inject(method = "setup", at = @At(value = "INVOKE", ordinal = 0, shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/Camera;setPosition(DDD)V"))
    private void sableseas$wheelEye(net.minecraft.world.level.BlockGetter level, Entity entity,
            boolean detached, boolean reverse, float partial, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        var helm = com.toin.piratesableseas.navigation.WheelControl.client;
        if (helm == null || helm.command() != 0 || entity != net.minecraft.client.Minecraft.getInstance().player) return;
        var vessel = dev.ryanhcode.sable.Sable.HELPER.getContaining(entity.level(), helm.pos());
        if (vessel instanceof dev.ryanhcode.sable.sublevel.ClientSubLevel ship) {
            var feet = ship.renderPose(partial).transformPosition(helm.station());
            if (entity.distanceToSqr(feet) < 2.25) setPosition(feet.x, feet.y + entity.getEyeHeight(), feet.z);
        }
    }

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
        // Vanilla handles actual fluid below the flat surface. A distant water column
        // overhead must never mark dry air inside an island or under the seabed as submerged.
        if (pos.y < GerstnerOcean.getRestSurfaceHeight() || pos.y > GerstnerOcean.getSeaLevel() + 30.0
                || !OceanEnvironment.isOpenOcean(level, Mth.floor(pos.x), Mth.floor(pos.z))) {
            return;
        }

        long worldTime = level.getGameTime();
        float partialTick = GerstnerOcean.getCurrentPartialTick();
        float waveHeight = GerstnerOcean.getVisualSurfaceHeight(level, pos.x, pos.z, worldTime, partialTick);

        if (pos.y < waveHeight) {
            cir.setReturnValue(FogType.WATER);
        }
    }

    @Inject(method = "getFluidInCamera", at = @At("RETURN"), cancellable = true)
    private void sableSeas$dryHullCamera(CallbackInfoReturnable<FogType> cir) {
        if (!this.isInitialized()) return;
        Entity entity = this.getEntity();
        if (entity == null) return;
        Vec3 pos = this.getPosition();
        if(HullInteriorQuery.lavaDepth(entity.level(),pos.x,pos.y,pos.z)>0){
            cir.setReturnValue(FogType.LAVA);
            return;
        }
        if(cir.getReturnValue()!=FogType.WATER && cir.getReturnValue()!=FogType.LAVA)return;
        if ((HullInteriorQuery.isDryInterior(entity.level(), pos.x, pos.y, pos.z)
                || HullInteriorQuery.isFloodInterior(entity.level(), pos.x, pos.y, pos.z))
                && !FloodEntityMath.eyesInWater(HullInteriorQuery.floodLevelAt(entity.level(), pos.x, pos.y, pos.z))) {
            cir.setReturnValue(FogType.NONE);
        }
    }
}
