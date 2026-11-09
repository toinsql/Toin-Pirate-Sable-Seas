package com.toin.piratesableseas.ocean;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for EnclosureMath water enclosure classification, amplitude multiplier,
 * network quantization, bilinear interpolation, and connected cluster search.
 */
public class EnclosureMathTest {

    @Test
    void coastalBreakersKeepGeometricEnclosureWithoutShallowWaterOverride() {
        assertEquals(0.9f, EnclosureMath.coastalAmplitude(true, false, false, false, 50, -1, -1, -1, 0.95f), 1e-6f);
        assertEquals(0.05f, EnclosureMath.coastalAmplitude(true, true, true, true, 80, 80, 80, 80, 0.95f), 1e-6f);
        assertEquals(0.30f, EnclosureMath.coastalAmplitude(true, true, false, false, 200, 250, -1, -1, 0.95f), 1e-6f);
        assertEquals(0.05f, EnclosureMath.amplitudeMultiplier(EnclosureMath.calculateReduction(
                true, false, false, false, 50, -1, -1, -1, 5, 0.95f)), 1e-6f);
    }

    @Test
    @DisplayName("Direction combinations: 0 directions returns 0.0f; 1 returns 0.10f; N+E returns 0.20f; N+S returns 0.70f; E+W returns 0.70f; 3 directions returns 0.75f; 4 directions returns 0.95f")
    public void testDirectionCombinations() {
        // 0 directions: open ocean
        assertEquals(0.0f, EnclosureMath.calculateReduction(false, false, false, false), 1e-6f);

        // 1 direction: open coast
        assertEquals(0.10f, EnclosureMath.calculateReduction(true, false, false, false), 1e-6f);
        assertEquals(0.10f, EnclosureMath.calculateReduction(false, true, false, false), 1e-6f);
        assertEquals(0.10f, EnclosureMath.calculateReduction(false, false, true, false), 1e-6f);
        assertEquals(0.10f, EnclosureMath.calculateReduction(false, false, false, true), 1e-6f);

        // 2 directions adjacent: bay corner
        assertEquals(0.20f, EnclosureMath.calculateReduction(true, false, true, false), 1e-6f); // N + E
        assertEquals(0.20f, EnclosureMath.calculateReduction(true, false, false, true), 1e-6f); // N + W
        assertEquals(0.20f, EnclosureMath.calculateReduction(false, true, true, false), 1e-6f); // S + E
        assertEquals(0.20f, EnclosureMath.calculateReduction(false, true, false, true), 1e-6f); // S + W

        // 2 directions opposite: strait/channel default 70% reduction
        assertEquals(0.70f, EnclosureMath.calculateReduction(true, true, false, false), 1e-6f); // N + S
        assertEquals(0.70f, EnclosureMath.calculateReduction(false, false, true, true), 1e-6f); // E + W

        // 3 directions: enclosed bay
        assertEquals(0.75f, EnclosureMath.calculateReduction(true, true, true, false), 1e-6f);
        assertEquals(0.75f, EnclosureMath.calculateReduction(true, true, false, true), 1e-6f);
        assertEquals(0.75f, EnclosureMath.calculateReduction(true, false, true, true), 1e-6f);
        assertEquals(0.75f, EnclosureMath.calculateReduction(false, true, true, true), 1e-6f);

        // 4 directions: enclosed lake with default max reduction (0.95f)
        assertEquals(0.95f, EnclosureMath.calculateReduction(true, true, true, true), 1e-6f);
        assertEquals(0.95f, EnclosureMath.calculateReduction(true, true, true, true, 0.95f), 1e-6f);

        // 4 directions: max reduction clamping [0.90, 1.00]
        assertEquals(0.90f, EnclosureMath.calculateReduction(true, true, true, true, 0.80f), 1e-6f);
        assertEquals(0.92f, EnclosureMath.calculateReduction(true, true, true, true, 0.92f), 1e-6f);
        assertEquals(1.00f, EnclosureMath.calculateReduction(true, true, true, true, 1.10f), 1e-6f);
    }

    @Test
    @DisplayName("Opposite passage distance: <= 150m yields 95% reduction, > 150m yields 70% reduction")
    public void testOppositePassageDistanceClassification() {
        // Deep water (depth = 30 > 15), so depth does not trigger 95%
        int deep = 30;

        // Narrow strait: North 80m, South 60m (<= 150m) -> 95% reduction
        assertEquals(0.95f, EnclosureMath.calculateReduction(true, true, false, false, 80, 60, -1, -1, deep), 1e-6f);

        // Narrow strait boundary: North 150m, South 150m (<= 150m) -> 95% reduction
        assertEquals(0.95f, EnclosureMath.calculateReduction(true, true, false, false, 150, 150, -1, -1, deep), 1e-6f);

        // East-West narrow strait: East 100m, West 40m -> 95% reduction
        assertEquals(0.95f, EnclosureMath.calculateReduction(false, false, true, true, -1, -1, 100, 40, deep), 1e-6f);

        // Wide strait: North 200m, South 250m (> 150m) -> 70% reduction
        assertEquals(0.70f, EnclosureMath.calculateReduction(true, true, false, false, 200, 250, -1, -1, deep), 1e-6f);

        // Wide strait: North 40m, South 300m (sum > 150m and south > 150m) -> 70% reduction
        assertEquals(0.70f, EnclosureMath.calculateReduction(true, true, false, false, 40, 300, -1, -1, deep), 1e-6f);
    }

