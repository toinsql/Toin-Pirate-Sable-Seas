package com.toin.piratesableseas.client;

import com.toin.piratesableseas.flood.WaveImpactMath;
import java.util.Arrays;

/** History of water crossing the lip. Each row of the sheet reads the water that has reached it. */
final class RimRunoff {
    private static final int HISTORY = 32;
    private static final int MAX_TRAVEL_TICKS = 28;
    private static final double MAX_HEAD = 0.26;
    private final float[] head = new float[HISTORY * 3];
    private long lastTick = Long.MIN_VALUE;
    private long lastWetTick;

    boolean advance(long tick, HullWaveContact.Contact contact) {
        if (tick == lastTick) return true;
        if (lastTick == Long.MIN_VALUE || tick < lastTick || tick - lastTick >= HISTORY) {
            Arrays.fill(head, 0);
            lastTick = tick - 1;
            lastWetTick = tick - HISTORY;
        }
        double left = contact == null ? 0 : contact.leftHead();
        double center = contact == null ? 0 : contact.centerHead();
        double right = contact == null ? 0 : contact.rightHead();
        for (long t = lastTick + 1; t <= tick; t++) {
            int before = index(t - 1), next = index(t);
            // Keep a continuing flow between samples, and start or increase it
            // only at the frame where the new water is observed.
            boolean observed = t == tick;
            head[next] = interpolateMissing(head[before], left, observed);
            head[next + 1] = interpolateMissing(head[before + 1], center, observed);
            head[next + 2] = interpolateMissing(head[before + 2], right, observed);
            if (head[next] + head[next + 1] + head[next + 2] > 0) lastWetTick = t;
        }
        lastTick = tick;
        return tick - lastWetTick <= MAX_TRAVEL_TICKS + 1;
    }

    double headAt(double tick, double across, double progress, double drop) {
        double fallTicks = Math.min(MAX_TRAVEL_TICKS, 20 * Math.sqrt(2 * Math.max(0, drop) / WaveImpactMath.GRAVITY));
        double source = tick - 1 - progress * fallTicks;
        long earlier = (long) Math.floor(source);
        double a = across(index(earlier), across), b = across(index(earlier + 1), across);
        return a + (b - a) * (source - earlier);
    }

    private double across(int row, double along) {
        double lane = Math.clamp(along * 2, 0, 2);
        int first = Math.min(1, (int) lane);
        double a = head[row + first], b = head[row + first + 1];
        return a + (b - a) * (lane - first);
    }

    private static int index(long tick) { return ((int) tick & (HISTORY - 1)) * 3; }

    private static float interpolateMissing(float previous, double target, boolean observed) {
        return approach(previous, observed ? target : Math.min(previous, target));
    }

    private static float approach(float previous, double head) {
        double target = Math.min(MAX_HEAD, head);
        double next = previous + (target - previous) * (target > previous ? 0.72 : 0.38);
        return next < 0.0005 ? 0 : (float) next;
    }
}
