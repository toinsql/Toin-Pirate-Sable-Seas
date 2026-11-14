package com.toin.piratesableseas.client;

/** Distant underwater background only; never fogs air above the mean surface. */
final class OceanDistanceFogMath {
    private OceanDistanceFogMath() {}

    static float opacity(double depth) {
        return depth <= 0 ? 0 : (float) -Math.expm1(-depth * 0.45);
    }

    static double radius(int oceanRadius, int terrainRadius) {
        return Math.max(16, Math.min(oceanRadius, terrainRadius) + 16);
    }
}
