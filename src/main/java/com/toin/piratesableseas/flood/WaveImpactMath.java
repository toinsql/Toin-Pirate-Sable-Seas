package com.toin.piratesableseas.flood;

import com.toin.piratesableseas.hull.HullCrestMask;
import com.toin.piratesableseas.hull.HullInteriorMap;

/** Ballistic spray in blocks/seconds; no Minecraft or Sable dependencies. */
public final class WaveImpactMath {
    public static final double GRAVITY = 9.8;
    public static final int COOLDOWN_TICKS = 6;
    public static final double SPLASH_SECONDS = 1.5;
    public static double splashScale(double age) {
        if (age <= 0 || age >= SPLASH_SECONDS) return 0;
        if (age < 0.3) return Math.sin(age / 0.3 * Math.PI * 0.5);
        double t = (age - 0.3) / (SPLASH_SECONDS - 0.3);
        return 1 - t * t * (3 - 2 * t);
    }
    public record Landing(int x, int y, int z, double time, boolean interior) {}
    private WaveImpactMath() {}
    /** Hull velocity relative to water, projected onto the struck face's outward normal. */
    public static double closingSpeed(double vx, double vy, double vz, double nx, double ny, double nz) {
        double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
        return length > 1e-9 ? Math.max(0, (vx * nx + vy * ny + vz * nz) / length) : 0;
    }
    /** Gerstner uses k*(D dot P) + omega*t, so crests travel along -D.
     * The incoming face's outward normal points toward the source, along +D. */
    public static boolean facesWave(double normalX, double normalZ, double windX, double windZ) {
        double length = Math.hypot(normalX, normalZ) * Math.hypot(windX, windZ);
        return length > 1e-9 && normalX * windX + normalZ * windZ > 0.1 * length;
    }
    public static double speed(double head) { return 2 + Math.min(2, Math.max(0, head) * 0.5); }
    public static double lift(double head) { return 1.5 + Math.min(1, Math.max(0, head) * 0.3); }
    public static double height(double y, double lift, double seconds) { return y + lift * seconds - 0.5 * GRAVITY * seconds * seconds; }
    public static float volume(double head, double rate) { return (float) (Math.max(0, rate) * Math.sqrt(Math.max(0, Math.min(6, head))) * 0.16); }
    public static float fade(double age, double duration) {
        return (float) Math.max(0, Math.min(1, age / 0.08) * Math.min(1, (duration + 0.2 - age) / 0.2));
    }
    public static Landing landing(HullInteriorMap map, HullInteriorMap.SolidQuery solid, HullCrestMask.Rim rim, double head) {
        double velocity = speed(head), up = lift(head), previousY = rim.y() + 0.03;
        for (int step = 1; step <= 100; step++) {
            double t = step * 0.025;
            double px = rim.x() - rim.dx() * (0.06 + velocity * t);
            double py = height(rim.y() + 0.03, up, t);
            double pz = rim.z() - rim.dz() * (0.06 + velocity * t);
            int x = (int) Math.floor(px), y = (int) Math.floor(py), z = (int) Math.floor(pz);
            if (y < map.minY()) return null;
            if (y <= map.maxY() && solid.isSolid(x, y, z)) {
                boolean top = py < previousY && previousY >= y + 1;
                return new Landing(x, y + 1, z, t, top && map.isInterior(x, y + 1, z));
            }
            previousY = py;
        }
        return null;
    }
}