    @Test
    @DisplayName("Block depth classification: depth <= 10 blocks is automatically 95% reduction")
    public void testBlockDepthClassification() {
        // In open ocean (0 directions), depth <= 10 yields 95% reduction
        assertEquals(0.95f, EnclosureMath.calculateReduction(false, false, false, false, -1, -1, -1, -1, 5), 1e-6f);
        assertEquals(0.95f, EnclosureMath.calculateReduction(false, false, false, false, -1, -1, -1, -1, 10), 1e-6f);
        assertEquals(0.95f, EnclosureMath.calculateReduction(false, false, false, false, -1, -1, -1, -1, 0), 1e-6f);

        // In open ocean, depth > 10 remains 0% reduction
        assertEquals(0.0f, EnclosureMath.calculateReduction(false, false, false, false, -1, -1, -1, -1, 11), 1e-6f);
        assertEquals(0.0f, EnclosureMath.calculateReduction(false, false, false, false, -1, -1, -1, -1, 15), 1e-6f);
        assertEquals(0.0f, EnclosureMath.calculateReduction(false, false, false, false, -1, -1, -1, -1, 30), 1e-6f);

        // On open coast (1 direction): depth <= 10 is 95%, depth > 10 is 10%
        assertEquals(0.95f, EnclosureMath.calculateReduction(true, false, false, false, 200, -1, -1, -1, 5), 1e-6f);
        assertEquals(0.10f, EnclosureMath.calculateReduction(true, false, false, false, 200, -1, -1, -1, 15), 1e-6f);

        // In wide strait (2 opposite directions): depth <= 10 is 95%, depth > 10 is 70%
        assertEquals(0.95f, EnclosureMath.calculateReduction(true, true, false, false, 300, 300, -1, -1, 8), 1e-6f);
        assertEquals(0.70f, EnclosureMath.calculateReduction(true, true, false, false, 300, 300, -1, -1, 15), 1e-6f);
    }

    @Test
    @DisplayName("Multiplier check: 0.95f reduction yields 0.05f amplitude multiplier")
    public void testMultiplierCheck() {
        assertEquals(0.05f, EnclosureMath.amplitudeMultiplier(0.95f), 1e-6f);
        assertEquals(1.00f, EnclosureMath.amplitudeMultiplier(0.00f), 1e-6f);
        assertEquals(0.90f, EnclosureMath.amplitudeMultiplier(0.10f), 1e-6f);
        assertEquals(0.50f, EnclosureMath.amplitudeMultiplier(0.50f), 1e-6f);
        assertEquals(0.25f, EnclosureMath.amplitudeMultiplier(0.75f), 1e-6f);
        assertEquals(0.00f, EnclosureMath.amplitudeMultiplier(1.00f), 1e-6f);

        // Clamp checks outside [0, 1]
        assertEquals(1.00f, EnclosureMath.amplitudeMultiplier(-0.20f), 1e-6f);
        assertEquals(0.00f, EnclosureMath.amplitudeMultiplier(1.50f), 1e-6f);
    }

    @Test
    @DisplayName("Network byte round-trip: factorToByte and byteToFactor roundtrip within 0.005 for values in [0, 1]")
    public void testNetworkByteRoundTrip() {
        for (float factor = 0.0f; factor <= 1.0f; factor += 0.001f) {
            byte b = EnclosureMath.factorToByte(factor);
            float restored = EnclosureMath.byteToFactor(b);
            float diff = Math.abs(restored - factor);
            assertTrue(diff <= 0.005f,
                    "Roundtrip difference (" + diff + ") must be <= 0.005 for factor=" + factor + ", byte=" + b + ", restored=" + restored);
        }

        // Exact boundary checks
        assertEquals(0, EnclosureMath.factorToByte(0.0f));
        assertEquals(0.0f, EnclosureMath.byteToFactor((byte) 0), 1e-6f);

        assertEquals((byte) 255, EnclosureMath.factorToByte(1.0f));
        assertEquals(1.0f, EnclosureMath.byteToFactor((byte) 255), 1e-6f);
    }

