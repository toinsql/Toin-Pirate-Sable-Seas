package com.toin.piratesableseas.client;

/** Shared wet-cell corners keep neighbouring flood patches joined without inventing volume. */
public final class FloodSurfaceMath {
    public static final float VISIBLE = 0.001f;
    private FloodSurfaceMath() {}
    public static boolean visibleSurface(float amount, float above, boolean flowing) {
        return flowing || (amount > VISIBLE && above <= VISIBLE);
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
            sum += Math.min(amount, 0.95f) * 0.9f * weight;
            weightSum += weight;
        }
        return weightSum == 0 ? 0 : sum / weightSum;
    }

    public static float height(float h00, float h01, float h11, float h10, float u, float v) {
        return (h00 * (1 - v) + h01 * v) * (1 - u) + (h10 * (1 - v) + h11 * v) * u;
    }
}
