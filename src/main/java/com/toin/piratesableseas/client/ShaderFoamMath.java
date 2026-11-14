package com.toin.piratesableseas.client;

/** Material conversion for packs that replace the custom ocean foam shader. */
public final class ShaderFoamMath {
    private ShaderFoamMath() {}

    /** Source red is foam coverage, not a grey albedo or its almost-opaque source alpha. */
    public static int texturePixel(int sourceAbgr, double contrast) {
        double value = Math.pow((sourceAbgr & 255) / 255.0, contrast);
        int alpha = (int) Math.round(value * 255);
        // White RGB even at alpha zero avoids dark borders in filtered/mipped foam.
        return alpha << 24 | 0x00ffffff;
    }

    public static float vertexAlpha(float temporal, double density, double opacity, double crest, double heightGain) {
        double height = Math.clamp(0.80 + 0.50 * Math.clamp((crest + 0.15) * heightGain * 0.85, -0.6, 2), 0.2, 2.2);
        double coverage = Math.clamp(temporal * 1.35 * density * 1.25 * height, 0, 1);
        return (float) Math.clamp(Math.sqrt(coverage) * opacity, 0, 1);
    }

    /** Boost existing foam only after subtracting the uncovered part of the simulated mask. */
    public static float coveredAlpha(float texture, float mask) {
        return Math.clamp((texture - (1 - mask)) * 3, 0, 1);
    }
}
