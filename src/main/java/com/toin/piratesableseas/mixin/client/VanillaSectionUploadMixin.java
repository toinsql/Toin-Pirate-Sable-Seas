package com.toin.piratesableseas.mixin.client;

import com.toin.piratesableseas.client.CalmHullWater;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game reports a compiled section here, right after its buffers are uploaded. */
@Mixin(LevelRenderer.class)
public abstract class VanillaSectionUploadMixin {
    @Inject(method = "addRecentlyCompiledSection", at = @At("HEAD"), require = 0)
    private void sableseas$uploaded(SectionRenderDispatcher.RenderSection section, CallbackInfo info) {
        var origin = section.getOrigin();
        CalmHullWater.uploaded(origin.getX() >> 4, origin.getY() >> 4, origin.getZ() >> 4);
    }
}
