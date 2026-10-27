package com.toin.piratesableseas.ocean;

/**
 * Immutable parameters and precomputed coefficients for a single Gerstner wave octave.
 * Zero external dependencies.
 */
public final class WaveOctave {

    public static final double GRAVITY = 9.81;

    public final double amplitude;      // A
    public final double wavelength;     // L
    public final double waveNumber;     // k = 2 * PI / L
    public final double frequency;      // omega = sqrt(g * k)
    public final double steepness;      // Q
    public final double dirX;           // D_x (normalized)
    public final double dirZ;           // D_z (normalized)
    public final double phaseOffset;    // phi (radians)
    public final double speed;          // c = omega / k = sqrt(g / k) (deep-water dispersion)
    public final double widthBeta;      // Asymmetric trough width shaping factor beta in [-0.35, 0.42]
    public final double sharpness;      // Crest sharpening exponent in [1.0, 3.0]

    // Precomputed optimization constants for physics and shader parity
    public final double qA;             // Q * A
    public final double kA;             // k * A
    public final double kQA;            // k * Q * A
    public final double aOmega;         // A * omega
    public final double qaOmega;        // Q * A * omega

    /**
     * Constructs a Gerstner octave with normalized direction, phase offset, widthBeta, sharpness, and precalculated terms.
     */
    public WaveOctave(double amplitude, double wavelength, double dirX, double dirZ, double steepness, double phaseOffset, double widthBeta, double sharpness) {
        this.amplitude = amplitude;
        this.wavelength = wavelength;
        this.waveNumber = (2.0 * Math.PI) / wavelength;
        this.frequency = Math.sqrt(GRAVITY * this.waveNumber);
        this.speed = Math.sqrt(GRAVITY / this.waveNumber);

        double len = Math.sqrt(dirX * dirX + dirZ * dirZ);
        if (len < 1e-7) {
            this.dirX = 1.0;
            this.dirZ = 0.0;
        } else {
            this.dirX = dirX / len;
            this.dirZ = dirZ / len;
        }

        this.steepness = steepness;
        this.phaseOffset = phaseOffset;
        this.widthBeta = widthBeta;
        this.sharpness = sharpness;
        this.qA = steepness * amplitude;
        this.kA = this.waveNumber * amplitude;
        this.kQA = this.waveNumber * this.qA;
        this.aOmega = amplitude * this.frequency;
        this.qaOmega = this.qA * this.frequency;
    }

    /**
     * Backwards-compatible constructor without sharpness (defaults to 1.0, standard crest profile).
     */
    public WaveOctave(double amplitude, double wavelength, double dirX, double dirZ, double steepness, double phaseOffset, double widthBeta) {
        this(amplitude, wavelength, dirX, dirZ, steepness, phaseOffset, widthBeta, 1.0);
    }

    /**
     * Backwards-compatible constructor without widthBeta (defaults to 0.0, standard Gerstner).
     */
    public WaveOctave(double amplitude, double wavelength, double dirX, double dirZ, double steepness, double phaseOffset) {
        this(amplitude, wavelength, dirX, dirZ, steepness, phaseOffset, 0.0);
    }

    /**
     * Backwards-compatible constructor without explicit phase offset (defaults to 0.0).
     */
    public WaveOctave(double amplitude, double wavelength, double dirX, double dirZ, double steepness) {
        this(amplitude, wavelength, dirX, dirZ, steepness, 0.0, 0.0);
    }

    /**
     * Computes the strictly monotonic asymmetric phase warping factor beta from a user widthScale in [0.5, 3.0].
     * Clamped to [-0.35, 0.42] so d(theta*)/d(theta) >= 1 - 2*(0.42) = 0.16 > 0 everywhere.
     */
    public static double calculateWidthBeta(double widthScale) {
        if (Math.abs(widthScale - 1.0) < 1e-4) return 0.0;
        return Math.min(0.42, Math.max(-0.35, 0.40 * (widthScale - 1.0) / (widthScale + 0.5)));
    }

    /**
     * Helper to construct an octave using an angle in degrees, phase offset, widthBeta, and sharpness.
     */
    public static WaveOctave fromAngle(double amplitude, double wavelength, double angleDegrees, double steepnessFactor, int totalOctaves, double phaseOffset, double widthBeta, double sharpness) {
        double rad = Math.toRadians(angleDegrees);
        double dx = Math.cos(rad);
        double dz = Math.sin(rad);
        double k = (2.0 * Math.PI) / wavelength;
        // Bound steepness to prevent self-intersection: Q <= 1 / (k * A * N)
        double qMax = 1.0 / Math.max(1e-4, k * amplitude * totalOctaves);
        double q = steepnessFactor * qMax;
        return new WaveOctave(amplitude, wavelength, dx, dz, q, phaseOffset, widthBeta, sharpness);
    }

    /**
     * Helper to construct an octave using an angle in degrees, phase offset, and widthBeta.
     */
    public static WaveOctave fromAngle(double amplitude, double wavelength, double angleDegrees, double steepnessFactor, int totalOctaves, double phaseOffset, double widthBeta) {
        return fromAngle(amplitude, wavelength, angleDegrees, steepnessFactor, totalOctaves, phaseOffset, widthBeta, 1.0);
    }

    /**
     * Helper to construct an octave using an angle in degrees and phase offset.
     */
    public static WaveOctave fromAngle(double amplitude, double wavelength, double angleDegrees, double steepnessFactor, int totalOctaves, double phaseOffset) {
        return fromAngle(amplitude, wavelength, angleDegrees, steepnessFactor, totalOctaves, phaseOffset, 0.0);
    }

    /**
     * Backwards-compatible helper without explicit phase offset.
     */
    public static WaveOctave fromAngle(double amplitude, double wavelength, double angleDegrees, double steepnessFactor, int totalOctaves) {
        return fromAngle(amplitude, wavelength, angleDegrees, steepnessFactor, totalOctaves, 0.0, 0.0);
    }
}
