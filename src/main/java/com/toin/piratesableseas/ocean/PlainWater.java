package com.toin.piratesableseas.ocean;

/** While this is set, a thread sees the water blocks as they are saved, without the waves on them. */
public final class PlainWater {
    private static final ThreadLocal<boolean[]> SEEN = ThreadLocal.withInitial(() -> new boolean[1]);
    private PlainWater() {}
    public static boolean[] here() { return SEEN.get(); }
}
