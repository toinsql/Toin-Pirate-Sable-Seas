package com.toin.piratesableseas.client;

import com.toin.piratesableseas.hull.HullInteriorQuery;
import net.minecraft.world.level.Level;

/** Reusable mask for the parts of a wave or wake quad outside a hull. */
public final class HullSurfaceMask {
    private static final int MAX_STEPS = 16;
    private final boolean[] visible = new boolean[MAX_STEPS * MAX_STEPS];
    private int steps;
    private int visibleCount;

    public void sample(Level level, double x0, double x1, double z0, double z1,
            float y00, float y01, float y11, float y10) {
        double width = x1 - x0;
        double depth = z1 - z0;
        steps = 1;
        visibleCount = 1;
        visible[0] = true;
        float minY = Math.min(Math.min(y00, y01), Math.min(y11, y10));
        float maxY = Math.max(Math.max(y00, y01), Math.max(y11, y10));
        if (!HullInteriorQuery.mayOverlap(level, x0, x1, minY, maxY, z0, z1)) {
            return;
        }

        steps = Math.clamp((int) Math.ceil(Math.max(width, depth) * 8), 1, MAX_STEPS);
        visibleCount = 0;
        for (int i = 0; i < steps; i++) {
            float u = (i + 0.5f) / steps;
            double x = x0 + width * u;
            for (int j = 0; j < steps; j++) {
                float v = (j + 0.5f) / steps;
                float y = interpolate(y00, y01, y11, y10, u, v);
                boolean wet = !HullInteriorQuery.isDryInterior(level, x, y, z0 + depth * v);
                visible[i * steps + j] = wet;
                if (wet) visibleCount++;
            }
        }
    }

    public boolean isEmpty() { return visibleCount == 0; }
    public boolean isFull() { return visibleCount == steps * steps; }
    public int steps() { return steps; }
    public boolean isVisible(int i, int j) { return visible[i * steps + j]; }

    /** Interpolate within the same two triangles as the original quad. */
    public static float interpolate(float a, float b, float c, float d, float u, float v) {
        if (u <= v) return a * (1 - v) + b * (v - u) + c * u;
        return a * (1 - u) + c * v + d * (u - v);
    }
}
