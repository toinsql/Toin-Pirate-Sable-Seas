package com.toin.piratesableseas.ocean;

/**
 * Pure static mathematical helper for high-energy storm whitecap calculation.
 * <p>
 * Focuses intense, radiant whitecaps specifically on the sharpest (trochoidal/peaked)
 * and largest wave crests during storms (height multiplier &gt;= 2.5x).
 * Has zero Minecraft / NeoForge dependencies so it can be evaluated identically
 * across client rendering, server physics, and pure unit tests.
 */
public final class StormFoamMath {

    /** Default wave height multiplier threshold to activate storm whitecaps. */
    public static final double DEFAULT_TRIGGER_THRESHOLD = 2.5;

    /** Default wind angle in degrees matching OceanConfig. */
    public static final double DEFAULT_WIND_ANGLE = 32.0;

    /** Pre-computed default wind unit vector X component. */
    public static final double DEFAULT_WIND_DIR_X = Math.cos(Math.toRadians(DEFAULT_WIND_ANGLE));

    /** Pre-computed default wind unit vector Z component. */
    public static final double DEFAULT_WIND_DIR_Z = Math.sin(Math.toRadians(DEFAULT_WIND_ANGLE));

    /** Maximum allowed opacity ceiling for storm foam whitecaps. */
    public static final float MAX_STORM_FOAM_OPACITY = 0.95f;

    private static volatile double triggerThreshold = DEFAULT_TRIGGER_THRESHOLD;

    private StormFoamMath() {
        // Pure static utility class
    }

    /**
     * Gets the active wave height multiplier threshold required to trigger storm whitecaps.
     */
    public static double getTriggerThreshold() {
        return triggerThreshold;
    }

    /**
     * Sets the active wave height multiplier threshold required to trigger storm whitecaps.
     *
     * @param threshold new threshold (clamped between 0.1 and 10.0)
     */
    public static void setTriggerThreshold(double threshold) {
        triggerThreshold = Math.clamp(threshold, 0.1, 10.0);
    }

    /**
     * Resets the storm whitecap trigger threshold to its default value (2.5).
     */
    public static void resetTriggerThreshold() {
        triggerThreshold = DEFAULT_TRIGGER_THRESHOLD;
    }

    /**
     * Checks whether high-energy storm whitecap calculation should be active.
     *
     * @param heightMultiplier effective wave height multiplier (including weather intensity)
     * @param threshold        minimum height multiplier threshold
     * @return true if storm whitecaps are active
     */
    public static boolean isStormActive(double heightMultiplier, double threshold) {
        return heightMultiplier >= threshold;
    }

    /**
     * Checks whether high-energy storm whitecap calculation should be active using the active trigger threshold.
     *
     * @param heightMultiplier effective wave height multiplier (including weather intensity)
     * @return true if storm whitecaps are active
     */
    public static boolean isStormActive(double heightMultiplier) {
        return isStormActive(heightMultiplier, triggerThreshold);
    }

