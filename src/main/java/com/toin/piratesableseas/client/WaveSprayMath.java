package com.toin.piratesableseas.client;

import com.toin.piratesableseas.flood.WaveImpactMath;

/** Cropped material coordinates and coverage, independent of Minecraft/OpenGL. */
public final class WaveSprayMath {
    public static final int TILE = 128, GRID = 4, ATLAS = TILE * GRID;
    public static final double METRES_PER_TILE = 2.4;
    private WaveSprayMath() {}
    private static double hash(int seed) {
        int n = seed * 0x45d9f3b;
        n = (n ^ (n >>> 16)) * 0x45d9f3b;
        return ((n ^ (n >>> 16)) & 0xffff) / 65535.0;
    }
    public static double cropSpan(int variant) { return 0.24 + 0.10 * hash(variant + 13); }
    public static double cropStart(int variant, int axis) { return 0.02 + (0.96 - cropSpan(variant)) * hash(variant * 7 + axis * 97 + 31); }
    public static float atlasU(int variant, double u) { return (float) (((variant & 3) * TILE + 0.5 + u * (TILE - 1)) / ATLAS); }
    public static float atlasV(int variant, double v) { return (float) ((((variant >>> 2) & 3) * TILE + 0.5 + v * (TILE - 1)) / ATLAS); }
    public static double feather(double u, double v, int variant) {
        double x = u * 2 - 1, y = v * 2 - 1;
        double angle = Math.atan2(y, x);
        double rim = 0.90 + 0.055 * Math.sin(angle * 3 + variant) + 0.025 * Math.sin(angle * 5 - variant * 0.7);
        double t = Math.max(0, Math.min(1, (Math.hypot(x, y) - rim * 0.5) / (rim * 0.5)));
        return 1 - t * t * (3 - 2 * t);
    }
    public static double ribbonFeather(double across, double along) {
        double a = Math.max(0, Math.min(1, (1 - Math.abs(across)) / 0.35));
        double b = Math.max(0, Math.min(1, Math.min(along, 1 - along) / 0.22));
        return a * a * (3 - 2 * a) * b * b * (3 - 2 * b);
    }
    static double overflowAcross(double progress) {
        double remaining = 1 - progress;
        return WaveImpactMath.RIM_OVERFLOW * (1 - remaining * remaining * remaining);
    }
    static double overflowElevation(double head, double progress) {
        double drop = Math.min(0.035, head * 0.25) * progress * progress * progress;
        return WaveImpactMath.overflowHeight(head, overflowAcross(progress)) - drop;
    }
    static double railJoinHeight(int edge) {
        return 1 - Math.max(0, edge - 1) * Math.max(0, edge - 1) * 0.25;
    }

    static double runoffPhase(double time) {
        double travel = time * 1.35;
        return travel - Math.floor(travel);
    }
    public static int alpha(double density, double feather) {
        double clean = Math.max(0, Math.min(1, (density - 0.025) / 0.975));
        return (int) Math.round(255 * Math.pow(clean, 0.65) * feather);
    }
    /** Arc length preserves material scale as the curved ribbon steepens. */
    public static double pathLength(double speed, double lift, double gravity, double time) {
        return (primitive(lift, speed) - primitive(lift - gravity * time, speed)) / gravity;
    }
    private static double primitive(double v, double speed) {
        double q = v / speed;
        return 0.5 * (v * Math.hypot(v, speed) + speed * speed * Math.log(q + Math.sqrt(q * q + 1)));
    }
}
