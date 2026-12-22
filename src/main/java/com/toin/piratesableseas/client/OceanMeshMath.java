package com.toin.piratesableseas.client;

/**
 * Pure math helpers for continuous LOD mesh geomorphing and face height sampling.
 * Standalone testable with zero Minecraft dependencies.
 */
public final class OceanMeshMath {

    private OceanMeshMath() {
        // Static utility class
    }

    /** Geometric face selection, independent of a dry hull's camera fluid state. */
    public static boolean isViewBelowSurface(boolean cameraInWater, double cameraY, double surfaceY) {
        return cameraInWater || cameraY < surfaceY - 0.05;
    }

    /**
     * Standard cubic Hermite smoothstep interpolation [0.0, 1.0].
     */
    public static double smoothstep(double edge0, double edge1, double x) {
        if (x <= edge0) return 0.0;
        if (x >= edge1) return 1.0;
        double t = (x - edge0) / (edge1 - edge0);
        return t * t * (3.0 - 2.0 * t);
    }

    /**
     * Evaluates the exact height of a coarser mesh quad's triangular faces at world position (wx, wz).
     * <p>
     * Matches the triangulation rendered on the GPU (split along diagonal V00-V11):
     * Triangle 1 (v >= u): V00, V01, V11
     * Triangle 2 (u >= v): V00, V11, V10
     *
     * @param buffer Pre-allocated vertex height buffer of the coarser ring
     * @param wx     World X coordinate
     * @param wz     World Z coordinate
     * @param minX   Grid minimum X
     * @param minZ   Grid minimum Z
     * @param step   Grid step size in blocks (e.g. 4 for Ring 1, 16 for Ring 2)
     * @param steps  Number of grid intervals along each axis
     * @param count  Stride per row (steps + 1)
     * @return Exact 3D height on the coarser mesh triangular face
     */
    public static float sampleFaceHeight(
            float[] buffer,
            double wx,
            double wz,
            int minX,
            int minZ,
            int step,
            int steps,
            int count
    ) {
        double fx = (wx - minX) / (double) step;
        double fz = (wz - minZ) / (double) step;

        int i = Math.clamp((int) Math.floor(fx), 0, steps - 1);
        int j = Math.clamp((int) Math.floor(fz), 0, steps - 1);
        float u = (float) (fx - i);
        float v = (float) (fz - j);

        int idx00 = i * count + j;
        int idx01 = idx00 + 1;
        int idx10 = (i + 1) * count + j;
        int idx11 = idx10 + 1;

        return interpolateFace(buffer[idx00], buffer[idx01], buffer[idx10], buffer[idx11], u, v);
    }

    static float interpolateFace(float y00, float y01, float y10, float y11, float u, float v) {
        if (v >= u) {
            return y00 + u * (y11 - y01) + v * (y01 - y00);
        } else {
            return y00 + u * (y10 - y00) + v * (y11 - y10);
        }
    }

    /**
     * Smoothly morphs a finer vertex height towards the coarser mesh face height over a transition band.
     *
     * @param fineY      Full quality fine mesh height
     * @param faceY      Coarser mesh face height sampled via {@link #sampleFaceHeight}
     * @param cDist      Chebyshev distance from grid snap center: max(|wx - snapX|, |wz - snapZ|)
     * @param blendStart Distance from center where transition begins
     * @param blendWidth Width of transition zone in blocks
     * @return Morphed height that smoothly connects to the coarser mesh face
     */
    public static float morphToFace(
            float fineY,
            float faceY,
            double cDist,
            double blendStart,
            double blendWidth
    ) {
        if (cDist <= blendStart) {
            return fineY;
        }
        double alpha = smoothstep(blendStart, blendStart + blendWidth, cDist);
        return (float) ((1.0 - alpha) * fineY + alpha * faceY);
    }

    /**
     * Water surface opacity configuration (Alpha range: 0.0f = fully transparent, 1.0f = 100% solid/opaque).
     * You can adjust these values here:
     * - WATER_MIN_OPACITY: Opacity when looking straight down vertically into the water.
     * - WATER_MAX_OPACITY: Opacity when looking horizontally across waves at grazing angles.
     */
    public static final float WATER_MIN_OPACITY = 0.62f;
    public static final float WATER_MAX_OPACITY = 0.89f;

    /**
     * Calculates grazing factor and modulates water alpha based on viewing angle from camera.
     * Horizontal grazing view: alpha scales towards WATER_MAX_OPACITY.
     * Overhead view (looking straight down): alpha stays at WATER_MIN_OPACITY.
     */
    public static float computeFresnelAlpha(double wx, double wz, float vertY, double camX, double camY, double camZ) {
        double horizDist = Math.hypot(wx - camX, wz - camZ);
        double dy = Math.abs(vertY - camY);
        float grazingFactor = (float) Math.min(1.0, horizDist / (horizDist + dy * 2.2 + 0.8));
        return WATER_MIN_OPACITY + grazingFactor * (WATER_MAX_OPACITY - WATER_MIN_OPACITY);
    }

    /**
     * Clamps and balances RGB tinting based on grazing angle to prevent over-saturation
     * and pitch-dark blue on overlapping wave crests.
     */
    public static float balanceWaterColor(float val, float minFloor, float skyTarget, float fresnel) {
        if (val >= 0.95f) return val; // preserve foam white
        float lift = fresnel * 0.22f;
        float balanced = val + lift * (skyTarget - val);
        return Math.max(minFloor, Math.min(1.0f, balanced));
    }
}
