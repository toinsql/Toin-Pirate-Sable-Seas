package com.toin.piratesableseas.hull;

/** Material resistance and independent face repairs; no game dependencies. */
public final class BreachMath {
    /** Share of a blow that is left behind a rope fender. */
    public static final double FENDER = .3;
    /** What the iron point of a ram makes of the same collision. */
    public static final double RAM = 4.5;
    private BreachMath() {}
    public static boolean punctures(double hardness, double resistance, double speed, double impact) {
        if (hardness < 0 || !Double.isFinite(speed) || !Double.isFinite(impact) || impact <= 0) return false;
        double threshold = 3 + Math.max(0, hardness) * 2.5 + Math.sqrt(Math.max(0, resistance)) * 1.5;
        return Math.abs(speed) * impact >= threshold;
    }
    public static int patch(int patches, int face) { return patches | (1 << face); }
    public static boolean patched(int patches, int face) { return (patches & (1 << face)) != 0; }
    public static boolean leaks(int patches, int outer, int inner) {
        return !patched(patches, outer) && !patched(patches, inner);
    }
    public static float inflow(double head, double rate) {
        return (float) (Math.max(0, rate) * Math.sqrt(Math.max(0, Math.min(4, head))) * 0.12);
    }
}
