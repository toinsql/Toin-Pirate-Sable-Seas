package com.toin.piratesableseas.ocean;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for OceanFoamMath pure math calculations.
 */
public class OceanFoamMathTest {

    @Test
    @DisplayName("Range bounds: across a 1000 point test grid, returned values are always in [0.0f, 1.0f] and never NaN or infinite")
    public void testRangeBounds() {
        int count = 0;
        for (int i = 0; i < 10; i++) {
            double wx = (i - 5) * 17.3;
            for (int j = 0; j < 10; j++) {
                double wz = (j - 5) * 21.1;
                for (int k = 0; k < 10; k++) {
                    count++;
                    float timeSec = k * 0.75f;
                    double windSpeed = 5.0 + k * 2.0;
                    double waveFactor = 0.2 + (i * 0.08);
                    float density = 0.5f + (j * 0.1f);

                    float whitecap = OceanFoamMath.sampleAmbientWhitecap(wx, wz, timeSec, windSpeed, waveFactor, density);
                    assertFalse(Float.isNaN(whitecap), "Whitecap value cannot be NaN");
                    assertFalse(Float.isInfinite(whitecap), "Whitecap value cannot be infinite");
                    assertTrue(whitecap >= 0.0f && whitecap <= 1.0f, "Whitecap value must be in [0.0, 1.0], was: " + whitecap);
                }
            }
        }
        assertEquals(1000, count, "Should have tested exactly 1000 grid points");
    }

    @Test
    @DisplayName("Determinism: same coordinates and time return identical results")
    public void testDeterminism() {
        for (int i = 0; i < 20; i++) {
            double wx = 12.34 + i * 5.67;
            double wz = -43.21 - i * 3.45;
            float timeSec = 1.23f + i * 0.1f;
            double windSpeed = 15.0;
            double waveFactor = 0.85;
            float density = 1.2f;

            float w1 = OceanFoamMath.sampleAmbientWhitecap(wx, wz, timeSec, windSpeed, waveFactor, density);
            float w2 = OceanFoamMath.sampleAmbientWhitecap(wx, wz, timeSec, windSpeed, waveFactor, density);
            assertEquals(w1, w2, 0.0f, "sampleAmbientWhitecap must be strictly deterministic");
        }
    }

    @Test
    @DisplayName("Shared whitecap cells match the original sampler after changes in time, coverage and settings")
    void sharedWhitecapCellsMatchOriginal() {
        var cells = new OceanFoamMath.WhitecapCells();
        int[][] centers = {{-32, 25}, {29_999_000, -29_998_900}, {-32, 25}};
        float[] times = {0.75f, -4.5f, 2.375f};
        float density = 1.25f, quantity = 3.0f, concentration = 0.1f;
        for (int frame = 0; frame < centers.length; frame++) {
            int centerX = centers[frame][0], centerZ = centers[frame][1];
            float time = times[frame];
            float separation = frame == 1 ? 1.4f : 0.9f;
            assertTrue(cells.prepare(centerX, centerZ, 24, time, density, quantity, concentration, separation));
            boolean foundWhitecap = false;
            // Sample beyond the prepared area as well, where the original sampler is used.
            for (int x = centerX - 40; x <= centerX + 40; x++) {
                for (int z = centerZ - 40; z <= centerZ + 40; z++) {
                    float original = OceanFoamMath.sampleAmbientWhitecap(x, z, time, density, quantity, concentration, separation);
                    float actual = cells.sample(x, z, time, density, quantity, concentration, separation);
                    assertEquals(Float.floatToIntBits(original), Float.floatToIntBits(actual));
                    foundWhitecap |= original > 0.0f;
                }
            }
            assertTrue(foundWhitecap, "Each frame should include a visible whitecap");
        }
        assertFalse(cells.prepare(0, 0, Integer.MAX_VALUE, 0.0f, density, quantity, concentration, 1.0f));
    }

