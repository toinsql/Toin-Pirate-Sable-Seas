package com.toin.piratesableseas.ocean;

/** Shore foam moving towards low shores along the synchronized coastal distance field. */
public final class ShoreFoamMath {
    private static final double CELL = 14.0;
    private static final double CYCLE = 440.0;

    private ShoreFoamMath() {}

    /** The footprint coordinate is held on the nearby shore, keeping the variation stable as foam advances. */
    public static float sample(double x, double z, double distance, double highWall, double confidence,
                               double travelX, double travelZ, double tick, double speedScale, double strength) {
        if (distance <= 0.0 || distance >= 20.0 || confidence <= 0.0 || strength <= 0.0
                || travelX * travelX + travelZ * travelZ < 1e-8
                || com.toin.piratesableseas.surf.SurfPresence.at(x, z)) return 0.0f;
        double shoreX = x + travelX * distance;
        double shoreZ = z + travelZ * distance;
        double variation = Math.clamp(OceanNoise.noise2D(shoreX * 0.035, shoreZ * 0.035), -1.0, 1.0);
        double cutoff = Math.max(0.0, 7.0 - 16.0 * (variation + 1.0) * 0.5);
        double survival = cutoff <= 1e-6 ? 1.0
                : CoastalWaveMath.smooth(cutoff, cutoff + Math.min(2.0, cutoff * 2.0), distance);
        double edge = CoastalWaveMath.smooth(0.0, 1.0, distance);
        double birth = 1.0 - CoastalWaveMath.smooth(18.5, 20.0, distance);
        double patches = 0.0;
        int gx = (int) Math.floor(x / CELL);
        int gz = (int) Math.floor(z / CELL);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int cx = gx + dx, cz = gz + dz;
                double h = hash(cx, cz, 0);
                if (h < 0.32) continue;
                double age = (tick + hash(cx, cz, 1) * CYCLE) % CYCLE;
                if (age < 0.0) age += CYCLE;
                double life = 210.0 + 130.0 * hash(cx, cz, 2);
                if (age >= life) continue;
                double travel = age * 0.022 * Math.clamp(speedScale, 0.0, 1.0);
                double centerX = (cx + 0.5) * CELL + (hash(cx, cz, 3) - 0.5) * 4.0 + travelX * travel;
                double centerZ = (cz + 0.5) * CELL + (hash(cx, cz, 4) - 0.5) * 4.0 + travelZ * travel;
                double sideways = Math.sin(age * 0.025 + h * 6.28) * 1.0;
                centerX -= travelZ * sideways;
                centerZ += travelX * sideways;
                double radius = 3.5 + 1.5 * hash(cx, cz, 5);
                double shape = 1.0 - CoastalWaveMath.smooth(radius * 0.35, radius, Math.hypot(x - centerX, z - centerZ));
                double lifetime = CoastalWaveMath.smooth(0.0, 45.0, age)
                        * (1.0 - CoastalWaveMath.smooth(life - 90.0, life, age));
                patches = Math.min(1.0, patches + shape * lifetime);
            }
        }
        double foam = patches * birth * edge * survival * (1.0 - CoastalWaveMath.smooth(0.0, 0.5, highWall))
                * Math.sqrt(Math.clamp(confidence, 0.0, 1.0)) * Math.clamp(strength, 0.0, 1.0);
        return (float) Math.clamp(foam, 0.0, 1.0);
    }

    private static double hash(int x, int z, int salt) {
        long value = x * 0x9E3779B97F4A7C15L + z * 0xC2B2AE3D27D4EB4FL + salt * 0x165667B19E3779F9L;
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return ((value ^ (value >>> 31)) >>> 11) * 0x1.0p-53;
    }
}
