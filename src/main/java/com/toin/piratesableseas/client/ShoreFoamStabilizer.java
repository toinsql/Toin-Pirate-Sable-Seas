package com.toin.piratesableseas.client;

import java.util.Arrays;

/** Bounded, world-position keyed smoothing for transient gaps in coastal samples. */
final class ShoreFoamStabilizer {
    private static final int SIZE = 256;
    private static final double FADE_TICKS = 24.0;
    private final long[] keys = new long[SIZE * SIZE];
    private final double[] times = new double[SIZE * SIZE];
    private final float[] values = new float[SIZE * SIZE];
    private final boolean[] occupied = new boolean[SIZE * SIZE];

    void clear() {
        Arrays.fill(occupied, false);
    }

    void forget(int x, int z) {
        int index = ((x & 255) << 8) | (z & 255);
        long key = ((long) x << 32) | (z & 0xffffffffL);
        if (occupied[index] && keys[index] == key) occupied[index] = false;
    }

    float sample(int x, int z, double tick, float target) {
        int index = ((x & 255) << 8) | (z & 255);
        long key = ((long) x << 32) | (z & 0xffffffffL);
        if (!occupied[index] || keys[index] != key || tick < times[index] || tick - times[index] > 40.0) {
            occupied[index] = true;
            keys[index] = key;
            times[index] = tick;
            values[index] = target;
            return target;
        }
        double elapsed = tick - times[index];
        times[index] = tick;
        // Rising values respond immediately; brief missing samples fade gradually.
        values[index] = target >= values[index] ? target
                : (float) Math.max(target, values[index] - elapsed / FADE_TICKS);
        return values[index];
    }
}
