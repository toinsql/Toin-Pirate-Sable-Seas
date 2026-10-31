package com.toin.piratesableseas.ocean;

/** Shore foam moving towards low shores along the synchronized coastal distance field. */
public final class ShoreFoamMath {
    private static final double FOAM_SPEED = 0.045;

    private ShoreFoamMath() {}

    /** The footprint coordinate is held on the nearby shore, keeping the variation stable as foam advances. */
    public static float sample(double x, double z, double distance, double highWall, double confidence,
                               double travelX, double travelZ, double tick, double speedScale, double strength) {
        if (distance <= 0.0 || distance >= 20.0 || confidence <= 0.0 || strength <= 0.0
                || travelX * travelX + travelZ * travelZ < 1e-8) return 0.0f;
        double shoreX = x + travelX * distance;
        double shoreZ = z + travelZ * distance;
        double variation = Math.clamp(OceanNoise.noise2D(shoreX * 0.035, shoreZ * 0.035), -1.0, 1.0);
        double cutoff = Math.max(0.0, 7.0 - 16.0 * (variation + 1.0) * 0.5);
        double survival = cutoff <= 1e-6 ? 1.0
                : CoastalWaveMath.smooth(cutoff, cutoff + Math.min(2.0, cutoff * 2.0), distance);
        double edge = CoastalWaveMath.smooth(0.0, 1.0, distance);
        double birth = 1.0 - CoastalWaveMath.smooth(18.5, 20.0, distance);
        // Move foam bands shoreward through distance space, independent of wave phase/height.
        double phase = CoastalWaveMath.WAVE_NUMBER * (distance + FOAM_SPEED * Math.max(0.0, speedScale) * tick);
        // Keep a strong baseline so the moving band never flashes fully off between crests.
        double pulse = 0.8 + 0.2 * Math.cos(phase);
        double foam = pulse * birth * edge * survival * (1.0 - CoastalWaveMath.smooth(0.0, 0.5, highWall))
                * Math.sqrt(Math.clamp(confidence, 0.0, 1.0)) * Math.clamp(strength, 0.0, 1.0);
        return (float) Math.clamp(foam, 0.0, 1.0);
    }
}