    /**
     * Computes the storm whitecap foam opacity in [0.0, 0.95] for a given surface point.
     *
     * @param crestElevationAboveRest wave surface elevation above sea rest level (e.g. vertY - baseWaterLevel)
     * @param heightMultiplier        effective wave height scale (calm 0.35 .. storm 2.5 .. hurricane 3.5)
     * @param waveSharpness           wave crest peaking/sharpness exponent (1.0 = smooth swell, &gt;1.3 = sharp trochoidal)
     * @param windSpeed               wind speed in m/s
     * @param timeSec                 current animation time in seconds
     * @param wx                      world X coordinate
     * @param wz                      world Z coordinate
     * @param threshold               activation height threshold (typically 2.5)
     * @param windDirX                wind direction unit vector X component
     * @param windDirZ                wind direction unit vector Z component
     * @return storm whitecap foam alpha in [0.0, 0.95]
     */
    public static float computeStormFoamIntensity(
            double crestElevationAboveRest,
            double heightMultiplier,
            double waveSharpness,
            double windSpeed,
            double timeSec,
            double wx,
            double wz,
            double threshold,
            double windDirX,
            double windDirZ
    ) {
        // 1. Inactive check: dormant during calm/normal seas below threshold
        if (heightMultiplier < threshold) {
            return 0.0f;
        }

        // 2. Sharpness gate: rounded swells do not break into whitecaps
        if (waveSharpness <= 1.05) {
            return 0.0f;
        }
        double sharpnessFactor = smoothstep(1.1, 1.6, waveSharpness);

        // 3. Crest height gate: only crests sufficiently above sea level receive storm foam
        double excess = crestElevationAboveRest - (threshold * 0.7);
        if (excess <= 0.0) {
            return 0.0f;
        }

        // 4. Wind-sheared high-frequency turbulent pattern:
        // Advection / drift along wind direction over time
        double driftSpeed = 0.60 + 0.04 * Math.max(0.0, windSpeed);
        double drift = timeSec * driftSpeed;
        double advectedX = wx - windDirX * drift;
        double advectedZ = wz - windDirZ * drift;

        // Coordinates aligned with wind direction
        double perpX = -windDirZ;
        double perpZ = windDirX;
        double par = advectedX * windDirX + advectedZ * windDirZ;
        double perp = advectedX * perpX + advectedZ * perpZ;

        // High-frequency streaks stretched 3x along wind at frequency 0.45
        double freq = 0.45;
        double u = (par / 3.0) * freq;
        double v = perp * freq;

        // High-frequency Simplex noise in [-1.0, 1.0] mapped to [0.0, 1.0]
        double simplexNoise = (OceanNoise.noise2D(u, v) + 1.0) * 0.5;

        // High-frequency harmonic ripple noise
        double ripplePhase = (par * 1.8 + perp * 0.9) - timeSec * 3.0;
        double rippleNoise = 0.5 + 0.5 * Math.sin(ripplePhase);

        // Combined turbulent wind-streak noise
        double turbulenceNoise = 0.65 * simplexNoise + 0.35 * rippleNoise;

        // 5. Intensity calculation:
        // Height ramp transitions smoothly above threshold to full storm breaking scale
        double stormRamp = smoothstep(threshold, threshold + 0.7, heightMultiplier);
        double baseIntensity = smoothstep(0.0, 1.8, excess) * stormRamp;
        double pattern = smoothstep(0.35, 0.75, turbulenceNoise);
        double alpha = Math.clamp(baseIntensity * sharpnessFactor * pattern * 1.35, 0.0, (double) MAX_STORM_FOAM_OPACITY);

        return (float) alpha;
    }

    /**
     * Computes the storm whitecap foam opacity using default wind direction.
     */
    public static float computeStormFoamIntensity(
            double crestElevationAboveRest,
            double heightMultiplier,
            double waveSharpness,
            double windSpeed,
            double timeSec,
            double wx,
            double wz,
            double threshold
    ) {
        return computeStormFoamIntensity(
                crestElevationAboveRest,
                heightMultiplier,
                waveSharpness,
                windSpeed,
                timeSec,
                wx,
                wz,
                threshold,
                DEFAULT_WIND_DIR_X,
                DEFAULT_WIND_DIR_Z
        );
    }

    /**
     * Computes the storm whitecap foam opacity using active threshold and default wind direction.
     */
    public static float computeStormFoamIntensity(
            double crestElevationAboveRest,
            double heightMultiplier,
            double waveSharpness,
            double windSpeed,
            double timeSec,
            double wx,
            double wz
    ) {
        return computeStormFoamIntensity(
                crestElevationAboveRest,
                heightMultiplier,
                waveSharpness,
                windSpeed,
                timeSec,
                wx,
                wz,
                triggerThreshold,
                DEFAULT_WIND_DIR_X,
                DEFAULT_WIND_DIR_Z
        );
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
