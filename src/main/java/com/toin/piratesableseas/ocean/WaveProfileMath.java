package com.toin.piratesableseas.ocean;

/**
 * Pure static mathematical helper for wave crest sharpening.
 * Has zero Minecraft / NeoForge dependencies so it can be evaluated identically
 * across client rendering, server physics, and pure unit tests.
 */
public final class WaveProfileMath {

    public static final double MAX_SHARPNESS = 3.0;

    private WaveProfileMath() {
        // Pure static utility class
    }

    /**
     * Applies a smooth crest-peaking transformation to cos(theta) that sharpens
     * positive peaks (crests) while keeping troughs smooth and ensuring:
     * f(theta=0) == 1.0 and f(theta=PI) == -1.0.
     *
     * @param cosTheta  cosine of wave phase, typically in [-1.0, 1.0]
     * @param sharpness crest sharpening exponent (<= 1.0 returns cosTheta unmodified, clamped max 3.0)
     * @return peaked cosine value
     */
    public static double peakedCos(double cosTheta, double sharpness) {
        if (sharpness <= 1.0) {
            return cosTheta;
        }
        double s = Math.min(MAX_SHARPNESS, sharpness);
        double normalized = Math.max(0.0, Math.min(1.0, (cosTheta + 1.0) * 0.5));
        double peaked = Math.pow(normalized, s);
        return peaked * 2.0 - 1.0;
    }

    /**
     * Derivative factor d(peakedCos)/d(theta) / (-sinTheta).
     * <p>
     * When multiplied by -sin(theta), yields the analytical derivative of peakedCos with respect to theta:
     * d(peakedCos)/d(theta) = -sinTheta * peakedDerivativeFactor(cosTheta, sharpness).
     *
     * @param cosTheta  cosine of wave phase, typically in [-1.0, 1.0]
     * @param sharpness crest sharpening exponent (<= 1.0 returns 1.0, clamped max 3.0)
     * @return derivative multiplier factor
     */
    public static double peakedDerivativeFactor(double cosTheta, double sharpness) {
        if (sharpness <= 1.0) {
            return 1.0;
        }
        double s = Math.min(MAX_SHARPNESS, sharpness);
        double normalized = Math.max(1e-6, Math.min(1.0, (cosTheta + 1.0) * 0.5));
        return s * Math.pow(normalized, s - 1.0);
    }
}
