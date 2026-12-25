package com.toin.piratesableseas.client;

import java.util.Arrays;

/** Flow-sprite continuity only; all geometry uses the current frame's wave. */
final class FloodIngressAnimation {
    private final float[] activity;
    private double lastTime = Double.NaN;
    private boolean alive;
    /** First and last flowing cell. The hold between them is all there is to draw. */
    int first, last = -1;

    FloodIngressAnimation(int sx, int sy, int sz) {
        activity = new float[sx * sz * sy];
    }

    void clear() {
        if (alive) Arrays.fill(activity, 0);
        alive = false;
        first = 0; last = -1;
        lastTime = Double.NaN;
    }

    /** @param wet whether any cell is set. Almost always no water comes in anywhere. */
    void apply(boolean[] cells, boolean wet, double time) {
        if (!wet && !alive) {
            first = 0; last = -1;
            lastTime = time;
            return;
        }
        apply(cells, time);
    }

    void apply(boolean[] cells, double time) {
        boolean reset = !Double.isFinite(lastTime) || time < lastTime || time - lastTime > 10;
        float blend = reset ? 1 : (float) -Math.expm1(-(time - lastTime) / 1.2); // 60 ms at 20 TPS.
        lastTime = time;
        alive = false;
        first = cells.length; last = -1;
        for (int i = 0; i < cells.length; i++) {
            float target = cells[i] ? 1 : 0;
            activity[i] = reset ? target : activity[i] + (target - activity[i]) * blend;
            // Keep the flow sprite through brief contact gaps; this state has
            // no access to vertex heights or stored water.
            cells[i] = activity[i] > 0.01f;
            if (cells[i]) { alive = true; first = Math.min(first, i); last = i; }
            else if (target == 0) activity[i] = 0;
            else alive = true;
        }
    }
}
