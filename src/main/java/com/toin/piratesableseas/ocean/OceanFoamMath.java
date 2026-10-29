package com.toin.piratesableseas.ocean;

/**
 * Pure static mathematical helper for ocean surface whitecaps.
 * <p>
 * Evaluates transient, concentrated whitecap clusters featuring a dense compact core
 * flanked by smaller satellite flecks at randomized ocean locations.
 * Zero Minecraft or NeoForge dependencies: evaluates identically across client rendering,
 * server physics, and pure JUnit 5 unit tests.
 */
public final class OceanFoamMath {

    /** Default wind angle in degrees matching OceanConfig. */
    public static final double DEFAULT_WIND_ANGLE = 32.0;

    /** Pre-computed default wind unit vector X component. */
    public static final double DEFAULT_WIND_DIR_X = Math.cos(Math.toRadians(DEFAULT_WIND_ANGLE));

    /** Pre-computed default wind unit vector Z component. */
    public static final double DEFAULT_WIND_DIR_Z = Math.sin(Math.toRadians(DEFAULT_WIND_ANGLE));

    /** Grid cell size in meters for stochastic whitecap distribution. */
    public static final double CELL_SIZE = 16.0;

    /** Periodic time cycle in seconds per cell. */
    public static final double CYCLE_PERIOD = 14.0;

    /** Active whitecap lifespan in seconds (~3.2 seconds). */
    public static final double ACTIVE_DURATION = 3.2;

    /** Radius of the central concentrated whitecap core in meters. */
    public static final double CORE_RADIUS = 1.1;

    private OceanFoamMath() {
        // Pure static utility
    }

    /**
     * Evaluates transient whitecap clusters at world coordinates.
     *
     * @param wx                world X coordinate
     * @param wz                world Z coordinate
     * @param timeSec           current animation time in seconds
     * @param windSpeed         wind speed in m/s
     * @param waveFactor        enclosure/shore wave damping factor in [0.0, 1.0]
     * @param densityMultiplier user-configured foam density multiplier
     * @return whitecap intensity in [0.0f, 1.0f]
     */
    public static float sampleAmbientWhitecap(
            double wx,
            double wz,
            float timeSec,
            double windSpeed,
            double waveFactor,
            float densityMultiplier
    ) {
        return sampleAmbientWhitecap(
                wx,
                wz,
                timeSec,
                windSpeed,
                waveFactor,
                densityMultiplier,
                DEFAULT_WIND_DIR_X,
                DEFAULT_WIND_DIR_Z
        );
    }

