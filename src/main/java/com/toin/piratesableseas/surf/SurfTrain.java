package com.toin.piratesableseas.surf;

import com.toin.piratesableseas.ocean.SeaSwell;
import net.minecraft.world.level.Level;

/**
 * The waves on their way at one instant. Wave n always arrives at the same moment of world time with the same
 * height, so every client, and later the server, agrees on it without a packet. Slot 0 is the last to arrive.
 */
public final class SurfTrain {
    public static final double PERIOD = 8.4;
    /** Two waves still out at sea, then about a minute of beach memory. */
    public static final int SLOTS = 10;
    private static final int AHEAD = 2;
    private static final double TICKS = 20;

    /** Seconds since the crest reached the shoreline, negative while it is still coming. */
    public final double[] age = new double[SLOTS];
    /** Offshore height in blocks. */
    public final double[] height = new double[SLOTS];
    public final double[] seed = new double[SLOTS];
    public double swellX, swellZ;
    public double seconds;
    /** Number of the wave in slot 0. Slot i holds wave newest - i. */
    public long newest;

    public void set(double seconds, double height, double swellX, double swellZ) {
        this.seconds = seconds;
        this.swellX = swellX;
        this.swellZ = swellZ;
        newest = (long) Math.floor(seconds / PERIOD) + AHEAD;
        for (int i = 0; i < SLOTS; i++) {
            long n = newest - i;
            age[i] = seconds - arrival(n);
            this.height[i] = height * strength(n);
            seed[i] = 40 * hash(n, 3);
        }
    }

    /** Tallest offshore wave that the tables of a beach know. */
    private static final double TALLEST = 4;

    /** The giant wave of the open sea ends over the shoal. The waves that land with it take over what is left, near the place given. */
    public void lift(Level level, double x, double z) {
        if (!SeaSwell.walls(level)) return;
        for (int i = 0; i < SLOTS; i++)
            height[i] = Math.max(height[i], Math.min(TALLEST, height[i] * (1 + 1.5 * SeaSwell.landfall(level, x, z, arrival(newest - i) * TICKS, seconds * TICKS))));
    }

    void copy(SurfTrain o) {
        System.arraycopy(o.age, 0, age, 0, SLOTS);
        System.arraycopy(o.height, 0, height, 0, SLOTS);
        System.arraycopy(o.seed, 0, seed, 0, SLOTS);
        swellX = o.swellX;
        swellZ = o.swellZ;
        seconds = o.seconds;
        newest = o.newest;
    }

    public static double arrival(long n) {
        return n * PERIOD + 1.5 * (hash(n, 1) - 0.5);
    }

    /** Swell comes in sets: a few small ones, then the big ones, then a lull. */
    static double strength(long n) {
        double set = 0.5 - 0.5 * Math.cos(2 * Math.PI * (n + 1.4 * Math.sin(n * 0.37)) / 7);
        return 0.62 + 0.36 * set * set + 0.14 * (hash(n, 2) - 0.5);
    }

    /** Height of the swell offshore for a sea state, before sets and coast. About 1.8 blocks on the mod's normal sea, 3 in a thunderstorm. */
    public static double offshore(double heightScale, double windSpeed, double weather) {
        double sea = 0.95 + 0.42 * heightScale + 0.022 * (windSpeed - 10);
        return Math.clamp(sea * (0.15 + 0.85 * weather), 0.3, 3.6);
    }

    private static double hash(long n, int salt) {
        long v = n * 0x9E3779B97F4A7C15L + salt * 0xC2B2AE3D27D4EB4FL;
        v = (v ^ (v >>> 30)) * 0xBF58476D1CE4E5B9L;
        v = (v ^ (v >>> 27)) * 0x94D049BB133111EBL;
        return ((v ^ (v >>> 31)) >>> 11) * 0x1.0p-53;
    }
}
