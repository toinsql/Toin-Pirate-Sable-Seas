package com.toin.calmaria.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import com.toin.calmaria.client.View;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.render.vanilla.VanillaChunkedSubLevelRenderData;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

/** Sable draws every piece of every ship it knows, also those behind the player. */
@Mixin(value=VanillaChunkedSubLevelRenderData.class,remap=false)
public abstract class HullPiecesMixin {
    @Shadow @Final private ClientSubLevel subLevel;
    @WrapOperation(method="renderChunkedSubLevel",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$CompiledSection;isEmpty(Lnet/minecraft/client/renderer/RenderType;)Z"))
    private boolean calmaria$unseen(SectionRenderDispatcher.CompiledSection built,RenderType layer,Operation<Boolean> original,@Local SectionRenderDispatcher.RenderSection piece) {
        return original.call(built,layer) || !View.blocks(subLevel,piece.getOrigin());
    }
}
