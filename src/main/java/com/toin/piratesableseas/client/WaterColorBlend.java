package com.toin.piratesableseas.client;

/**
 * Pure helper for RGB color blending without Minecraft dependencies.
 */
public final class WaterColorBlend {

    private WaterColorBlend() {}

    /**
     * Linearly interpolates between two packed RGB colors (0xRRGGBB).
     *
     * @param a starting color (at t = 0)
     * @param b ending color (at t = 1)
     * @param t interpolation parameter [0.0, 1.0]
     * @return blended packed RGB color
     */
    public static int lerpRgb(int a, int b, float t) {
        if (Float.isNaN(t) || t <= 0.0f) {
            return a;
        }
        if (t >= 1.0f) {
            return b;
        }

        int rA = (a >> 16) & 0xFF;
        int gA = (a >> 8) & 0xFF;
        int bA = a & 0xFF;

        int rB = (b >> 16) & 0xFF;
        int gB = (b >> 8) & 0xFF;
        int bB = b & 0xFF;

        int r = Math.min(255, Math.max(0, Math.round(rA + (rB - rA) * t)));
        int g = Math.min(255, Math.max(0, Math.round(gA + (gB - gA) * t)));
        int bCh = Math.min(255, Math.max(0, Math.round(bA + (bB - bA) * t)));

        return (r << 16) | (g << 8) | bCh;
    }
}
