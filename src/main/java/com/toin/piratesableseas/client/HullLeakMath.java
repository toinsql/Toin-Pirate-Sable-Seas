package com.toin.piratesableseas.client;

/** Interpolated pressure and the continuous trajectory of a stream from a puncture. */
final class HullLeakMath {
    private static final double HOLD_TICKS = 12;
    private static final double FADE_TICKS = 6;
    private static final double GRAVITY = 11;

    private HullLeakMath() {}

    record Pressure(double tick, double from, double target) {
        Pressure refresh(double now, double head) { return new Pressure(now, at(now), head); }

        double at(double now) {
            double elapsed = now - tick;
            return (from + (target - from) * smooth(elapsed / 4))
                    * (1 - smooth((elapsed - HOLD_TICKS) / FADE_TICKS));
        }

        boolean expired(double now) { return now - tick >= HOLD_TICKS + FADE_TICKS; }
    }

    static double speed(double head) { return 1.15 + 1.7 * Math.sqrt(head); }
    static double height(double time) { return -0.5 * GRAVITY * time * time; }
    static double verticalSpeed(double time) { return -GRAVITY * time; }

    static double smooth(double value) {
        double t = Math.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
