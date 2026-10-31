package com.toin.piratesableseas.ocean;

/**
 * Pure static math for coastal wave refraction: blends the open-ocean wave direction towards
 * the nearest shore as distance to land shrinks. Zero Minecraft dependencies.
 */
public final class CoastalRefractionMath {

    public record RefractedDirection(double dirX, double dirZ, double shoreWeight, double distanceToLand) {}

    private CoastalRefractionMath() {
        // Pure static utility class
    }

    public static RefractedDirection computeRefractedDirection(
            double windDirX, double windDirZ, double toLandDirX, double toLandDirZ,
            double distanceToLand, double maxRadius) {
        if (distanceToLand >= maxRadius || distanceToLand < 0.0) {
            return new RefractedDirection(windDirX, windDirZ, 0.0, distanceToLand);
        }
        double shoreWeight = smoothstep(maxRadius, 0.0, distanceToLand);
        double bx = (1.0 - shoreWeight) * windDirX + shoreWeight * toLandDirX;
        double bz = (1.0 - shoreWeight) * windDirZ + shoreWeight * toLandDirZ;
        double len = Math.hypot(bx, bz);
        if (len < 1e-6) {
            return new RefractedDirection(windDirX, windDirZ, 0.0, distanceToLand);
        }
        return new RefractedDirection(bx / len, bz / len, shoreWeight, distanceToLand);
    }

    /** Smoothstep supporting reversed edges (edge0 > edge1): 0 at edge0, 1 at edge1. */
    private static double smoothstep(double edge0, double edge1, double x) {
        double t = Math.clamp((x - edge0) / (edge1 - edge0), 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }
}
