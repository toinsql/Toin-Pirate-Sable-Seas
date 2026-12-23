package com.toin.piratesableseas.ocean;

/**
 * Deterministic ocean current vector field simulation.
 * <p>
 * Evaluates low-frequency continuous macroscopic water currents across the ocean world
 * without requiring tick-by-tick network packet synchronization.
 * <p>
 * Characteristics:
 * <ul>
 *   <li>Pure Java 21 mathematical implementation with zero Minecraft/NeoForge dependencies.</li>
 *   <li>Continuous in space (x, z) and time (slow drift).</li>
 *   <li>Decorrelated direction and magnitude sampled from low-frequency Simplex noise.</li>
 *   <li>Dampened to zero near coastlines and landmasses via smoothstep waveFactor modulation.</li>
 * </ul>
 */
public final class OceanCurrents {

    /**
     * 2D horizontal current velocity vector in blocks per tick.
     *
     * @param vx velocity component along the X axis (East/West)
     * @param vz velocity component along the Z axis (North/South)
     */
    public record Current(double vx, double vz) {
        public static final Current ZERO = new Current(0.0, 0.0);

        /**
         * Calculates the scalar speed (velocity magnitude) in blocks per tick.
         *
         * @return current speed in blocks/tick
         */
        public double speed() {
            return Math.hypot(vx, vz);
        }
    }

    // Default configuration values
    public static final boolean DEFAULT_ENABLED = true;
    public static final double DEFAULT_STRENGTH = 0.06; // blocks/tick at full strength (~1.2 m/s or 2.3 knots)
    public static final double DEFAULT_SCALE = 600.0;   // metres per noise feature
    public static final double DEFAULT_TIME_SCALE = 1.0 / 6000.0; // slow drift (1 feature per 6000 ticks / 5 min)

    // Clamping boundaries
    public static final double MIN_STRENGTH = 0.0;
    public static final double MAX_STRENGTH = 0.3;
    public static final double MIN_SCALE = 100.0;
    public static final double MAX_SCALE = 4000.0;
    public static final double MIN_TIME_SCALE = 0.0;
    public static final double MAX_TIME_SCALE = 1.0 / 600.0;

    // Configurable state
    private static volatile boolean enabled = DEFAULT_ENABLED;
    private static volatile double strength = DEFAULT_STRENGTH;
    private static volatile double scale = DEFAULT_SCALE;
    private static volatile double timeScale = DEFAULT_TIME_SCALE;

    private OceanCurrents() {
        // Pure static utility class
    }

    /* =========================================================================
     * Configuration Getters & Setters
     * ========================================================================= */

    public static boolean isEnabled() {
        return enabled;
    }

    public static void setEnabled(boolean value) {
        enabled = value;
    }

    public static double getStrength() {
        return strength;
    }

    public static void setStrength(double value) {
        strength = Math.clamp(value, MIN_STRENGTH, MAX_STRENGTH);
    }

    public static double getScale() {
        return scale;
    }

    public static void setScale(double value) {
        scale = Math.clamp(value, MIN_SCALE, MAX_SCALE);
    }

    public static double getTimeScale() {
        return timeScale;
    }

    public static void setTimeScale(double value) {
        timeScale = Math.clamp(value, MIN_TIME_SCALE, MAX_TIME_SCALE);
    }

    /**
     * Resets all parameters to their default values.
     */
    public static void resetToDefaults() {
        enabled = DEFAULT_ENABLED;
        strength = DEFAULT_STRENGTH;
        scale = DEFAULT_SCALE;
        timeScale = DEFAULT_TIME_SCALE;
    }

    /* =========================================================================
     * Field Sampling API
     * ========================================================================= */

    /**
     * Samples the unattenuated ocean current vector at given world coordinates and game time.
     * Aligns with the dominant ocean wave propagation direction.
     *
     * @param seed      world ocean seed
     * @param x         world coordinate X
     * @param z         world coordinate Z
     * @param timeTicks world elapsed time in ticks
     * @return current velocity vector in blocks/tick, or (0,0) if disabled
     */
    public static Current sample(long seed, double x, double z, double timeTicks) {
        // Waves propagate opposite to the wave vector (+omega*t moves toward -k), so heading is windAngle + PI
        double waveAngle = Math.toRadians(com.toin.piratesableseas.ocean.RegionalSea.config(x,z).windAngle()) + Math.PI;
        return sample(seed, x, z, timeTicks, waveAngle);
    }

