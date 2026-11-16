package com.toin.piratesableseas.mixin.client;

import com.toin.piratesableseas.client.SdvMarineView;
import com.toin.piratesableseas.client.MarineViewRenderer;
import com.toin.piratesableseas.client.OceanShaderPass;
import com.toin.piratesableseas.client.SdvFoam;
import net.irisshaders.iris.gl.uniform.DynamicUniformHolder;
import net.irisshaders.iris.gl.state.FogMode;
import net.irisshaders.iris.gl.uniform.UniformHolder;
import net.irisshaders.iris.gl.uniform.UniformUpdateFrequency;
import net.irisshaders.iris.shaderpack.IdMap;
import net.irisshaders.iris.shaderpack.properties.PackDirectives;
import net.irisshaders.iris.uniforms.FrameUpdateNotifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.CommonUniforms", remap = false)
public abstract class IrisMarineUniformsMixin {
    @Inject(method = "addDynamicUniforms", at = @At("TAIL"), require = 0)
    private static void sableseas$surfacePass(DynamicUniformHolder holder, FogMode fog, CallbackInfo ci) {
        holder.uniform1i("sableseasSurfacePass", OceanShaderPass::get, OceanShaderPass::listen);
    }

    @Inject(method = "addNonDynamicUniforms", at = @At("TAIL"), require = 0)
    private static void sableseas$uniforms(UniformHolder holder, IdMap ids, PackDirectives directives,
            FrameUpdateNotifier notifier, CallbackInfo ci) {
        var frequency = UniformUpdateFrequency.PER_FRAME;
        holder.uniform4f(frequency, "sableseasFoamParams", () -> SdvFoam.PARAMS);
        holder.uniform4f(frequency, "sableseasFoamDynamics", () -> SdvFoam.DYNAMICS);
        holder.uniform4f(frequency, "sableseasFoamState", () -> SdvFoam.STATE);
        holder.uniform3f(frequency, "sableseasFoamWind", () -> SdvFoam.WIND);
        SdvFoam.uniformsReady();
        holder.uniform4f(frequency, "sableseasMarine", () -> SdvMarineView.PARAMETERS);
        holder.uniform3f(frequency, "sableseasHullCamera", () -> SdvMarineView.CAMERA);
        holder.uniform3f(frequency, "sableseasHullSize", () -> SdvMarineView.SIZE);
        holder.uniform3f(frequency, "sableseasWaterFog", () -> SdvMarineView.WATER_FOG);
        holder.uniform2f(frequency, "sableseasGridOrigin", () -> SdvMarineView.GRID);
        holder.uniformMatrix(frequency, "sableseasToHull", () -> SdvMarineView.TO_HULL);
        holder.uniform1i(frequency, "sableseasBoxCount", () -> SdvMarineView.boxCount);
        holder.uniform1i(frequency, "sableseasGlassCount", MarineViewRenderer::nativeGlassCount);
        SdvMarineView.uniformsReady();
    }
}
