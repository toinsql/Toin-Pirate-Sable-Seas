package com.toin.piratesableseas.mixin.client;

import com.toin.piratesableseas.client.ShaderFoamBlend;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.pipeline.programs.ExtendedShader", remap = false)
public abstract class IrisFoamBlendMixin {
    @Inject(method = "apply", at = @At("TAIL"), require = 0)
    private void sableseas$blend(CallbackInfo ci) {
        ShaderFoamBlend.begin();
    }

    @Inject(method = "clear", at = @At("HEAD"), require = 0)
    private void sableseas$restoreBlend(CallbackInfo ci) {
        ShaderFoamBlend.end();
    }
}
