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
     * Evaluates transient whitecap clusters at world coordinates with default quantity, concentration, and separation.
     *
     * @param wx                world X coordinate
     * @param wz                world Z coordinate
     * @param timeSec           current animation time in seconds
     * @param windSpeed         unused (kept for signature compatibility)
     * @param waveFactor        unused (kept for signature compatibility)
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
        return sampleAmbientWhitecap(wx, wz, timeSec, densityMultiplier, 1.0f, 1.0f, 1.0f);
    }

    /**
     * Evaluates transient whitecap clusters at world coordinates with custom quantity, concentration, and separation.
     * Completely independent of wind speed, wave factor, wave height, strength, or weather.
     */
    public static float sampleAmbientWhitecap(
            double wx,
            double wz,
            float timeSec,
            double windSpeed,
            double waveFactor,
            float densityMultiplier,
            float quantityMultiplier,
            float concentrationMultiplier,
            float separationMultiplier
    ) {
        return sampleAmbientWhitecap(wx, wz, timeSec, densityMultiplier, quantityMultiplier, concentrationMultiplier, separationMultiplier);
    }

    /**
     * Evaluates transient whitecap clusters with explicit wind direction and default multipliers.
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
        return sampleAmbientWhitecap(wx, wz, timeSec, densityMultiplier, 1.0f, 1.0f, 1.0f);
    }

    /**
     * Evaluates transient whitecap clusters with explicit wind direction and full multiplier controls.
     */
    public static float sampleAmbientWhitecap(
            double wx,
            double wz,
            float timeSec,
            double windSpeed,
            double waveFactor,
            float densityMultiplier,
            float quantityMultiplier,
            float concentrationMultiplier,
            float separationMultiplier,
            double windDirX,
            double windDirZ
    ) {
        return sampleAmbientWhitecap(wx, wz, timeSec, densityMultiplier, quantityMultiplier, concentrationMultiplier, separationMultiplier);
    }

    /**
     * Core evaluation of transient whitecap clusters at world coordinates.
     * Generates a small, concentrated core flanked by smaller satellite flecks at random positions.
     * Completely independent of wave strength, speed, height, weather, or wave factor.
     *
     * @param wx                      world X coordinate
     * @param wz                      world Z coordinate
     * @param timeSec                 current animation time in seconds
     * @param densityMultiplier       foam density / opacity multiplier
     * @param quantityMultiplier      frequency / count multiplier of whitecap occurrences
     * @param concentrationMultiplier compactness / sharpness multiplier of the whitecap core
     * @param separationMultiplier    spacing / spread multiplier between whitecaps and satellite flecks
     * @return whitecap intensity in [0.0f, 1.0f]
     */
    public static float sampleAmbientWhitecap(
            double wx,
            double wz,
            float timeSec,
            float densityMultiplier,
            float quantityMultiplier,
            float concentrationMultiplier,
            float separationMultiplier
    ) {
        if (densityMultiplier <= 0.0f || quantityMultiplier <= 0.0f) {
            return 0.0f;
        }

        double cellSize = Math.max(6.0, CELL_SIZE * separationMultiplier);
        int baseCellX = (int) Math.floor(wx / cellSize);
        int baseCellZ = (int) Math.floor(wz / cellSize);

        // Quantity scales repetition frequency: cycle period shortens as quantity rises
        double cyclePeriod = Math.max(2.0, CYCLE_PERIOD / Math.max(0.05, (double) quantityMultiplier));

        // Concentration tightens the central core and sharpens falloff
        double coreRadius = CORE_RADIUS / Math.max(0.3, Math.sqrt(concentrationMultiplier));
        float coreFalloffPower = (float) Math.max(1.0, 1.0 + concentrationMultiplier);
        double fleckRadiusScale = 1.0 / Math.max(0.5, Math.sqrt(concentrationMultiplier));

        // Separation scales distance between core and lateral satellite flecks
        double satSeparation = Math.max(0.1, (double) separationMultiplier);

        // Bounding distance around cluster center
        double maxBound = Math.max(4.0, 3.5 * satSeparation + 1.5);
        double maxBoundSq = maxBound * maxBound;

        float maxIntensity = 0.0f;

        // Check 3x3 neighborhood around current position so clusters near cell edges are continuous
        for (int dx = -1; dx <= 1; dx++) {
            int cx = baseCellX + dx;
            for (int dz = -1; dz <= 1; dz++) {
                int cz = baseCellZ + dz;

                long h = hashCell(cx, cz);

                // Temporal phase offset for this cell
                double phase = ((h & 0xFFFF) / 65535.0) * cyclePeriod;
                double t = (timeSec + phase) % cyclePeriod;
                if (t < 0.0) {
                    t += cyclePeriod;
                }
                if (t >= ACTIVE_DURATION) {
                    continue; // Currently dormant
                }

                // Center position inside cell (with padding so it doesn't bunch at the border)
                double cellOffsetX = (((h >>> 16) & 0xFF) / 255.0) * (cellSize - 6.0) + 3.0;
                double cellOffsetZ = (((h >>> 24) & 0xFF) / 255.0) * (cellSize - 6.0) + 3.0;

                // Drift smoothly over time (independent of wind speed)
                double drift = t * 0.45;
                double clusterX = cx * cellSize + cellOffsetX + DEFAULT_WIND_DIR_X * drift;
                double clusterZ = cz * cellSize + cellOffsetZ + DEFAULT_WIND_DIR_Z * drift;

                double relX = wx - clusterX;
                double relZ = wz - clusterZ;
                double distSq = relX * relX + relZ * relZ;

                // Bounding distance check
                if (distSq > maxBoundSq) {
                    continue;
                }

                double satSpread = (1.3 + (((h >>> 40) & 0xFF) / 255.0) * 0.7) * satSeparation;
                // The outermost satellite center is 1.1 times the spread, and no fleck is wider than 0.4.
                double support = Math.max(coreRadius, satSpread * 1.1 + 0.40 * fleckRadiusScale);
                double paddedSupport = support * (1.0 + 1e-12);
                if (distSq > paddedSupport * paddedSupport) continue;

                double dist = Math.sqrt(distSq);

                // 1. Central concentrated core
                float core = 0.0f;
                if (dist < coreRadius) {
                    float u = (float) (dist / coreRadius);
                    float falloff = 1.0f - u * u;
                    core = (float) Math.pow(falloff, coreFalloffPower);
                }

                // 2. Smaller satellite flecks on the side
                double satAngle = (((h >>> 32) & 0xFF) / 255.0) * 2.0 * Math.PI;

                float satellites = 0.0f;

                // Satellite 1: forward-side
                double s1X = Math.cos(satAngle) * satSpread;
                double s1Z = Math.sin(satAngle) * satSpread;
                satellites = Math.max(satellites, sampleFleck(relX - s1X, relZ - s1Z, 0.40 * fleckRadiusScale, 0.75f, coreFalloffPower));

                // Satellite 2: opposite side
                double s2X = Math.cos(satAngle + 2.1) * (satSpread * 1.1);
                double s2Z = Math.sin(satAngle + 2.1) * (satSpread * 1.1);
                satellites = Math.max(satellites, sampleFleck(relX - s2X, relZ - s2Z, 0.32 * fleckRadiusScale, 0.65f, coreFalloffPower));

                // Satellite 3: lateral trailing fleck
                double s3X = Math.cos(satAngle - 1.9) * (satSpread * 0.85);
                double s3Z = Math.sin(satAngle - 1.9) * (satSpread * 0.85);
                satellites = Math.max(satellites, sampleFleck(relX - s3X, relZ - s3Z, 0.28 * fleckRadiusScale, 0.60f, coreFalloffPower));

                float clusterSpatial = Math.max(core, satellites);
                if (clusterSpatial == 0.0f) continue;
                double life = Math.sin((t / ACTIVE_DURATION) * Math.PI);
                float clusterTotal = clusterSpatial * (float) (life * life);

                if (clusterTotal > maxIntensity) {
                    maxIntensity = clusterTotal;
                }
            }
        }

        if (maxIntensity <= 0.0f) {
            return 0.0f;
        }

        double densityScale = Math.max(0.0, (double) densityMultiplier);
        double result = maxIntensity * densityScale;
        return (float) Math.clamp(result, 0.0, 1.0);
    }

    private static float sampleFleck(double dx, double dz, double radius, float peakAlpha, float falloffPower) {
        double dSq = dx * dx + dz * dz;
        if (dSq >= radius * radius) {
            return 0.0f;
        }
        float u = (float) (Math.sqrt(dSq) / radius);
        float falloff = 1.0f - u * u;
        return (float) Math.pow(falloff, falloffPower) * peakAlpha;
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
