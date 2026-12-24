package com.toin.piratesableseas.client.giants;

import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.world.phys.Vec3;

/** No sky in there, and the far end of the nave fades into red. */
final class BellyEffects extends DimensionSpecialEffects {
    BellyEffects() { super(Float.NaN,false,SkyType.NONE,false,true); }
    @Override public Vec3 getBrightnessDependentFogColor(Vec3 color,float brightness) { return new Vec3(.16,.035,.06); }
    @Override public boolean isFoggyAt(int x,int z) { return false; }
    @Override public float[] getSunriseColor(float time,float partial) { return null; }
}