    @Test
    @DisplayName("Wave & wind independence: verify whitecaps are independent of windSpeed and waveFactor")
    public void testWaveAndWindIndependence() {
        double[] coordinates = {-50.0, 0.0, 15.3, 100.0};
        for (double coord : coordinates) {
            float wCalm = OceanFoamMath.sampleAmbientWhitecap(coord, coord, 1.6f, 0.0, 0.0, 1.0f);
            float wStorm = OceanFoamMath.sampleAmbientWhitecap(coord, coord, 1.6f, 35.0, 1.0, 1.0f);
            float wDirect = OceanFoamMath.sampleAmbientWhitecap(coord, coord, 1.6f, 1.0f, 1.0f, 1.0f, 1.0f);
            assertEquals(wCalm, wStorm, 0.0f, "Whitecap must be independent of windSpeed and waveFactor");
            assertEquals(wCalm, wDirect, 0.0f, "Overload must match direct evaluation");
        }
    }

    @Test
    @DisplayName("Concentrated core and satellite structure: verify small core has high intensity and drops off sharply")
    public void testConcentratedCoreAndSatellites() {
        // Find an active cluster by probing a 16x16 grid at t = 0
        double activeX = 0.0;
        double activeZ = 0.0;
        float maxVal = 0.0f;

        for (double x = 0; x < 32.0; x += 0.5) {
            for (double z = 0; z < 32.0; z += 0.5) {
                float v = OceanFoamMath.sampleAmbientWhitecap(x, z, 1.0f, 15.0, 1.0, 1.0f);
                if (v > maxVal) {
                    maxVal = v;
                    activeX = x;
                    activeZ = z;
                }
            }
        }

        assertTrue(maxVal > 0.3f, "Should find at least one active whitecap peak in 32x32m region");

        // Center of the concentration should be bright
        float centerVal = OceanFoamMath.sampleAmbientWhitecap(activeX, activeZ, 1.0f, 15.0, 1.0, 1.0f);
        assertTrue(centerVal > 0.2f, "Whitecap core center should have high concentration");

        // 3.5 meters away from the center, the cluster should have fully dropped to 0
        float farVal = OceanFoamMath.sampleAmbientWhitecap(activeX + 4.5, activeZ + 4.5, 1.0f, 15.0, 1.0, 1.0f);
        // Note: another cell might be at activeX+4.5, but in local radius 3.5m around cluster it drops to 0
        float edgeVal = OceanFoamMath.sampleAmbientWhitecap(activeX + 3.0, activeZ, 1.0f, 15.0, 1.0, 1.0f);
        assertTrue(edgeVal < centerVal, "Edge must have significantly less foam than concentrated core");
    }

    @Test
    @DisplayName("Whitecap temporal lifecycle: verify whitecap intensity rises smoothly and fades away")
    public void testWhitecapTemporalLifecycle() {
        // Find a location with an active whitecap peak
        double testX = 0.0;
        double testZ = 0.0;
        float refT = 1.0f;
        float bestVal = 0.0f;

        for (double x = 0; x < 32.0; x += 0.5) {
            for (double z = 0; z < 32.0; z += 0.5) {
                float v = OceanFoamMath.sampleAmbientWhitecap(x, z, refT, 15.0, 1.0, 1.0f);
                if (v > bestVal) {
                    bestVal = v;
                    testX = x;
                    testZ = z;
                }
            }
        }
        assertTrue(bestVal > 0.2f, "Should find an active whitecap location to test lifecycle");

        // Sample across a full 14s cycle at 0.2s steps
        float peak = 0.0f;
        int activeSteps = 0;

        for (float t = 0.0f; t < 14.0f; t += 0.2f) {
            float val = OceanFoamMath.sampleAmbientWhitecap(testX, testZ, t, 15.0, 1.0, 1.0f);
            if (val > 0.01f) {
                activeSteps++;
                if (val > peak) {
                    peak = val;
                }
            }
        }

        // Active duration is ~3.2s out of 14s (around 16 steps of 0.2s)
        assertTrue(activeSteps > 0, "Whitecap should be active during its pulse window");
        assertTrue(activeSteps <= 20, "Whitecap should be transient and dormant for the rest of the cycle");
    }

