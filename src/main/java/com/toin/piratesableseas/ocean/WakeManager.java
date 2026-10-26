package com.toin.piratesableseas.ocean;

/**
 * Registry and evaluation manager for custom mod wakes (DISABLED).
 * <p>
 * Per user request, custom Kelvin wakes, synthetic foam distortions, and velocity pushes
 * in Pirate Sable Seas have been completely removed in favor of native Wakes Reforged integration.
 * All evaluation methods return zero displacement so that natural Gerstner waves remain 100% pure.
 */
public final class WakeManager {

    private WakeManager() {}

    public static void updatePointWake(
            Object key,
            double posX, double posZ,
            double velX, double velZ,
            double scale,
            long gameTime
    ) {
        // Disabled: All wakes handled natively by Wakes Reforged
    }

    public static void updateShipWake(
            Object key,
            double comX, double comZ,
            double velX, double velZ,
            double headingX, double headingZ,
            double halfLength, double halfBeam,
            long gameTime
    ) {
        // Disabled: All wakes handled natively by Wakes Reforged
    }

    public static void removeWake(Object key) {
        // No-op
    }

    public static void clear() {
        // No-op
    }

    public static int getActiveSourceCount() {
        return 0;
    }

    public static double getWakeHeight(double x, double z, long worldTime) {
        return 0.0;
    }

    public static double getWakeFoamIntensity(double x, double z, long worldTime) {
        return 0.0;
    }

    public static WaveVec3 getWakeFlowVelocity(double x, double z, long worldTime) {
        return WaveVec3.ZERO;
    }

    public static double getWakeGradientMagnitude(double x, double z, long worldTime) {
        return 0.0;
    }
}
