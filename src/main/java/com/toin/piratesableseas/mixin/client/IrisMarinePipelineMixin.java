package com.toin.piratesableseas.mixin.client;

import com.toin.piratesableseas.client.SdvMarineView;
import com.toin.piratesableseas.client.OceanRenderer;
import com.toin.piratesableseas.client.SdvFoam;
import com.toin.piratesableseas.client.IrisCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.pipeline.IrisRenderingPipeline", remap = false)
public abstract class IrisMarinePipelineMixin {
    @Inject(method = "beginLevelRendering", at = @At("HEAD"), require = 0)
    private void sableseas$prepare(CallbackInfo ci) { SdvMarineView.prepare(); SdvFoam.prepare(); }

    @Inject(method = "beginTranslucents", at = @At("RETURN"), require = 0)
    private void sableseas$ocean(CallbackInfo ci) { OceanRenderer.flushShaderOcean(); com.toin.piratesableseas.client.FloodRenderer.flushShaderWater(); }

    @Inject(method = "destroy", at = @At("HEAD"), require = 0)
    private void sableseas$clear(CallbackInfo ci) { SdvMarineView.PARAMETERS.zero(); SdvFoam.releasePipeline(); IrisCompat.invalidateShaderPackCache(); }
}
