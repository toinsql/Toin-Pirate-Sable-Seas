package com.toin.piratesableseas.surf;

/**
 * The surf as plain functions of place and time. Nothing here is accumulated or sent over the network:
 * whoever knows the terrain and the world time gets the same wave. The shaders repeat the marked constants.
 */
public final class SurfMath {
    public static final double GRAVITY = 9.81;
    /** Blocks from the beach where the swell starts to feel it, and where it is fully up. */
    public static final double FEEL = 44, GROWN = 26;
    /** Height over depth at which a crest falls. */
    public static final double BREAKING = 0.74;
    /** Extra run, in blocks, spent on climbing one block. */
    public static final double CLIMB = 3.1;

    private SurfMath() {}

    public static double smooth(double a, double b, double x) {
        double t = Math.clamp((x - a) / (b - a), 0.0, 1.0);
        return t * t * (3 - 2 * t);
    }

    /** Crest speed. Shallow water slows it, which bunches the waves up and turns them to face the beach. */
    public static double speed(double depth) {
        return Math.clamp(0.52 * Math.sqrt(GRAVITY * Math.max(depth, 0)), 1.5, 4.4);
    }

    /** Green's law: the same energy in less water stands taller. */
    public static double growth(double depth) {
        return Math.sqrt(Math.sqrt(7 / Math.clamp(depth, 0.7, 7.0)));
    }

    /** Share of the offshore height that moves the water here, by the share of it that stands here as a wave. */
    public static double pull(double swell, double depth) {
        return Math.sqrt(Math.max(swell, 0)) * growth(depth);
    }

    public static double shoaling(double depth) {
        return growth(depth) / (BREAKING * Math.max(depth, 0.7));
    }

    /** Height left in a broken wave rolling over this depth. */
    public static double boreHeight(double depth) {
        return 0.16 + 0.44 * Math.min(depth, 3.2);
    }

    /**
     * Height of a crest over the sea around it.
     * @param pose pose of its outline, see {@link SurfShape}
     * @param broken how much of the broken wave is left, 0 before it falls
     */
    public static double standing(double offshore, double depth, double pose, double broken) {
        double height = offshore * growth(depth);
        if (broken <= 0) return height;
        double low = Math.min(height, depth + 0.45), spent = smooth(3.2, 5, pose);
        low += (Math.min(low, boreHeight(depth)) - low) * spent;
        return height + (low - height) * broken;
    }

    /** What is left of a crest by the seconds since it reached the shoreline, where the swash takes over. */
    public static double landed(double age) {
        return 1 - smooth(-0.05, 0.9, age);
    }

    /** Uneven crests: each wave is taller in some places than in others. Repeated in surf.glsl. */
    public static double unevenness(double x, double z, double seed) {
        return 1 + 0.17 * Math.sin(x * 0.083 + z * 0.047 + seed * 2.1)
                + 0.15 * Math.sin(z * 0.091 - x * 0.039 + seed * 3.7)
                + 0.09 * Math.sin((x + z) * 0.23 + seed * 5.3);
    }

    /** How much of the swell reaches a shore facing this way. The lee side keeps more than half. Repeated in surf_shore.vsh. */
    public static double exposure(double toX, double toZ, double swellX, double swellZ) {
        return 0.79 + 0.21 * (toX * swellX + toZ * swellZ);
    }

    /**
     * Where a wave has carried the water, by seconds since its crest: a pull out to sea before it, a shove towards the
     * beach as it goes by and a slow way back. In parts of {@link #slosh}, and zero again before the wave after next.
     */
    public static double carry(double after) {
        if (after <= PULL || after >= REST) return 0;
        if (after < -SHOVE) return -OUT * smooth(PULL, -SHOVE, after);
        if (after < CARRIED) return (1 + OUT) * smooth(-SHOVE, CARRIED, after) - OUT;
        return 1 - smooth(CARRIED, REST, after);
    }

    /** Its rate, which is the speed of the water in blocks per second for a slosh of one block. */
    public static double current(double after) {
        if (after <= PULL || after >= REST) return 0;
        if (after < -SHOVE) return -OUT * slope(PULL, -SHOVE, after);
        if (after < CARRIED) return (1 + OUT) * slope(-SHOVE, CARRIED, after);
        return -slope(CARRIED, REST, after);
    }

    private static double slope(double a, double b, double x) {
        double t = (x - a) / (b - a);
        return 6 * t * (1 - t) / (b - a);
    }

    private static final double PULL = -2.6, SHOVE = 0.5, CARRIED = 0.9, REST = 7.8, OUT = 0.38;

    /** Blocks the water travels under a wave of this height. Never faster than the crest that carries it. */
    public static double slosh(double height, double speed) {
        return Math.min(1.45 * Math.min(height, 2), 0.52 * speed);
    }

    /** Farthest run of a swash, in blocks over flat ground. Repeated in surf.glsl. */
    public static double reach(double height) {
        return height <= 0.12 ? 0 : 0.6 + 3.6 * height;
    }

    /** Fraction of that run covered after some seconds: a fast rush up and a slower return. Repeated in surf.glsl. */
    public static double rush(double age) {
        if (age <= 0 || age >= UP + DOWN) return 0;
        double t = age < UP ? 1 - age / UP : (age - UP) / DOWN;
        return 1 - t * t;
    }

    public static final double UP = 1.5, DOWN = 3.7;
}