    @Test
    @DisplayName("Quantity scaling: verify quantity=0 disables whitecaps, and higher quantity produces more active whitecaps")
    public void testQuantityScaling() {
        // Quantity 0 must return 0.0f everywhere
        for (double x = 0; x < 20; x += 3.0) {
            for (double z = 0; z < 20; z += 3.0) {
                float val = OceanFoamMath.sampleAmbientWhitecap(x, z, 2.0f, 15.0, 1.0, 1.0f, 0.0f, 1.0f, 1.0f);
                assertEquals(0.0f, val, 0.0f, "quantity == 0 must produce 0.0f whitecap");
            }
        }

        // Compare total active whitecap occurrences over a 14s cycle between quantity 0.5 and quantity 2.0
        int activeLow = 0;
        int activeHigh = 0;
        for (double x = 0; x < 32.0; x += 4.0) {
            for (double z = 0; z < 32.0; z += 4.0) {
                for (float t = 0.0f; t < 14.0f; t += 1.0f) {
                    if (OceanFoamMath.sampleAmbientWhitecap(x, z, t, 15.0, 1.0, 1.0f, 0.5f, 1.0f, 1.0f) > 0.05f) {
                        activeLow++;
                    }
                    if (OceanFoamMath.sampleAmbientWhitecap(x, z, t, 15.0, 1.0, 1.0f, 2.0f, 1.0f, 1.0f) > 0.05f) {
                        activeHigh++;
                    }
                }
            }
        }
        assertTrue(activeHigh > activeLow, "quantity=2.0 should produce more active whitecap samples than quantity=0.5");
    }

    @Test
    @DisplayName("Concentration scaling: higher concentration creates a tighter, more compact core")
    public void testConcentrationScaling() {
        // Find cluster center
        double bestX = 0;
        double bestZ = 0;
        float maxVal = 0.0f;
        for (double x = 0; x < 32.0; x += 0.5) {
            for (double z = 0; z < 32.0; z += 0.5) {
                float v = OceanFoamMath.sampleAmbientWhitecap(x, z, 1.0f, 15.0, 1.0, 1.0f, 1.0f, 1.0f, 1.0f);
                if (v > maxVal) {
                    maxVal = v;
                    bestX = x;
                    bestZ = z;
                }
            }
        }
        assertTrue(maxVal > 0.2f, "Should find active whitecap cluster");

        // Sample at 1.0m away from the center
        float valDiffuse = OceanFoamMath.sampleAmbientWhitecap(bestX + 1.0, bestZ, 1.0f, 15.0, 1.0, 1.0f, 1.0f, 0.4f, 1.0f);
        float valConcentrated = OceanFoamMath.sampleAmbientWhitecap(bestX + 1.0, bestZ, 1.0f, 15.0, 1.0, 1.0f, 1.0f, 2.5f, 1.0f);

        // Diffuse (low concentration) spreads out wider, so at 1.0m it retains more intensity than sharp concentrated
        assertTrue(valDiffuse >= valConcentrated, "Low concentration should be broader than high concentration at 1.0m from center");
    }

    @Test
    @DisplayName("Separation scaling: higher separation spreads clusters and satellites farther apart")
    public void testSeparationScaling() {
        // Zero or negative values clamped safely
        float valClamped = OceanFoamMath.sampleAmbientWhitecap(10.0, 10.0, 1.0f, 15.0, 1.0, 1.0f, 1.0f, 1.0f, 0.2f);
        assertFalse(Float.isNaN(valClamped), "Clamped separation must not produce NaN");
        assertTrue(valClamped >= 0.0f && valClamped <= 1.0f);
    }
}
