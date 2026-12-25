package com.toin.calmaria.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import com.toin.calmaria.client.View;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.render.dispatcher.VanillaSubLevelRenderDispatcher;
import java.util.List;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=VanillaSubLevelRenderDispatcher.class,remap=false)
public abstract class HullMachinesMixin {
    @WrapOperation(method="renderBlockEntities",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$CompiledSection;getRenderableBlockEntities()Ljava/util/List;"))
    private List<BlockEntity> calmaria$unseen(SectionRenderDispatcher.CompiledSection built,Operation<List<BlockEntity>> original,@Local SectionRenderDispatcher.RenderSection piece,@Local ClientSubLevel ship) {
        var all=original.call(built);
        return all.isEmpty() || View.machines(ship,piece.getOrigin())?all:List.of();
    }
}
