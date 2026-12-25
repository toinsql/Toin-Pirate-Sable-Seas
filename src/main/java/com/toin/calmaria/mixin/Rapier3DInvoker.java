package com.toin.calmaria.mixin;

import dev.ryanhcode.sable.physics.impl.rapier.Rapier3D;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value=Rapier3D.class,remap=false)
public interface Rapier3DInvoker {
    @Invoker("addChunk") static void calmaria$addChunk(long scene,int x,int y,int z,int[] data,boolean global,int body) { throw new AssertionError(); }
    @Invoker("removeChunk") static void calmaria$removeChunk(long scene,int x,int y,int z,boolean global) { throw new AssertionError(); }
}
