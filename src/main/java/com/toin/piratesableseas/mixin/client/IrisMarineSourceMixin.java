package com.toin.piratesableseas.mixin.client;

import com.google.common.collect.ImmutableList;
import com.toin.piratesableseas.client.SdvMarineShader;
import com.toin.piratesableseas.client.IrisCompat;
import com.toin.piratesableseas.client.PackSurface;
import com.toin.piratesableseas.client.SdvMarineView;
import com.toin.piratesableseas.client.OceanShaderPass;
import com.toin.piratesableseas.client.SdvFoam;
import net.irisshaders.iris.shaderpack.include.AbsolutePackPath;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Adapt the expanded source before Iris preprocesses it. The user's pack ZIP is untouched. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.shaderpack.include.IncludeProcessor", remap = false)
public abstract class IrisMarineSourceMixin {
    @Inject(method = "<init>", at = @At("RETURN"), require = 0)
    private void sableseas$reset(CallbackInfo ci) {
        IrisCompat.invalidateShaderPackCache();
        SdvMarineView.reset();
        OceanShaderPass.resetMaterials();
        SdvFoam.reset();
    }

    @Inject(method = "getIncludedFile", at = @At("RETURN"), cancellable = true, require = 0)
    private void sableseas$marine(AbsolutePackPath path, CallbackInfoReturnable<ImmutableList<String>> cir) {
        String name = path.getPathString();
        if ((!name.equals("/world0/deferred1.fsh") && !name.equals("/world0/composite.fsh")
                && !name.equals("/world0/gbuffers_water.fsh") && !name.equals("/world0/gbuffers_water.vsh")
                && !name.equals("/world0/gbuffers_entities.fsh") && !name.equals("/world0/gbuffers_entities.vsh")
                && !name.equals("/world0/gbuffers_block.fsh") && !name.equals("/world0/gbuffers_block.vsh")) || cir.getReturnValue() == null) return;
        String source = String.join("\n", cir.getReturnValue());
        String patched = SdvMarineShader.patch(name, source);
        if (patched.equals(source)) {
            String surface = PackSurface.patch(name, source);
            if (!surface.equals(source)) {
                if (source.contains("#define PROGRAM_GBUFFERS_WATER")) OceanShaderPass.photonWaterPatched();
                cir.setReturnValue(ImmutableList.copyOf(surface.split("\n", -1)));
            }
        } else {
            SdvMarineView.patched(name);
            if (patched.contains("sableseasFoamMasks") || patched.contains("sableFoamAlpha")) SdvFoam.patched(name);
            if (patched.contains("out vec4 materialDataOut;")) OceanShaderPass.materialPatched(name);
            cir.setReturnValue(ImmutableList.copyOf(patched.split("\n", -1)));
        }
    }
}
