package com.toin.calmaria.water;

import java.util.Arrays;

/** What the physics engine was told about each kind of block. The engine itself has no way to ask it back. */
public final class Colliders {
    private static double[] volume=new double[1024];
    private static boolean[] liquid=new boolean[1024];

    public static synchronized void learn(int handle,double blockVolume,boolean isLiquid) {
        if(handle<0) return;
        if(handle>=volume.length) {
            int size=Math.max(handle+1,volume.length*2);
            volume=Arrays.copyOf(volume,size);
            liquid=Arrays.copyOf(liquid,size);
        }
        volume[handle]=blockVolume;
        liquid[handle]=isLiquid;
    }
    /** Packed blocks carry the handle plus one in their upper half. Zero means nothing there. */
    public static boolean isLiquid(int packed) { int h=(packed>>>16)-1; return h>=0 && h<liquid.length && liquid[h]; }
    public static double volume(int packed) { int h=(packed>>>16)-1; return h>=0 && h<volume.length?volume[h]:0; }
    private Colliders() {}
}
