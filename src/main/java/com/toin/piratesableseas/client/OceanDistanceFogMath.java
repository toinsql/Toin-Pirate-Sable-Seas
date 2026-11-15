package com.toin.piratesableseas.client;

/** Shared horizontal bounds for ocean material, background and coastal terrain haze. */
final class OceanDistanceFogMath {
    private OceanDistanceFogMath() {}

    static float fogStart(double radius) {
        return (float) (radius * 0.4);
    }

    static float fogEnd(double radius) {
        return (float) (radius * 0.75);
    }

    static double radius(int oceanRadius, int terrainRadius) {
        return Math.max(16, Math.min(oceanRadius, terrainRadius));
    }

    static int horizonRadius(int waveRadius, int terrainRadius, boolean ocean) {
        return ocean ? Math.min(512, Math.max(waveRadius, terrainRadius + 16)) : waveRadius;
    }

    static float aerialDistance(float horizontal, double height) {
        return (float) Math.hypot(horizontal, Math.max(0, height));
    }
}
