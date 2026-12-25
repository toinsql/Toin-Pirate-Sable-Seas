package com.toin.calmaria.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import com.toin.calmaria.client.View;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.render.vanilla.VanillaChunkedSubLevelRenderData;
import it.unimi.dsi.fastutil.objects.*;
import net.minecraft.client.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.chunk.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

/** Sable draws every piece of every ship it knows, also those behind the player, and builds each again on every change on board. */
@Mixin(value=VanillaChunkedSubLevelRenderData.class,remap=false)
public abstract class HullPiecesMixin {
    @Shadow @Final private ClientSubLevel subLevel;
    @Shadow @Final private ObjectList<SectionRenderDispatcher.RenderSection> dirtyRenderSections;
    @WrapOperation(method="renderChunkedSubLevel",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$CompiledSection;isEmpty(Lnet/minecraft/client/renderer/RenderType;)Z"))
    private boolean calmaria$unseen(SectionRenderDispatcher.CompiledSection built,RenderType layer,Operation<Boolean> original,@Local SectionRenderDispatcher.RenderSection piece) {
        return original.call(built,layer) || !View.blocks(subLevel,piece.getOrigin());
    }

    @Unique private ObjectArrayList<SectionRenderDispatcher.RenderSection> calmaria$later;
    @Unique private Reference2LongOpenHashMap<SectionRenderDispatcher.RenderSection> calmaria$built;
    /** Pieces out of sight keep the look they had, and far ones are not built again for every little change. They stay on Sable's list. */
    @WrapMethod(method="compileSections")
    private void calmaria$later(PrioritizeChunkUpdates how,RenderRegionCache cache,Camera camera,Operation<Void> original) {
        if(dirtyRenderSections.isEmpty() || !View.patient()) { original.call(how,cache,camera); return; }
        if(calmaria$later==null) { calmaria$later=new ObjectArrayList<>(); calmaria$built=new Reference2LongOpenHashMap<>(); }
        long now=System.nanoTime()/1_000_000;
        var due=new ObjectArrayList<SectionRenderDispatcher.RenderSection>(dirtyRenderSections.size());
        for(var piece:dirtyRenderSections) {
            if(piece.getCompiled()!=SectionRenderDispatcher.CompiledSection.UNCOMPILED && !piece.isDirtyFromPlayer() && View.waits(subLevel,piece.getOrigin(),camera,now-calmaria$built.getLong(piece))) calmaria$later.add(piece);
            else { due.add(piece); calmaria$built.put(piece,now); }
        }
        View.built(due.size(),calmaria$later.size());
        if(calmaria$later.isEmpty()) { original.call(how,cache,camera); return; }
        dirtyRenderSections.clear();
        dirtyRenderSections.addAll(due);
        original.call(how,cache,camera);
        dirtyRenderSections.addAll(calmaria$later);
        calmaria$later.clear();
        if(calmaria$built.size()>4096) calmaria$built.clear();
    }
}
