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
            double wx = (i - 5) * 23.4;
            for (int j = 0; j < 10; j++) {
                double wz = (j - 5) * 31.7;
                for (int k = 0; k < 10; k++) {
                    count++;
                    float timeSec = k * 0.45f;
                    double windSpeed = 5.0 + k * 2.0;
                    double waveFactor = 0.2 + (i * 0.08);
                    float density = 0.5f + (j * 0.1f);
                    double relHeight = -2.0 + (k * 0.4);
                    double crestEnergy = k * 0.1;
                    double maxAmp = 2.0;
                    double sharpness = 0.4 + (i * 0.1);

                    float whitecap = OceanFoamMath.sampleAmbientWhitecap(wx, wz, timeSec, windSpeed, waveFactor, density);
                    assertFalse(Float.isNaN(whitecap), "Whitecap value cannot be NaN");
                    assertFalse(Float.isInfinite(whitecap), "Whitecap value cannot be infinite");
                    assertTrue(whitecap >= 0.0f && whitecap <= 1.0f, "Whitecap value must be in [0.0, 1.0], was: " + whitecap);

                    float caustics = OceanFoamMath.computeTrailingCausticFactor(relHeight, crestEnergy, waveFactor);
                    assertFalse(Float.isNaN(caustics), "Caustics value cannot be NaN");
                    assertFalse(Float.isInfinite(caustics), "Caustics value cannot be infinite");
                    assertTrue(caustics >= 0.0f && caustics <= 1.0f, "Caustics value must be in [0.0, 1.0], was: " + caustics);

                    float peakFoam = OceanFoamMath.computePeakFoamFactor(relHeight, maxAmp, sharpness, waveFactor);
                    assertFalse(Float.isNaN(peakFoam), "Peak foam value cannot be NaN");
                    assertFalse(Float.isInfinite(peakFoam), "Peak foam value cannot be infinite");
                    assertTrue(peakFoam >= 0.0f && peakFoam <= 1.0f, "Peak foam value must be in [0.0, 1.0], was: " + peakFoam);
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

            float c1 = OceanFoamMath.computeTrailingCausticFactor(-0.4, 0.25, waveFactor);
            float c2 = OceanFoamMath.computeTrailingCausticFactor(-0.4, 0.25, waveFactor);
            assertEquals(c1, c2, 0.0f, "computeTrailingCausticFactor must be strictly deterministic");

            float p1 = OceanFoamMath.computePeakFoamFactor(1.85, 2.0, 1.1, waveFactor);
            float p2 = OceanFoamMath.computePeakFoamFactor(1.85, 2.0, 1.1, waveFactor);
            assertEquals(p1, p2, 0.0f, "computePeakFoamFactor must be strictly deterministic");
        }
    }

    @Test
    @DisplayName("Calm water zero: verify waveFactor == 0.0 yields 0.0f for all 3 functions")
    public void testCalmWaterZero() {
        double[] coordinates = {-50.0, 0.0, 15.3, 100.0};
        double[] relativeHeights = {-2.0, -0.5, 0.0, 1.5, 3.0};

        for (double coord : coordinates) {
            float whitecap = OceanFoamMath.sampleAmbientWhitecap(coord, coord, 1.6f, 20.0, 0.0, 1.0f);
            assertEquals(0.0f, whitecap, 0.0f, "waveFactor == 0.0 must yield 0.0f whitecap");

            for (double h : relativeHeights) {
                float caustics = OceanFoamMath.computeTrailingCausticFactor(h, 0.5, 0.0);
                assertEquals(0.0f, caustics, 0.0f, "waveFactor == 0.0 must yield 0.0f caustics");

                float peakFoam = OceanFoamMath.computePeakFoamFactor(h, 2.0, 1.2, 0.0);
                assertEquals(0.0f, peakFoam, 0.0f, "waveFactor == 0.0 must yield 0.0f peak foam");
            }
        }
    }

    @Test
    @DisplayName("Peak foam only at crest: verify crest gets > 0.0f while trough gets 0.0f")
    public void testPeakFoamOnlyAtCrest() {
        double maxAmp = 2.0;
        double apexThreshold = maxAmp * 0.85; // 1.70

        // Crest above 85% apex threshold gets > 0.0f
        float crestVal = OceanFoamMath.computePeakFoamFactor(1.9, maxAmp, 0.5, 1.0);
        assertTrue(crestVal > 0.0f, "Crest apex (1.9m) must receive peak foam > 0.0f");

        // Apex at 2.0m gets high peak foam
        float apexVal = OceanFoamMath.computePeakFoamFactor(2.0, maxAmp, 0.5, 1.0);
        assertTrue(apexVal > crestVal, "True crest peak (2.0m) must be stronger than 1.9m");

        // Sharpness boost when sharpness > 0.6
        float boostedVal = OceanFoamMath.computePeakFoamFactor(1.9, maxAmp, 1.2, 1.0);
        assertTrue(boostedVal > crestVal, "Sharpness > 0.6 must boost peak foam factor");

        // Troughs and lower parts of wave get strictly 0.0f
        double[] nonCrestHeights = {-2.0, -1.0, 0.0, 1.0, 1.5, apexThreshold - 0.01, apexThreshold};
        for (double h : nonCrestHeights) {
            float val = OceanFoamMath.computePeakFoamFactor(h, maxAmp, 1.5, 1.0);
            assertEquals(0.0f, val, 0.0f, "Height " + h + " below crest threshold must yield 0.0f");
        }
    }

    @Test
    @DisplayName("Caustics in trough: verify trough with energy gets > 0.0f while crest gets 0.0f")
    public void testCausticsInTrough() {
        // Trough with crest energy receives caustics
        float troughVal = OceanFoamMath.computeTrailingCausticFactor(-0.5, 0.3, 1.0);
        assertTrue(troughVal > 0.0f, "Trough with prior crest energy must receive caustics > 0.0f");

        // Deeper trough receives stronger caustics
        float deepTroughVal = OceanFoamMath.computeTrailingCausticFactor(-0.8, 0.3, 1.0);
        assertTrue(deepTroughVal >= troughVal, "Deeper trough should receive equal or greater caustics");

        // Crest (positive elevation) gets strictly 0.0f
        double[] crestHeights = {-0.1, 0.0, 0.5, 1.5, 3.0};
        for (double h : crestHeights) {
            float val = OceanFoamMath.computeTrailingCausticFactor(h, 0.3, 1.0);
            assertEquals(0.0f, val, 0.0f, "Elevation " + h + " >= -0.1 must yield 0.0f caustics");
        }

        // Trough without crest energy (<= 0.05) gets strictly 0.0f
        double[] lowEnergies = {0.0, 0.01, 0.04, 0.05};
        for (double energy : lowEnergies) {
            float val = OceanFoamMath.computeTrailingCausticFactor(-0.5, energy, 1.0);
            assertEquals(0.0f, val, 0.0f, "Trough with low energy " + energy + " must yield 0.0f caustics");
        }
    }

    @Test
    @DisplayName("Whitecap temporal lifecycle: verify whitecap intensity rises smoothly and fades away over 4 seconds")
    public void testWhitecapTemporalLifecycle() {
        double wx = 0.0;
        double wz = 0.0;
        double windSpeed = 15.0;
        double waveFactor = 1.0;
        float densityMultiplier = 1.0f;

        float val0 = OceanFoamMath.sampleAmbientWhitecap(wx, wz, 0.0f, windSpeed, waveFactor, densityMultiplier);
        float val1 = OceanFoamMath.sampleAmbientWhitecap(wx, wz, 0.8f, windSpeed, waveFactor, densityMultiplier);
        float val2 = OceanFoamMath.sampleAmbientWhitecap(wx, wz, 1.6f, windSpeed, waveFactor, densityMultiplier);
        float val3 = OceanFoamMath.sampleAmbientWhitecap(wx, wz, 2.4f, windSpeed, waveFactor, densityMultiplier);
        float val4 = OceanFoamMath.sampleAmbientWhitecap(wx, wz, 3.2f, windSpeed, waveFactor, densityMultiplier);
        float valEnd = OceanFoamMath.sampleAmbientWhitecap(wx, wz, 4.0f, windSpeed, waveFactor, densityMultiplier);

        assertEquals(0.0f, val0, 1e-4f, "At t=0s, whitecap should start at 0");
        assertTrue(val1 > val0, "Whitecap should rise smoothly (t=0.8s > t=0s, was: " + val1 + " vs " + val0 + ")");
        assertTrue(val2 > val1, "Whitecap should reach peak (t=1.6s > t=0.8s, was: " + val2 + " vs " + val1 + ")");
        assertTrue(val2 > val3, "Whitecap should decay (t=1.6s > t=2.4s, was: " + val2 + " vs " + val3 + ")");
        assertTrue(val3 > val4, "Whitecap should fade towards zero (t=2.4s > t=3.2s, was: " + val3 + " vs " + val4 + ")");
        assertEquals(0.0f, val4, 1e-4f, "At t=3.2s, pulse lifecycle finishes");
        assertEquals(0.0f, valEnd, 1e-4f, "At t=4.0s, whitecap is dormant before next pulse");
    }
}
