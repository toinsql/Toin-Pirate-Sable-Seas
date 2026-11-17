package com.toin.piratesableseas.client;

import java.util.Arrays;

/** Short render-only runoff continuity; the ocean contact itself never lags. */
final class FloodIngressAnimation {
    private final int sx, sy, sz;
    private final float[] excess, activity;
    private final boolean[] sources;
    private double lastTime = Double.NaN;

    FloodIngressAnimation(int sx, int sy, int sz) {
        this.sx = sx; this.sy = sy; this.sz = sz;
        excess = new float[(sx + 1) * (sz + 1) * sy];
        activity = new float[sx * sz * sy];
        sources = new boolean[excess.length];
    }

    void clear() {
        Arrays.fill(excess, 0);
        Arrays.fill(activity, 0);
        Arrays.fill(sources, false);
        lastTime = Double.NaN;
    }

    void apply(float[] vertices, boolean[] cells, boolean[] contacts, float[] water, double time) {
        boolean reset = !Double.isFinite(lastTime) || time < lastTime || time - lastTime > 10;
        float blend = reset ? 1 : (float) -Math.expm1(-(time - lastTime) / 1.2); // 60 ms at 20 TPS.
        lastTime = time;
        for (int y = 0; y < sy; y++) for (int z = 0; z <= sz; z++) for (int x = 0; x <= sx; x++) {
            int i = (y * (sz + 1) + z) * (sx + 1) + x;
            float pool = FloodSurfaceMath.corner(water, sx, sz, y, x, z);
            float target = Math.max(0, vertices[i] - pool);
            sources[i] = contacts[i] || (!reset && sources[i]);
            // A falling wave immediately lowers its contact edge. Only water
            // already inside the ship takes a moment to run down into the pool.
            excess[i] = sources[i] ? target : reset ? target : excess[i] + (target - excess[i]) * blend;
            vertices[i] = pool + excess[i];
        }
        for (int i = 0; i < cells.length; i++) {
            float target = cells[i] ? 1 : 0;
            activity[i] = reset ? target : activity[i] + (target - activity[i]) * blend;
            // Keep the flow sprite and receiving patch through brief contact
            // gaps, instead of switching the whole pool's appearance each frame.
            cells[i] = activity[i] > 0.01f;
        }
    }
}
