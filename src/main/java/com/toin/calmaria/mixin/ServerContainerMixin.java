package com.toin.calmaria.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.toin.calmaria.*;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunkMap;
import org.spongepowered.asm.mixin.*;

@Mixin(value=ServerSubLevelContainer.class,remap=false)
public abstract class ServerContainerMixin {
    @Shadow public abstract SubLevelHoldingChunkMap getHoldingChunkMap();
    @WrapMethod(method="tick")
    private void calmaria$tick(Operation<Void> original) {
        long begin=System.nanoTime();
        original.call();
        if((Object)getHoldingChunkMap() instanceof Slices.Queue queue) queue.calmaria$turn();
        Meter.add(Meter.Phase.SHIPS,Meter.since(begin));
    }
}
