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

    record Droplet(double age, double life, double sideways, double upward, double inward, double size, int style) {}

    /** Short overlapping emissions, with stable timing across frames and pressure updates. */
    static Droplet nozzleDrop(long opening, int lane, double tick) {
        double stagger = lane * 1.61;
        long slot = (long) Math.floor((tick + stagger) / 14);
        long seed = opening ^ (0x9e3779b97f4a7c15L * (lane + 1));
        double age = tick - birth(seed, slot, stagger);
        if (age < 0) {
            slot--;
            age = tick - birth(seed, slot, stagger);
        }
        seed += slot * 31;
        age /= 20;
        // The longest lifetime is shorter than the closest possible pair of releases in a lane.
        double life = 0.26 + 0.13 * noise(seed + 1);
        if (age >= life) return null;
        return new Droplet(age, life, (noise(seed + 2) - 0.5) * 2.1, (noise(seed + 3) - 0.22) * 1.6,
                0.55 + noise(seed + 4) * 1.05, 0.015 + noise(seed + 5) * 0.014, (int) (16 * noise(seed + 6)));
    }

    private static double birth(long seed, long slot, double stagger) {
        return slot * 14.0 - stagger + 6 * noise(seed + slot * 31);
    }

    private static double noise(long seed) {
        seed = (seed ^ (seed >>> 30)) * 0xbf58476d1ce4e5b9L;
        seed = (seed ^ (seed >>> 27)) * 0x94d049bb133111ebL;
        return ((seed ^ (seed >>> 31)) >>> 11) * 0x1.0p-53;
    }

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
