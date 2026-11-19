package com.toin.piratesableseas.flood;

/** Short, slow pouring, with a separate stationary atomized cloud. */
public final class BucketPourMath {
    public static final float SPEED = 0.24f;
    public static final int MIST_LIFETIME = 14;
    private BucketPourMath() {}
    public static float volume(float value) { return Float.isFinite(value) ? Math.max(0, Math.min(1, value)) : 0; }
    public static double initialVelocity(double source, boolean mist) { return mist ? 0 : source * 0.75; }
    public static double horizontal(double previous, boolean mist) { return mist ? 0 : previous * 0.94; }
    public static double vertical(double previous, boolean mist) { return mist ? 0 : previous * 0.94 - 0.025; }
}
