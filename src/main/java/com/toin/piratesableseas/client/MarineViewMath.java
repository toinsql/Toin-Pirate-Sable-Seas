package com.toin.piratesableseas.client;

/** Unsigned 16-bit texture encoding shared by hull bounds and wave heights. */
public final class MarineViewMath {
    private MarineViewMath() {}

    public static int encode(double value, double range) {
        return (int) Math.round(Math.clamp(value / range, 0.0, 1.0) * 65535.0);
    }

    public static double decode(int value, double range) {
        return value * range / 65535.0;
    }

    public static int pack(int x, int y, int z, boolean high) {
        int shift = high ? 8 : 0;
        return 0xff000000 | ((z >> shift) & 255) << 16 | ((y >> shift) & 255) << 8 | ((x >> shift) & 255);
    }
}
