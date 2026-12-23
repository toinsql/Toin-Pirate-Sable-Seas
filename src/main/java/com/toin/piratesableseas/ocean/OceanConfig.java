package com.toin.piratesableseas.ocean;

/**
 * Immutable configuration state representing global ocean wave characteristics.
 * <p>
 * Supports physical wind speed, directional heading, amplitude/speed/steepness scaling,
 * spectral octave count, stochastic randomness, spatial distance variation, and atmospheric presets.
 */
public record OceanConfig(
        double heightScale,
        double speedScale,
        double steepnessScale,
        double windAngle,
        double windSpeed,
        int octaves,
        double randomness,
        double distance,
        double widthScale,
        double sharpnessScale,
        long seed
) {

    public static final double DEFAULT_WIND_ANGLE = 32.0;
    public static final double DEFAULT_WIND_SPEED = 10.0;
    public static final long DEFAULT_SEED = 0x5EAE_5EA5L;
    public static final int DEFAULT_OCTAVES = 8;
    public static final double DEFAULT_DISTANCE = 32.0;
    public static final double DEFAULT_WIDTH_SCALE = 1.0;
    public static final double DEFAULT_SHARPNESS_SCALE = 1.0;

    public static final OceanConfig DEFAULT = new OceanConfig(
            1.0, 1.0, 1.0, DEFAULT_WIND_ANGLE, DEFAULT_WIND_SPEED, DEFAULT_OCTAVES, 1.0, DEFAULT_DISTANCE, DEFAULT_WIDTH_SCALE, DEFAULT_SHARPNESS_SCALE, DEFAULT_SEED
    );

    /**
     * Backwards-compatible 10-parameter constructor defaulting sharpnessScale to DEFAULT_SHARPNESS_SCALE.
     */
    public OceanConfig(
            double heightScale,
            double speedScale,
            double steepnessScale,
            double windAngle,
            double windSpeed,
            int octaves,
            double randomness,
            double distance,
            double widthScale,
            long seed
    ) {
        this(heightScale, speedScale, steepnessScale, windAngle, windSpeed, octaves, randomness, distance, widthScale, DEFAULT_SHARPNESS_SCALE, seed);
    }

    /**
     * Backwards-compatible 9-parameter constructor defaulting widthScale and sharpnessScale to defaults.
     */
    public OceanConfig(
            double heightScale,
            double speedScale,
            double steepnessScale,
            double windAngle,
            double windSpeed,
            int octaves,
            double randomness,
            double distance,
            long seed
    ) {
        this(heightScale, speedScale, steepnessScale, windAngle, windSpeed, octaves, randomness, distance, DEFAULT_WIDTH_SCALE, DEFAULT_SHARPNESS_SCALE, seed);
    }

    /**
     * Backwards-compatible 8-parameter constructor defaulting distance, widthScale, and sharpnessScale to defaults.
     */
    public OceanConfig(
            double heightScale,
            double speedScale,
            double steepnessScale,
            double windAngle,
            double windSpeed,
            int octaves,
            double randomness,
            long seed
    ) {
        this(heightScale, speedScale, steepnessScale, windAngle, windSpeed, octaves, randomness, DEFAULT_DISTANCE, DEFAULT_WIDTH_SCALE, DEFAULT_SHARPNESS_SCALE, seed);
    }

    // Keep DEFAULT as the calibration reference for the physics and legacy presets.
    public static final OceanConfig SAILING = DEFAULT.withDistance(2).withRandomness(3)
            .withHeightScale(2).withSharpnessScale(2);

    public enum Preset {
        CALM(0.35, 0.70, 0.40, DEFAULT_WIND_ANGLE, 3.5, 8, 0.80, 20.0, 1.60),
        GENTLE(0.70, 0.85, 0.70, DEFAULT_WIND_ANGLE, 6.5, 8, 0.90, 26.0, 1.30),
        NORMAL(1.00, 1.00, 1.00, DEFAULT_WIND_ANGLE, 10.0, 8, 1.00, 32.0, 1.00),
        ROUGH(1.60, 1.20, 1.15, DEFAULT_WIND_ANGLE, 16.0, 10, 1.10, 42.0, 1.10),
        STORMY(2.40, 1.45, 1.25, DEFAULT_WIND_ANGLE, 24.0, 12, 1.20, 52.0, 0.90),
        HURRICANE(3.50, 1.75, 1.35, DEFAULT_WIND_ANGLE, 36.0, 14, 1.30, 68.0, 0.80);

        public final double heightScale;
        public final double speedScale;
        public final double steepnessScale;
        public final double windAngle;
        public final double windSpeed;
        public final int octaves;
        public final double randomness;
        public final double distance;
        public final double widthScale;

        Preset(double heightScale, double speedScale, double steepnessScale,
               double windAngle, double windSpeed, int octaves, double randomness, double distance, double widthScale) {
            this.heightScale = heightScale;
            this.speedScale = speedScale;
            this.steepnessScale = steepnessScale;
            this.windAngle = windAngle;
            this.windSpeed = windSpeed;
            this.octaves = octaves;
            this.randomness = randomness;
            this.distance = distance;
            this.widthScale = widthScale;
        }

        Preset(double heightScale, double speedScale, double steepnessScale,
               double windAngle, double windSpeed, int octaves, double randomness, double distance) {
            this(heightScale, speedScale, steepnessScale, windAngle, windSpeed, octaves, randomness, distance, 1.0);
        }

        public OceanConfig applyTo(OceanConfig current) {
            return new OceanConfig(
                    this.heightScale,
                    this.speedScale,
                    this.steepnessScale,
                    current.windAngle(), // preserve custom wind direction when changing preset
                    this.windSpeed,
                    this.octaves,
                    this.randomness,
                    this.distance,
                    this.widthScale,
                    current.sharpnessScale(), // preserve custom sharpness when changing preset
                    current.seed()
            );
        }
    }

    public OceanConfig {
        // Clamp and normalize parameters to physically valid ranges
        heightScale = Math.max(0.0, Math.min(5.0, heightScale));
        speedScale = Math.max(0.1, Math.min(4.0, speedScale));
        steepnessScale = Math.max(0.0, Math.min(1.5, steepnessScale));
        windAngle = ((windAngle % 360.0) + 360.0) % 360.0;
        windSpeed = Math.max(1.0, Math.min(50.0, windSpeed));
        octaves = Math.max(4, Math.min(16, octaves));
        // Remove upper limit of randomness: allow unbounded stochastic variation (min 0.0)
        randomness = Math.max(0.0, randomness);
        // Distance setting controls spatial scale / wavelength separation between wave variations
        distance = Math.max(2.0, Math.min(500.0, distance));
        // Width scale controls base/trough width without altering crest sharpness
        widthScale = Math.max(0.5, Math.min(3.0, widthScale));
        // Sharpness scale controls crest sharpening exponent multiplier
        sharpnessScale = Math.max(0.5, Math.min(3.0, sharpnessScale));
    }

    public double windDirX() {
        return Math.cos(Math.toRadians(windAngle));
    }

    public double windDirZ() {
        return Math.sin(Math.toRadians(windAngle));
    }

    public OceanConfig withHeightScale(double newHeight) {
        return new OceanConfig(newHeight, speedScale, steepnessScale, windAngle, windSpeed, octaves, randomness, distance, widthScale, sharpnessScale, seed);
    }

    public OceanConfig withSpeedScale(double newSpeed) {
        return new OceanConfig(heightScale, newSpeed, steepnessScale, windAngle, windSpeed, octaves, randomness, distance, widthScale, sharpnessScale, seed);
    }

    public OceanConfig withSteepnessScale(double newSteepness) {
        return new OceanConfig(heightScale, speedScale, newSteepness, windAngle, windSpeed, octaves, randomness, distance, widthScale, sharpnessScale, seed);
    }

    public OceanConfig withWindAngle(double newAngle) {
        return new OceanConfig(heightScale, speedScale, steepnessScale, newAngle, windSpeed, octaves, randomness, distance, widthScale, sharpnessScale, seed);
    }

    public OceanConfig withWindSpeed(double newWindSpeed) {
        return new OceanConfig(heightScale, speedScale, steepnessScale, windAngle, newWindSpeed, octaves, randomness, distance, widthScale, sharpnessScale, seed);
    }

    public OceanConfig withOctaves(int newOctaves) {
        return new OceanConfig(heightScale, speedScale, steepnessScale, windAngle, windSpeed, newOctaves, randomness, distance, widthScale, sharpnessScale, seed);
    }

    public OceanConfig withRandomness(double newRandomness) {
        return new OceanConfig(heightScale, speedScale, steepnessScale, windAngle, windSpeed, octaves, newRandomness, distance, widthScale, sharpnessScale, seed);
    }

    public OceanConfig withDistance(double newDistance) {
        return new OceanConfig(heightScale, speedScale, steepnessScale, windAngle, windSpeed, octaves, randomness, newDistance, widthScale, sharpnessScale, seed);
    }

    public OceanConfig withWidthScale(double newWidthScale) {
        return new OceanConfig(heightScale, speedScale, steepnessScale, windAngle, windSpeed, octaves, randomness, distance, newWidthScale, sharpnessScale, seed);
    }

    public OceanConfig withSharpnessScale(double newSharpnessScale) {
        return new OceanConfig(heightScale, speedScale, steepnessScale, windAngle, windSpeed, octaves, randomness, distance, widthScale, newSharpnessScale, seed);
    }

    public OceanConfig withSeed(long newSeed) {
        return new OceanConfig(heightScale, speedScale, steepnessScale, windAngle, windSpeed, octaves, randomness, distance, widthScale, sharpnessScale, newSeed);
    }
}
