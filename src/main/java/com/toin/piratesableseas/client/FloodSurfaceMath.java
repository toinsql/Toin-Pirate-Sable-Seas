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
        float sum = 0; int count = 0;
        for (int z = vz - 1; z <= vz; z++) for (int x = vx - 1; x <= vx; x++) {
            if (x < 0 || z < 0 || x >= sx || z >= sz) continue;
            float amount = levels[(y * sz + z) * sx + x];
            if (amount > VISIBLE) { sum += Math.min(amount, 0.95f) * 0.9f; count++; }
        }
        return count == 0 ? 0 : sum / count;
    }

    public static float height(float h00, float h01, float h11, float h10, float u, float v) {
        return (h00 * (1 - v) + h01 * v) * (1 - u) + (h10 * (1 - v) + h11 * v) * u;
    }
}
