package com.toin.calmaria.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.toin.calmaria.Meter;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value=ServerSubLevelContainer.class,remap=false)
public abstract class ServerContainerMixin {
    @WrapMethod(method="tick")
    private void calmaria$tick(Operation<Void> original) {
        long begin=System.nanoTime();
        original.call();
        Meter.add(Meter.Phase.SHIPS,Meter.since(begin));
    }
}
