package com.toin.piratesableseas.mixin.client;

import com.google.common.collect.ImmutableSet;
import com.toin.piratesableseas.client.MarineViewRenderer;
import com.toin.piratesableseas.client.SdvMarineView;
import com.toin.piratesableseas.client.SdvFoam;
import java.util.function.Supplier;
import net.irisshaders.iris.gl.sampler.SamplerHolder;
import net.irisshaders.iris.pipeline.WorldRenderingPipeline;
import net.irisshaders.iris.targets.RenderTargets;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.samplers.IrisSamplers", remap = false)
public abstract class IrisMarineSamplersMixin {
    @Inject(method = "addRenderTargetSamplers", at = @At("TAIL"), require = 0)
    private static void sableseas$samplers(SamplerHolder holder, Supplier<ImmutableSet<Integer>> flipped,
            RenderTargets targets, boolean full, WorldRenderingPipeline pipeline, CallbackInfo ci) {
        boolean boxes = holder.addDynamicSampler(MarineViewRenderer::nativeBoxesTexture, "sableseasHullBoxes");
        if (holder.addDynamicSampler(SdvFoam::texture, "sableseasFoamTexture")) SdvFoam.samplerReady();
        boolean waves = holder.addDynamicSampler(MarineViewRenderer::nativeWavesTexture, "sableseasWaveField");
        boolean depth = holder.addDynamicSampler(MarineViewRenderer::nativeOceanDepth, "sableseasOceanDepth");
        if (boxes && waves && depth) SdvMarineView.samplersReady();
    }
}
