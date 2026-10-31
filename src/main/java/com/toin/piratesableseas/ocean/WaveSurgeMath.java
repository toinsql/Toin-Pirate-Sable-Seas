package com.toin.piratesableseas.ocean;

/**
 * Pure static mathematical helper for wave undertow and crest surge calculation.
 * <p>
 * Evaluates horizontal velocity impulses induced by large approaching waves (undertow pulling
 * backward) and passing crests (surge pushing forward).
 * Has zero Minecraft / NeoForge dependencies so it can be evaluated identically
 * across client, server physics, and pure unit tests.
 */
public final class WaveSurgeMath {

    /**
     * 2D horizontal wave surge / undertow velocity vector in blocks per tick.
     *
     * @param vx velocity component along the X axis
     * @param vz velocity component along the Z axis
     */
    public record SurgeVelocity(double vx, double vz) {
        public static final SurgeVelocity ZERO = new SurgeVelocity(0.0, 0.0);
    }

    public static final double SAMPLE_DISTANCE_AHEAD = 8.0;     // blocks ahead where approaching/passing wave is sampled
    public static final double MIN_WAVE_HEIGHT_THRESHOLD = 1.2; // meters; only large waves create noticeable undertow/surge
    public static final double MAX_UNDERTOW_SPEED = 0.08;       // blocks/tick backward pull
    public static final double MAX_SURGE_SPEED = 0.18;          // blocks/tick forward push

    private WaveSurgeMath() {
        // Pure static utility class
    }

    /**
     * Computes the horizontal wave surge or undertow velocity for a given water surface sample.
     *
     * @param waveHeight         wave surface height at the entity's position
     * @param waveHeightAhead    wave surface height 8.0m ahead along the wave propagation direction
     * @param seaLevel           resting sea level elevation
     * @param windDirX           wave propagation unit vector X component
     * @param windDirZ           wave propagation unit vector Z component
     * @param waveFactor         shoreline / enclosure wave factor in [0.0, 1.0]
     * @param strengthMultiplier configurable surge strength multiplier
     * @return horizontal surge velocity vector in blocks/tick
     */
    public static SurgeVelocity computeSurge(
            double waveHeight, double waveHeightAhead, double seaLevel,
            double windDirX, double windDirZ, double waveFactor, double strengthMultiplier
    ) {
        if (waveFactor <= 0.05 || strengthMultiplier <= 0.0) {
            return SurgeVelocity.ZERO;
        }

        double currentElevation = waveHeight - seaLevel;
        double aheadElevation = waveHeightAhead - seaLevel;
        double waveAmp = Math.max(currentElevation, aheadElevation);
        if (waveAmp < MIN_WAVE_HEIGHT_THRESHOLD) {
            return SurgeVelocity.ZERO;
        }

        double slope = (waveHeightAhead - waveHeight) / SAMPLE_DISTANCE_AHEAD;
        double sizeFactor = Math.min(1.0, (waveAmp - MIN_WAVE_HEIGHT_THRESHOLD) / 2.5);

        if (slope > 0.02) {
            double pullFactor = Math.min(1.0, slope / 0.25) * sizeFactor;
            double speed = -pullFactor * MAX_UNDERTOW_SPEED * waveFactor * strengthMultiplier;
            return new SurgeVelocity(windDirX * speed, windDirZ * speed);
        }

        if (slope < -0.02) {
            double crestBoost = 0.5 + 0.5 * Math.clamp(currentElevation / 3.0, 0.0, 1.0);
            double pushFactor = Math.min(1.0, (-slope / 0.25) * sizeFactor * crestBoost);
            double speed = pushFactor * MAX_SURGE_SPEED * waveFactor * strengthMultiplier;
            return new SurgeVelocity(windDirX * speed, windDirZ * speed);
        }

        return SurgeVelocity.ZERO;
    }
}
