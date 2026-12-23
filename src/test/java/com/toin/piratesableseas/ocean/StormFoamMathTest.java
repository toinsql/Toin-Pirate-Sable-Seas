package com.toin.piratesableseas.ocean;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for StormFoamMath high-energy storm whitecap calculation.
 */
public class StormFoamMathTest {
    // Historical threshold tests explicitly exercise the old, configurable gate.
    @org.junit.jupiter.api.BeforeEach void referenceThreshold() { StormFoamMath.setTriggerThreshold(2.5); }
    @org.junit.jupiter.api.AfterEach void defaults() { StormFoamMath.resetTriggerThreshold(); }
    @Test void sailingThreshold() {
        StormFoamMath.resetTriggerThreshold();
        assertFalse(StormFoamMath.isStormActive(.49));
        assertTrue(StormFoamMath.isStormActive(.5));
    }

    @Test
    @DisplayName("Threshold gate: with heightMultiplier = 1.0 or 2.0 (below 2.5), returns strictly 0.0f for any crest elevation")
    public void testThresholdGate() {
        assertFalse(StormFoamMath.isStormActive(1.0));
        assertFalse(StormFoamMath.isStormActive(2.0));
        assertFalse(StormFoamMath.isStormActive(2.49));
        assertTrue(StormFoamMath.isStormActive(2.5));
        assertTrue(StormFoamMath.isStormActive(3.0));

        double[] elevations = {-2.0, 0.0, 1.0, 3.5, 8.0, 20.0};
        double[] subThresholdHeights = {0.35, 1.0, 1.5, 2.0, 2.45};

        for (double h : subThresholdHeights) {
            for (double elev : elevations) {
                float intensity = StormFoamMath.computeStormFoamIntensity(elev, h, 1.8, 20.0, 1.5, 10.0, 20.0);
                assertEquals(0.0f, intensity, 0.0f,
                        "Sub-threshold height " + h + " with elevation " + elev + " must return 0.0f");
            }
        }
    }

    @Test
    @DisplayName("Rounded swell gate: with heightMultiplier = 3.0 and high elevation, but waveSharpness <= 1.05 (smooth swell), returns strictly 0.0f")
    public void testRoundedSwellGate() {
        double[] smoothSharpnesses = {0.5, 0.8, 1.0, 1.05};
        double[] highElevations = {2.5, 3.5, 5.0, 10.0};

        for (double s : smoothSharpnesses) {
            for (double elev : highElevations) {
                float intensity = StormFoamMath.computeStormFoamIntensity(elev, 3.0, s, 24.0, 2.0, 15.0, 30.0);
                assertEquals(0.0f, intensity, 0.0f,
                        "Smooth swell with sharpness " + s + " must return strictly 0.0f even in storms");
            }
        }
    }

    @Test
    @DisplayName("Sharp peaked crest trigger: with heightMultiplier = 3.0, high elevation (3.5m), and waveSharpness = 1.8, returns values > 0.70f at crest peaks")
    public void testSharpPeakedCrestTrigger() {
        float maxVal = 0.0f;
        int countAbove70 = 0;

        // Sample across a local wave patch to observe peak whitecaps
        for (double x = 0.0; x < 20.0; x += 0.5) {
            for (double z = 0.0; z < 20.0; z += 0.5) {
                float val = StormFoamMath.computeStormFoamIntensity(3.5, 3.0, 1.8, 25.0, 1.0, x, z);
                if (val > maxVal) {
                    maxVal = val;
                }
                if (val > 0.70f) {
                    countAbove70++;
                }
            }
        }

        assertTrue(maxVal > 0.70f,
                "Storm whitecaps on sharp peaked crests must exceed 0.70f at crest peaks, max was: " + maxVal);
        assertTrue(countAbove70 > 0,
                "Expected at least one peak sample to exceed 0.70f, found: " + countAbove70);
    }

    @Test
    @DisplayName("Trough gate: with heightMultiplier = 3.0 and waveSharpness = 1.8, but negative or near-zero crest elevation (troughs), returns strictly 0.0f")
    public void testTroughGate() {
        double[] troughElevations = {-5.0, -2.5, -1.0, -0.1, 0.0, 0.5, 1.0, 1.5, 1.75};

        for (double elev : troughElevations) {
            for (double x = 0.0; x <= 10.0; x += 2.0) {
                float intensity = StormFoamMath.computeStormFoamIntensity(elev, 3.0, 1.8, 20.0, 0.5, x, x * 2.0);
                assertEquals(0.0f, intensity, 0.0f,
                        "Trough or low elevation (" + elev + "m) must produce strictly 0.0f storm foam");
            }
        }
    }

    @Test
    @DisplayName("High opacity ceiling: returned values never exceed 0.95f")
    public void testHighOpacityCeiling() {
        // Test extreme, hyper-storm conditions
        double[] extremeElevations = {3.5, 5.0, 10.0, 50.0, 100.0};
        double[] extremeHeights = {2.5, 3.0, 4.0, 10.0};
        double[] extremeSharpnesses = {1.8, 2.5, 3.0, 5.0};

        for (double elev : extremeElevations) {
            for (double h : extremeHeights) {
                for (double s : extremeSharpnesses) {
                    for (double x = -20.0; x <= 20.0; x += 10.0) {
                        float val = StormFoamMath.computeStormFoamIntensity(elev, h, s, 35.0, 3.14, x, -x);
                        assertTrue(val >= 0.0f && val <= 0.95f,
                                "Storm foam opacity must stay within [0.0, 0.95], got: " + val);
                    }
                }
            }
        }
    }

    @Test
    @DisplayName("Deterministic: identical inputs yield identical output")
    public void testDeterministic() {
        for (int i = 0; i < 20; i++) {
            double elev = 1.8 + i * 0.1;
            double x = 12.345 + i * 3.14;
            double z = -45.678 - i * 2.71;
            float first = StormFoamMath.computeStormFoamIntensity(elev, 3.0, 1.6, 20.0, 1.23, x, z);
            float second = StormFoamMath.computeStormFoamIntensity(elev, 3.0, 1.6, 20.0, 1.23, x, z);
            assertEquals(first, second, 0.0f, "Identical inputs must produce identical output");
        }
    }
}
