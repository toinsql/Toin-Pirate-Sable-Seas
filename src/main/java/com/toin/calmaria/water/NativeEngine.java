package com.toin.calmaria.water;

import com.toin.calmaria.mixin.Rapier3DInvoker;
import dev.ryanhcode.sable.physics.impl.rapier.Rapier3D;

/** The open world inside one scene of the engine. */
public record NativeEngine(long scene) implements WaterMirror.Engine {
    @Override public void add(int x,int y,int z,int[] data) { Rapier3DInvoker.calmaria$addChunk(scene,x,y,z,data,true,-1); }
    @Override public void change(int x,int y,int z,int packed) { Rapier3D.changeBlock(scene,x,y,z,packed); }
    @Override public void remove(int x,int y,int z) { Rapier3DInvoker.calmaria$removeChunk(scene,x,y,z,true); }
}
