package com.toin.piratesableseas.ocean;

/**
 * Procedural hydrodynamic Kelvin wake generator (DISABLED).
 * <p>
 * Per user request, custom Kelvin wakes, bow ramp waves, and synthetic foam in Pirate Sable Seas
 * have been completely removed in favor of native Wakes Reforged integration.
 */
public final class WakeGenerator {

    public static final double KELVIN_ANGLE = Math.asin(1.0 / 3.0);
    public static final double TAN_KELVIN = Math.tan(KELVIN_ANGLE);

    private WakeGenerator() {}

    public static double getPointWakeHeight(
            double originX, double originZ,
            double velX, double velZ,
            double x, double z,
            double timeSec,
            double weightDiv, double weightTrans,
            double scale
    ) {
        return 0.0;
    }

    public static double getShipWakeHeight(
            double comX, double comZ,
            double velX, double velZ,
            double headingX, double headingZ,
            double halfLength, double halfBeam,
            double x, double z,
            double timeSec
    ) {
        return 0.0;
    }

    public static double getBowRampWaveHeight(
            double speed,
            boolean isBowRegion,
            double alongNorm,
            double lateralDist,
            double halfBeam
    ) {
        return 0.0;
    }

    public static double getShipBowRampWaveHeight(
            double comX, double comZ,
            double velX, double velZ,
            double headingX, double headingZ,
            double halfLength, double halfBeam,
            double x, double z,
            boolean isBowRegion
    ) {
        return 0.0;
    }

    public static double getShipWakeFoam(
            double comX, double comZ,
            double velX, double velZ,
            double headingX, double headingZ,
            double halfLength, double halfBeam,
            double x, double z
    ) {
        return 0.0;
    }

    public static double getPointWakeFoam(
            double posX, double posZ,
            double velX, double velZ,
            double scale,
            double x, double z
    ) {
        return 0.0;
    }

    public static WaveVec3 getShipWakeVelocity(
            double comX, double comZ,
            double velX, double velZ,
            double headingX, double headingZ,
            double halfLength, double halfBeam,
            double x, double z
    ) {
        return WaveVec3.ZERO;
    }
}
