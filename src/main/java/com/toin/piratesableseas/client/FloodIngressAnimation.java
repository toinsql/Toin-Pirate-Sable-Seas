package com.toin.piratesableseas.client;

import java.util.Arrays;

/** Flow-sprite continuity only; all geometry uses the current frame's wave. */
final class FloodIngressAnimation {
    private final float[] activity;
    private double lastTime = Double.NaN;

    FloodIngressAnimation(int sx, int sy, int sz) {
        activity = new float[sx * sz * sy];
    }

    void clear() {
        Arrays.fill(activity, 0);
        lastTime = Double.NaN;
    }

    void apply(boolean[] cells, double time) {
        boolean reset = !Double.isFinite(lastTime) || time < lastTime || time - lastTime > 10;
        float blend = reset ? 1 : (float) -Math.expm1(-(time - lastTime) / 1.2); // 60 ms at 20 TPS.
        lastTime = time;
        for (int i = 0; i < cells.length; i++) {
            float target = cells[i] ? 1 : 0;
            activity[i] = reset ? target : activity[i] + (target - activity[i]) * blend;
            // Keep the flow sprite through brief contact gaps; this state has
            // no access to vertex heights or stored water.
            cells[i] = activity[i] > 0.01f;
        }
    }
}
