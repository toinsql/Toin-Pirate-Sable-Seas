package com.toin.piratesableseas.ocean;

/**
 * Pure static mathematical helper for ocean surface foam, whitecaps, caustics, and peak highlights.
 * <p>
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

    /** Whitecap pulse period in seconds. */
    public static final double WHITECAP_PERIOD = 4.0;

    /** Transient whitecap active pulse duration in seconds (~2.5 to 3.8 seconds). */
    public static final double WHITECAP_PULSE_DURATION = 3.2;

    private OceanFoamMath() {
        // Pure static utility
    }

    /**
     * Evaluates ambient transient whitecaps using continuous procedural noise with temporal drift.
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
     * Evaluates ambient transient whitecaps with explicit wind direction.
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

        // 1. Offset coordinates with wind direction and temporal drift
        double drift = timeSec * 0.5;
        double nx = (wx + windDirX * drift) * 0.08;
        double nz = (wz + windDirZ * drift) * 0.08;

        // 2. Continuous 2-frequency procedural noise in [0.0, 1.0]
        double n1 = (OceanNoise.noise2D(nx, nz) + 1.0) * 0.5;
        double n2 = (OceanNoise.noise2D(nx * 2.15 + 1.37, nz * 2.15 + 2.81) + 1.0) * 0.5;
        double noiseVal = 0.65 * n1 + 0.35 * n2;

        // 3. Smooth transient whitecap pulse lasting ~3.2 seconds over periodic time
        double localTime = (timeSec + (wx * 0.04 + wz * 0.03)) % WHITECAP_PERIOD;
        if (localTime < 0.0) {
            localTime += WHITECAP_PERIOD;
        }

        double pulse = 0.0;
        if (localTime < WHITECAP_PULSE_DURATION) {
            double progress = localTime / WHITECAP_PULSE_DURATION; // 0.0 to 1.0
            double bell = Math.sin(progress * Math.PI);
            pulse = smoothstep(0.0, 1.0, bell);
        }

        // 4. Scaling with wind speed, density multiplier, and wave factor
        double windScale = Math.clamp(windSpeed / 15.0, 0.0, 1.5);
        double densityScale = Math.max(0.0, (double) densityMultiplier);
        double waveScale = Math.clamp(waveFactor, 0.0, 1.0);

        double result = noiseVal * pulse * windScale * densityScale * waveScale;
        return (float) Math.clamp(result, 0.0, 1.0);
    }

    /**
     * Computes trailing water caustics factor in wave troughs / depressions behind passing wave crests.
     *
     * @param waveHeightRel       relative wave height elevation (elevation above sea level)
     * @param previousCrestEnergy accumulated energy/height of the preceding crest
     * @param waveFactor          wave damping factor in [0.0, 1.0]
     * @return caustic factor in [0.0f, 1.0f]
     */
    public static float computeTrailingCausticFactor(
            double waveHeightRel,
            double previousCrestEnergy,
            double waveFactor
    ) {
        if (waveFactor <= 0.0 || waveHeightRel >= -0.1 || previousCrestEnergy <= 0.05) {
            return 0.0f;
        }

        // Activates in depressions (waveHeightRel < -0.1) and ramps smoothly as depth increases
        double depth = -0.1 - waveHeightRel;
        double depthFactor = smoothstep(0.0, 0.7, depth);

        // Scales with residual energy of the passing crest
        double energyFactor = smoothstep(0.05, 0.4, previousCrestEnergy);

        double waveScale = Math.clamp(waveFactor, 0.0, 1.0);
        double caustic = depthFactor * energyFactor * waveScale;

        return (float) Math.clamp(caustic, 0.0, 1.0);
    }

    /**
     * Computes high-apex wave peak foam highlight factor strictly at the highest crest apex.
     *
     * @param waveHeightRel relative wave elevation
     * @param maxAmplitude  maximum expected Gerstner amplitude
     * @param sharpness     crest peaking / trochoidal sharpness
     * @param waveFactor    wave damping factor in [0.0, 1.0]
     * @return peak foam factor in [0.0f, 1.0f]
     */
    public static float computePeakFoamFactor(
            double waveHeightRel,
            double maxAmplitude,
            double sharpness,
            double waveFactor
    ) {
        if (waveFactor <= 0.0 || maxAmplitude <= 0.0) {
            return 0.0f;
        }

        // Activates strictly at the highest 12-15% apex (waveHeightRel > maxAmplitude * 0.85)
        double threshold = maxAmplitude * 0.85;
        if (waveHeightRel <= threshold) {
            return 0.0f;
        }

        // Smoothstep transition to prevent harsh clipping
        double crestProgress = (waveHeightRel - threshold) / (maxAmplitude - threshold);
        double basePeak = smoothstep(0.0, 1.0, crestProgress);

        // Boosted when sharpness > 0.6
        double sharpnessBoost = 1.0 + (sharpness > 0.6 ? (sharpness - 0.6) * 0.5 : 0.0);
        double waveScale = Math.clamp(waveFactor, 0.0, 1.0);

        double peakFoam = basePeak * sharpnessBoost * waveScale;
        return (float) Math.clamp(peakFoam, 0.0, 1.0);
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
