package com.toin.piratesableseas.client;

import java.util.function.IntPredicate;

/** Shared wet-cell corners keep neighbouring flood patches joined without inventing volume. */
public final class FloodSurfaceMath {
    public static final float VISIBLE = 0.001f;
    public static final float ALPHA = 0.64f;
    private FloodSurfaceMath() {}
    public static boolean visibleSurface(float amount, float aboveAlpha, boolean flowing, boolean full) {
        // Falling water above cannot replace this pool until it has support.
        return (flowing || amount > VISIBLE) && (!full || aboveAlpha < 1);
    }

    public static float remainingAlpha(float aboveAlpha) {
        float coverage = Math.max(0, Math.min(1, aboveAlpha));
        // The upper film takes over without making the hull behind both layers darker.
        return (1 - coverage) / (1 - ALPHA * coverage);
    }

    public static void updateFullCells(float[] levels, boolean[] full) {
        // Render-only hysteresis: a small transfer around 0.98 must not switch
        // the pool and its receiving fan between different layers every frame.
        for (int i = 0; i < levels.length; i++) full[i] = levels[i] >= (full[i] ? 0.95f : 0.995f);
    }

    public static int receivingLayer(boolean[] full, int layer, int column, int openingY, int height, IntPredicate solid) {
        int y = openingY;
        while (y > 0 && !solid.test(y - 1) && !full[(y - 1) * layer + column]) y--;
        while (y + 1 < height && full[y * layer + column] && !solid.test(y + 1)) y++;
        return y;
    }

    public static float depth(float amount) {
        // Keep thin films, but meet the next cell continuously at full volume
        // rather than jumping from a capped 0.855 surface to the next block.
        return amount <= 0.95f ? amount * 0.9f : 0.855f + (amount - 0.95f) * 2.9f;
    }

    public static double fallingHeight(double start, double landing, double t) {
        return start + (landing - start) * t * t;
    }

    public static float corner(float[] levels, int sx, int sz, int y, int vx, int vz) {
        float sum = 0, weightSum = 0;
        for (int z = vz - 1; z <= vz; z++) for (int x = vx - 1; x <= vx; x++) {
            if (x < 0 || z < 0 || x >= sx || z >= sz) continue;
            float amount = levels[(y * sz + z) * sx + x];
            if (amount <= 0) continue;
            // A tiny arriving parcel must not suddenly count as an entire wet
            // neighbour and halve an established pool's shared corner height.
            float weight = Math.min(1, amount / 0.04f);
            weight = weight * weight * (3 - 2 * weight);
            sum += depth(amount) * weight;
            weightSum += weight;
        }
        return weightSum == 0 ? 0 : sum / weightSum;
    }

    public static float height(float h00, float h01, float h11, float h10, float u, float v) {
        return (h00 * (1 - v) + h01 * v) * (1 - u) + (h10 * (1 - v) + h11 * v) * u;
    }

    /** Surface between the four corners of the two rendered flood triangles. */
    static double triangleHeight(float h00, float h01, float h11, float h10, double u, double v) {
        return (1 - Math.max(u, v)) * h00 + Math.min(u, v) * h11
                + (u <= v ? (v - u) * h01 : (u - v) * h10);
    }
}