    /**
     * Samples the unattenuated ocean current vector aligned to a specified base wave heading angle.
     *
     * @param seed      world ocean seed
     * @param x         world coordinate X
     * @param z         world coordinate Z
     * @param timeTicks world elapsed time in ticks
     * @param waveAngle base wave propagation heading angle in radians
     * @return current velocity vector in blocks/tick, or (0,0) if disabled
     */
    public static Current sample(long seed, double x, double z, double timeTicks, double waveAngle) {
        if (!enabled) {
            return Current.ZERO;
        }

        double curStrength = strength;
        if (curStrength <= 0.0) {
            return Current.ZERO;
        }

        double curScale = scale;
        double curTimeScale = timeScale;
        double invScale = 1.0 / curScale;

        double offsetA_X = seedOffset(seed, 0x9E3779B97F4A7C15L);
        double offsetA_Z = seedOffset(seed, 0xD1B54A32D192ED03L);
        double offsetB_X = seedOffset(seed, 0x8CB92BA72F3D8DD7L) + 2500.0;
        double offsetB_Z = seedOffset(seed, 0x4B9E230B8F9A5D11L) + 2500.0;

        double t = timeTicks * curTimeScale;
        double uA = (x + offsetA_X) * invScale + t * 0.7;
        double vA = (z + offsetA_Z) * invScale + t * 0.3;
        double uB = (x + offsetB_X) * invScale - t * 0.4;
        double vB = (z + offsetB_Z) * invScale + t * 0.6;

        double noiseA = OceanNoise.noise2D(uA, vA);
        double noiseB = OceanNoise.noise2D(uB, vB);

        // Align current to wave propagation direction with subtle natural meander (+/- 36 degrees)
        double angle = waveAngle + noiseA * (Math.PI * 0.20);
        double magnitude = 0.35 + 0.65 * Math.clamp(Math.abs(noiseB), 0.0, 1.0);

        double effectiveSpeed = magnitude * curStrength;
        double vx = Math.cos(angle) * effectiveSpeed;
        double vz = Math.sin(angle) * effectiveSpeed;

        return new Current(vx, vz);
    }

    /**
     * Samples the ocean current modulated by proximity to shorelines.
     * Uses smoothstep(0, 0.5, waveFactor) so the current dies next to land.
     *
     * @param seed       world ocean seed
     * @param x          world coordinate X
     * @param z          world coordinate Z
     * @param timeTicks  world elapsed time in ticks
     * @param waveFactor ocean wave factor (0.0 at shore / land / river, 1.0 in deep open ocean)
     * @return shore-attenuated current velocity vector in blocks/tick
     */
    public static Current sampleWithShore(long seed, double x, double z, double timeTicks, float waveFactor) {
        // Waves propagate opposite to the wave vector (+omega*t moves toward -k), so heading is windAngle + PI
        double waveAngle = Math.toRadians(com.toin.piratesableseas.ocean.RegionalSea.config(x,z).windAngle()) + Math.PI;
        return sampleWithShore(seed, x, z, timeTicks, waveFactor, waveAngle);
    }

    /**
     * Samples the ocean current modulated by proximity to shorelines and aligned to a wave heading angle.
     *
     * @param seed       world ocean seed
     * @param x          world coordinate X
     * @param z          world coordinate Z
     * @param timeTicks  world elapsed time in ticks
     * @param waveFactor ocean wave factor (0.0 at shore / land / river, 1.0 in deep open ocean)
     * @param waveAngle  base wave propagation heading angle in radians
     * @return shore-attenuated current velocity vector in blocks/tick
     */
    public static Current sampleWithShore(long seed, double x, double z, double timeTicks, float waveFactor, double waveAngle) {
        if (Float.isNaN(waveFactor) || waveFactor <= 0.0f) {
            return Current.ZERO;
        }

        Current base = sample(seed, x, z, timeTicks, waveAngle);
        if (base.vx() == 0.0 && base.vz() == 0.0) {
            return Current.ZERO;
        }

        double shoreFactor = smoothstep(0.0, 0.5, waveFactor);
        if (shoreFactor <= 0.0) {
            return Current.ZERO;
        }

        return new Current(base.vx() * shoreFactor, base.vz() * shoreFactor);
    }

    /* =========================================================================
     * Internal Mathematical Helpers
     * ========================================================================= */

    private static double smoothstep(double edge0, double edge1, double x) {
        if (x <= edge0) return 0.0;
        if (x >= edge1) return 1.0;
        double t = (x - edge0) / (edge1 - edge0);
        return t * t * (3.0 - 2.0 * t);
    }

    private static double seedOffset(long seed, long salt) {
        long h = seed ^ salt;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        h ^= (h >>> 31);
        return ((h & 0xFFFFFL) - 0x7FFFFL) * 0.01;
    }
}
