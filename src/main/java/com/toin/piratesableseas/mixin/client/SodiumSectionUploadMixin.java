package com.toin.piratesableseas.mixin.client;

import com.toin.piratesableseas.client.CalmHullWater;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sodium hands a section its new mesh in the same call that uploads it. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.RenderSection", remap = false)
public abstract class SodiumSectionUploadMixin {
    @Shadow(remap = false) public abstract int getChunkX();
    @Shadow(remap = false) public abstract int getChunkY();
    @Shadow(remap = false) public abstract int getChunkZ();

    @Inject(method = "setInfo", at = @At("HEAD"), remap = false, require = 0)
    private void sableseas$uploaded(CallbackInfoReturnable<Boolean> info) {
        CalmHullWater.uploaded(getChunkX(), getChunkY(), getChunkZ());
    }
}
