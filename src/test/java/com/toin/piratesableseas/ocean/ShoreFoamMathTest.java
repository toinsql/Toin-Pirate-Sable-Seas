package com.toin.piratesableseas.ocean;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShoreFoamMathTest {
    private float foam(double distance, double tick, double high, double confidence) {
        return ShoreFoamMath.sample(distance, 0.0, distance, high, confidence, -1.0, 0.0, tick, 1.0, 1.0);
    }

    @Test
    void startsAndStopsSmoothlyWithinTheLowShoreZone() {
        assertEquals(0.0f, foam(20.0, 0, 0, 1));
        assertEquals(0.0f, foam(20.1, 0, 0, 1));
        assertEquals(0.0f, foam(0.0, 0, 0, 1));
        assertTrue(foam(19.999, 0, 0, 1) < 1e-4);
        assertEquals(0.0f, foam(10, 0, 1, 1));
        assertEquals(0.0f, foam(10, 0, 0.5, 1));
        assertTrue(foam(10, 0, 0.499, 1) < 1e-4);
        assertEquals(0.0f, foam(10, 0, 0, 0));
    }

    @Test
    void foamIsSparseAndChangesSmoothlyOverTime() {
        int empty = 0, visible = 0;
        for (int z = -100; z <= 100; z++) {
            float a = ShoreFoamMath.sample(12, z, 12, 0, 1, -1, 0, 120, 1, 1);
            float b = ShoreFoamMath.sample(12, z, 12, 0, 1, -1, 0, 121, 1, 1);
            assertTrue(Math.abs(a - b) < 0.1f);
            if (a < 0.001f) empty++; else visible++;
        }
        assertTrue(empty > visible);
        assertTrue(visible > 0);
    }

    @Test
    void stableSpatialVariationProducesEarlyAndLongLivedFoam() {
        float min = 1.0f;
        float max = 0.0f;
        for (int z = -500; z <= 500; z += 3) {
            float value = ShoreFoamMath.sample(3.0, z, 3.0, 0, 1, -1, 0, 0, 1, 1);
            assertTrue(value >= 0 && value <= 1);
            assertEquals(value, ShoreFoamMath.sample(3.0, z, 3.0, 0, 1, -1, 0, 0, 1, 1));
            min = Math.min(min, value);
            max = Math.max(max, value);
        }
        assertEquals(0.0f, min);
        assertTrue(max > 0.1f);
    }

    @Test
    void undefinedDirectionAndZeroWaveStrengthAreNeutral() {
        assertEquals(0, ShoreFoamMath.sample(10, 0, 10, 0, 1, 0, 0, 0, 1, 1));
        assertEquals(0, ShoreFoamMath.sample(10, 0, 10, 0, 1, -1, 0, 0, 1, 0));
    }

    @Test
    void curvedShoreUsesTheLocalDistanceGradient() {
        CoastalWaveMath.GridQuery island = (x, z, tick) -> CoastalWaveMath.readyNode(
                CoastalWaveMath.pack(Math.hypot(x + 0.5, z + 0.5), CoastalWaveMath.LOW_SHORE, 1.0), 1.0f);
        double[] a = new double[CoastalWaveMath.SAMPLE_SIZE];
        double[] b = new double[CoastalWaveMath.SAMPLE_SIZE];
        CoastalWaveMath.sample(island, 12.0, 8.0, 12.0, 1.0, 1.0, a);
        CoastalWaveMath.sample(island, 8.0, 12.0, 12.0, 1.0, 1.0, b);
        assertTrue(a[5] < 0.0 && a[6] < 0.0);
        assertTrue(b[5] < 0.0 && b[6] < 0.0);
        assertTrue(a[5] < b[5]);
        assertTrue(b[6] < a[6]);
        assertEquals(a[10], b[10], 1e-12);
        assertEquals(ShoreFoamMath.sample(12, 8, a[10], a[11], a[12], a[5], a[6], 12, 1, 1),
                ShoreFoamMath.sample(12, 8, a[10], a[11], a[12], a[5], a[6], 12, 1, 1));
        double nx = 12.0 + a[5] * 4.0;
        double nz = 8.0 + a[6] * 4.0;
        double laterTick = 12.0 + 4.0 / 0.045;
        CoastalWaveMath.sample(island, nx, nz, laterTick, 1.0, 1.0, b);
        assertEquals(a[10] - 4.0, b[10], 0.03);
        assertEquals(ShoreFoamMath.sample(12, 8, a[10], a[11], a[12], a[5], a[6], 12, 1, 1),
                ShoreFoamMath.sample(nx, nz, b[10], b[11], b[12], b[5], b[6], laterTick, 1, 1), 0.03);
    }

    @Test
    void highWallTransitionAndUnknownDataCannotCreateFoam() {
        for (double high = 0.5; high <= 1.0; high += 0.1) {
            assertEquals(0.0f, foam(15, 0, high, 1));
        }
        assertEquals(0.0f, foam(15, 0, 0, 0));
        assertTrue(foam(15, 0, 0, 1) >= 0.0f);
    }

    @Test
    void longLivedFoamRemainsDrawableNearShoreWithShallowWaterDamping() {
        double distance = 0.25;
        float max = 0.0f;
        for (int z = -500; z <= 500; z++) {
            max = Math.max(max, ShoreFoamMath.sample(distance, z, distance, 0, 0.05, -1, 0, 120, 1, 1));
        }
        assertTrue(max > 0.01f);
        assertEquals(0.0f, ShoreFoamMath.sample(distance, 0, distance, 0, 0, -1, 0, 120, 1, 1));
    }
}