    /**
     * Evaluates transient whitecap clusters with explicit wind direction.
     */
    public static float sampleAmbientWhitecap(
            double wx,
            double wz,
            float timeSec,
            double windSpeed,
            double waveFactor,
            float densityMultiplier,
            double windDirX,
            double windDirZ
    ) {
        if (waveFactor <= 0.0 || windSpeed <= 0.0 || densityMultiplier <= 0.0f) {
            return 0.0f;
        }

        int baseCellX = (int) Math.floor(wx / CELL_SIZE);
        int baseCellZ = (int) Math.floor(wz / CELL_SIZE);

        float maxIntensity = 0.0f;

        // Check 3x3 neighborhood around current position so clusters near cell edges are continuous
        for (int dx = -1; dx <= 1; dx++) {
            int cx = baseCellX + dx;
            for (int dz = -1; dz <= 1; dz++) {
                int cz = baseCellZ + dz;

                long h = hashCell(cx, cz);

                // Temporal phase offset for this cell
                double phase = ((h & 0xFFFF) / 65535.0) * CYCLE_PERIOD;
                double t = (timeSec + phase) % CYCLE_PERIOD;
                if (t < 0.0) {
                    t += CYCLE_PERIOD;
                }
                if (t >= ACTIVE_DURATION) {
                    continue; // Currently dormant
                }

                // Smooth bell curve lifecycle over ACTIVE_DURATION
                double progress = t / ACTIVE_DURATION;
                double life = Math.sin(progress * Math.PI);
                life = life * life; // smooth attack and decay

                // Center position inside cell (with padding so it doesn't bunch at the border)
                double cellOffsetX = (((h >>> 16) & 0xFF) / 255.0) * (CELL_SIZE - 6.0) + 3.0;
                double cellOffsetZ = (((h >>> 24) & 0xFF) / 255.0) * (CELL_SIZE - 6.0) + 3.0;

                // Drift with wind over time
                double drift = t * (0.25 + 0.02 * windSpeed);
                double clusterX = cx * CELL_SIZE + cellOffsetX + windDirX * drift;
                double clusterZ = cz * CELL_SIZE + cellOffsetZ + windDirZ * drift;

                double relX = wx - clusterX;
                double relZ = wz - clusterZ;
                double distSq = relX * relX + relZ * relZ;

                // Bounding distance check: beyond 4 meters from cluster center, contribution is 0
                if (distSq > 16.0) {
                    continue;
                }

                double dist = Math.sqrt(distSq);

                // 1. Central concentrated core ("so so small and concentrated")
                float core = 0.0f;
                if (dist < CORE_RADIUS) {
                    float u = (float) (dist / CORE_RADIUS);
                    float falloff = 1.0f - u * u;
                    core = falloff * falloff; // concentrated quadratic falloff
                }

                // 2. Smaller satellite flecks on the side ("with smaller ones out of the concentration on the side")
                double satAngle = (((h >>> 32) & 0xFF) / 255.0) * 2.0 * Math.PI;
                double satSpread = 1.3 + (((h >>> 40) & 0xFF) / 255.0) * 0.7; // 1.3m to 2.0m from center

                float satellites = 0.0f;

                // Satellite 1: forward-side
                double s1X = Math.cos(satAngle) * satSpread;
                double s1Z = Math.sin(satAngle) * satSpread;
                satellites = Math.max(satellites, sampleFleck(relX - s1X, relZ - s1Z, 0.40, 0.75f));

                // Satellite 2: opposite side
                double s2X = Math.cos(satAngle + 2.1) * (satSpread * 1.1);
                double s2Z = Math.sin(satAngle + 2.1) * (satSpread * 1.1);
                satellites = Math.max(satellites, sampleFleck(relX - s2X, relZ - s2Z, 0.32, 0.65f));

                // Satellite 3: lateral trailing fleck
                double s3X = Math.cos(satAngle - 1.9) * (satSpread * 0.85);
                double s3Z = Math.sin(satAngle - 1.9) * (satSpread * 0.85);
                satellites = Math.max(satellites, sampleFleck(relX - s3X, relZ - s3Z, 0.28, 0.60f));

                float clusterSpatial = Math.max(core, satellites);
                float clusterTotal = clusterSpatial * (float) life;

                if (clusterTotal > maxIntensity) {
                    maxIntensity = clusterTotal;
                }
            }
        }

        if (maxIntensity <= 0.0f) {
            return 0.0f;
        }

        double windScale = Math.clamp(windSpeed / 12.0, 0.0, 1.5);
        double densityScale = Math.max(0.0, (double) densityMultiplier);
        double waveScale = Math.clamp(waveFactor, 0.0, 1.0);

        double result = maxIntensity * windScale * densityScale * waveScale;
        return (float) Math.clamp(result, 0.0, 1.0);
    }

    private static float sampleFleck(double dx, double dz, double radius, float peakAlpha) {
        double dSq = dx * dx + dz * dz;
        if (dSq >= radius * radius) {
            return 0.0f;
        }
        float u = (float) (Math.sqrt(dSq) / radius);
        float falloff = 1.0f - u * u;
        return falloff * falloff * peakAlpha;
    }

    private static long hashCell(int cx, int cz) {
        long h = (long) cx * 73856093L ^ (long) cz * 19349663L;
        h = (h ^ (h >>> 16)) * 0x45d9f3bL;
        h = (h ^ (h >>> 16)) * 0x45d9f3bL;
        return h ^ (h >>> 16);
    }

    /**
     * Standard cubic Hermite smoothstep interpolation [0.0, 1.0].
     */
    public static double smoothstep(double edge0, double edge1, double x) {
        if (Math.abs(edge1 - edge0) < 1e-9) {
            return x >= edge1 ? 1.0 : 0.0;
        }
        double t = Math.clamp((x - edge0) / (edge1 - edge0), 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }
}
