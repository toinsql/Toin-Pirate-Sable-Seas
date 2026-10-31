package com.toin.piratesableseas.ocean;

/** Conservative distance test for absent chunks in a partially loaded shoreline search. */
final class CoastalCoverageMath {
    private CoastalCoverageMath() {}

    static boolean missingCouldBeCloser(double x, double z, double best, int[] missingX, int[] missingZ, int count) {
        double threshold = best + 1.0;
        double thresholdSq = threshold * threshold;
        for (int i = 0; i < count; i++) {
            double minX = missingX[i] * 16.0;
            double minZ = missingZ[i] * 16.0;
            double dx = Math.max(0.0, Math.max(minX - x, x - (minX + 16.0)));
            double dz = Math.max(0.0, Math.max(minZ - z, z - (minZ + 16.0)));
            if (dx * dx + dz * dz <= thresholdSq) return true;
        }
        return false;
    }
}
