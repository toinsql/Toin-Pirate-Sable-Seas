package com.toin.piratesableseas.flood;

/** Shared thresholds for server and client flood interaction. */
public final class FloodEntityMath {
    private FloodEntityMath() {}

    public static boolean swimming(float feet, float above) {
        return feet >= 0.4f && (feet >= 0.9f || above > 0);
    }

    public static boolean eyesInWater(float eye) { return eye >= 0.7f; }

    public static double wadingFactor(float feet) { return 1.0 - 0.35 * feet; }
}