    @Test
    @DisplayName("Cluster checker: a single 1x1 block returns false (< 9); a 2x2 platform (4 blocks) returns false; a 3x3 platform (9 blocks) returns true; a line of 9 blocks returns true; empty space returns false")
    public void testClusterChecker() {
        // Empty space returns false
        EnclosureMath.SolidGridQuery emptyQuery = (x, z) -> false;
        assertFalse(EnclosureMath.hasConnectedCluster(emptyQuery, 0, 0, 9));
        assertFalse(EnclosureMath.hasConnectedCluster(emptyQuery, 0, 0));

        // Single 1x1 block returns false (< 9)
        EnclosureMath.SolidGridQuery singleQuery = (x, z) -> x == 5 && z == 5;
        assertFalse(EnclosureMath.hasConnectedCluster(singleQuery, 5, 5, 9));
        assertFalse(EnclosureMath.hasConnectedCluster(singleQuery, 0, 0, 9));

        // 2x2 platform (4 blocks: (10,10), (10,11), (11,10), (11,11)) returns false (< 9)
        EnclosureMath.SolidGridQuery platform2x2 = (x, z) -> x >= 10 && x <= 11 && z >= 10 && z <= 11;
        assertFalse(EnclosureMath.hasConnectedCluster(platform2x2, 10, 10, 9));
        assertFalse(EnclosureMath.hasConnectedCluster(platform2x2, 11, 11, 9));
        // But with minSize=4, 2x2 should return true
        assertTrue(EnclosureMath.hasConnectedCluster(platform2x2, 10, 10, 4));

        // 3x3 platform (9 blocks: (0,0) to (2,2)) returns true (>= 9)
        EnclosureMath.SolidGridQuery platform3x3 = (x, z) -> x >= 0 && x <= 2 && z >= 0 && z <= 2;
        assertTrue(EnclosureMath.hasConnectedCluster(platform3x3, 0, 0, 9));
        assertTrue(EnclosureMath.hasConnectedCluster(platform3x3, 1, 1, 9));
        assertTrue(EnclosureMath.hasConnectedCluster(platform3x3, 2, 2));

        // A line of 9 blocks ((0,0) to (8,0)) returns true
        EnclosureMath.SolidGridQuery line9 = (x, z) -> z == 0 && x >= 0 && x < 9;
        assertTrue(EnclosureMath.hasConnectedCluster(line9, 0, 0, 9));
        assertTrue(EnclosureMath.hasConnectedCluster(line9, 4, 0, 9)); // start in middle
        assertTrue(EnclosureMath.hasConnectedCluster(line9, 8, 0, 9)); // start at end

        // Line of 8 blocks returns false (< 9)
        EnclosureMath.SolidGridQuery line8 = (x, z) -> z == 0 && x >= 0 && x < 8;
        assertFalse(EnclosureMath.hasConnectedCluster(line8, 0, 0, 9));

        // Negative coordinates work correctly
        EnclosureMath.SolidGridQuery negPlatform = (x, z) -> x >= -10 && x <= -8 && z >= -20 && z <= -18;
        assertTrue(EnclosureMath.hasConnectedCluster(negPlatform, -10, -20, 9));

        // Null query or non-positive minSize edge cases
        assertFalse(EnclosureMath.hasConnectedCluster(null, 0, 0, 9));
        assertTrue(EnclosureMath.hasConnectedCluster(platform3x3, 0, 0, 0));
    }

    @Test
    @DisplayName("Bilinear interpolation: tx=0, tz=0 returns c00; tx=1, tz=1 returns c11; tx=0.5, tz=0.5 returns average of 4 corners")
    public void testBilinearInterpolation() {
        float c00 = 10.0f;
        float c10 = 20.0f;
        float c01 = 30.0f;
        float c11 = 40.0f;

        // tx=0, tz=0 returns c00
        assertEquals(c00, EnclosureMath.interpolateBilinear(c00, c10, c01, c11, 0.0f, 0.0f), 1e-6f);

        // tx=1, tz=1 returns c11
        assertEquals(c11, EnclosureMath.interpolateBilinear(c00, c10, c01, c11, 1.0f, 1.0f), 1e-6f);

        // tx=1, tz=0 returns c10
        assertEquals(c10, EnclosureMath.interpolateBilinear(c00, c10, c01, c11, 1.0f, 0.0f), 1e-6f);

        // tx=0, tz=1 returns c01
        assertEquals(c01, EnclosureMath.interpolateBilinear(c00, c10, c01, c11, 0.0f, 1.0f), 1e-6f);

        // tx=0.5, tz=0.5 returns average of 4 corners
        float expectedAverage = (c00 + c10 + c01 + c11) / 4.0f; // 25.0f
        assertEquals(expectedAverage, EnclosureMath.interpolateBilinear(c00, c10, c01, c11, 0.5f, 0.5f), 1e-6f);

        // Intermediate point tx=0.25, tz=0.75
        float c0 = c00 * 0.75f + c10 * 0.25f; // 10*0.75 + 20*0.25 = 12.5f
        float c1 = c01 * 0.75f + c11 * 0.25f; // 30*0.75 + 40*0.25 = 32.5f
        float expectedInterp = c0 * 0.25f + c1 * 0.75f; // 12.5*0.25 + 32.5*0.75 = 27.5f
        assertEquals(expectedInterp, EnclosureMath.interpolateBilinear(c00, c10, c01, c11, 0.25f, 0.75f), 1e-6f);
    }
}
