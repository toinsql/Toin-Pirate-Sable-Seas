package com.toin.piratesableseas.client;

/** Material conversion for packs that replace the custom ocean foam shader. */
public final class ShaderFoamMath {
    private ShaderFoamMath() {}

    /** Source red is foam coverage, not a grey albedo or its almost-opaque source alpha. */
    public static int texturePixel(int sourceAbgr, double contrast) {
        double value = Math.pow((sourceAbgr & 255) / 255.0, contrast);
        double t = Math.clamp((value - 0.06) / 0.30, 0, 1);
        int alpha = (int) Math.round(t * t * (3 - 2 * t) * 255);
        // White RGB even at alpha zero avoids dark borders in filtered/mipped foam.
        return alpha << 24 | 0x00ffffff;
    }

    public static float vertexAlpha(float temporal, double density, double opacity, double crest, double heightGain) {
        double height = Math.clamp(0.80 + 0.50 * Math.clamp((crest + 0.15) * heightGain * 0.85, -0.6, 2), 0.2, 2.2);
        double coverage = Math.clamp(temporal * 1.35 * density * 1.25 * height, 0, 1);
        return (float) Math.clamp(coverage * (2 - coverage) * opacity * 1.6, 0, 1);
    }
}
