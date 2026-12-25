package com.toin.calmaria.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.toin.calmaria.Meter;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value=SubLevelPhysicsSystem.class,remap=false)
public abstract class PhysicsSystemMixin {
    @WrapMethod(method="tick")
    private void calmaria$tick(SubLevelContainer container,Operation<Void> original) {
        long begin=System.nanoTime();
        original.call(container);
        Meter.add(Meter.Phase.PHYSICS,Meter.since(begin));
    }
}
