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
    void crestMovesTowardsLandAtTheCoastalWaveSpeed() {
        // The same phase moves four blocks shoreward in 30 ticks; the source footprint stays fixed.
        float start = foam(16.0, 0.0, 0, 1);
        float moved = foam(12.0, 30.0, 0, 1);
        assertTrue(start > 0.9f);
        assertEquals(start, moved, 1e-5);
        assertTrue(foam(16.0, 30.0, 0, 1) < 0.3f);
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
}
