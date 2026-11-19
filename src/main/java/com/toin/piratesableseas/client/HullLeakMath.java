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

    /** Finds the first dry-to-wet crossing along the descending stream, up to its first solid obstacle. */
    static double waterContact(double limit, java.util.function.DoublePredicate submerged) {
        if (submerged.test(0)) return 0;
        double dry = 0;
        for (int i = 1; i <= 24; i++) {
            double wet = limit * i / 24;
            if (!submerged.test(wet)) {
                dry = wet;
                continue;
            }
            for (int refinement = 0; refinement < 7; refinement++) {
                double middle = (dry + wet) * 0.5;
                if (submerged.test(middle)) wet = middle;
                else dry = middle;
            }
            return wet;
        }
        return Double.POSITIVE_INFINITY;
    }

    static double smooth(double value) {
        double t = Math.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
