package com.toin.piratesableseas.ocean;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for BoatTiltMath pure tilt holding, decay, smoothstep blending, and clamping.
 */
public class BoatTiltMathTest {

    @Test
    @DisplayName("holdTilt returns current tilt unchanged (identity)")
    public void testHoldTiltIdentity() {
        float[] sampleTilts = {-45.0f, -15.5f, -0.01f, 0.0f, 0.001f, 12.34f, 45.0f, 90.0f};
        for (float tilt : sampleTilts) {
            assertEquals(tilt, BoatTiltMath.holdTilt(tilt), 1e-6f,
                    "holdTilt must return the current tilt unchanged for " + tilt);
        }
    }

    @Test
    @DisplayName("decayToLevel reaches exactly 0 after a few hundred iterations with rate 0.1")
    public void testDecayToLevelReachesZero() {
        // Test positive tilt
        float tiltPositive = 45.0f;
        int iterationsPos = 0;
        int maxIterations = 500;
        while (tiltPositive != 0.0f && iterationsPos < maxIterations) {
            tiltPositive = BoatTiltMath.decayToLevel(tiltPositive, 0.1f);
            iterationsPos++;
        }
        assertEquals(0.0f, tiltPositive, 0.0f, "Positive tilt must reach exactly 0.0f");
        assertTrue(iterationsPos < 200, "Should reach 0 within 200 iterations (actual: " + iterationsPos + ")");

        // Test negative tilt
        float tiltNegative = -45.0f;
        int iterationsNeg = 0;
        while (tiltNegative != 0.0f && iterationsNeg < maxIterations) {
            tiltNegative = BoatTiltMath.decayToLevel(tiltNegative, 0.1f);
            iterationsNeg++;
        }
        assertEquals(0.0f, tiltNegative, 0.0f, "Negative tilt must reach exactly 0.0f");
        assertTrue(iterationsNeg < 200, "Should reach 0 within 200 iterations (actual: " + iterationsNeg + ")");

        // Test near-zero cutoff (|result| < 0.01)
        assertEquals(0.0f, BoatTiltMath.decayToLevel(0.009f, 0.0f), 0.0f, "Absolute result < 0.01 must snap to 0");
        assertEquals(0.0f, BoatTiltMath.decayToLevel(-0.009f, 0.0f), 0.0f, "Absolute result < 0.01 must snap to 0");
        assertEquals(0.0f, BoatTiltMath.decayToLevel(0.0f, 0.1f), 0.0f, "Zero tilt remains zero");
    }

    @Test
    @DisplayName("blendToTarget returns held at tick 0, target at tick >= blendTicks, and is monotonic in between")
    public void testBlendToTarget() {
        int blendTicks = 10;
        float held = 25.0f;
        float target = -15.0f;

        // At tick 0, must return held
        assertEquals(held, BoatTiltMath.blendToTarget(held, target, 0, blendTicks), 1e-6f,
                "Tick 0 must return held tilt");

        // Negative tick should also return held
        assertEquals(held, BoatTiltMath.blendToTarget(held, target, -1, blendTicks), 1e-6f,
                "Negative tick must return held tilt");

        // At tick >= blendTicks, must return target
        assertEquals(target, BoatTiltMath.blendToTarget(held, target, blendTicks, blendTicks), 1e-6f,
                "Tick equal to blendTicks must return target tilt");
        assertEquals(target, BoatTiltMath.blendToTarget(held, target, blendTicks + 5, blendTicks), 1e-6f,
                "Tick greater than blendTicks must return target tilt");

        // Monotonic decreasing when held > target
        float prevValue = held;
        for (int t = 1; t <= blendTicks; t++) {
            float current = BoatTiltMath.blendToTarget(held, target, t, blendTicks);
            assertTrue(current <= prevValue + 1e-6f,
                    "Expected monotonic decrease at tick " + t + ": prev=" + prevValue + ", current=" + current);
            assertTrue(current >= Math.min(held, target) - 1e-6f && current <= Math.max(held, target) + 1e-6f,
                    "Value must remain bounded within [target, held]");
            prevValue = current;
        }

        // Monotonic increasing when held < target
        held = -20.0f;
        target = 30.0f;
        prevValue = held;
        for (int t = 1; t <= blendTicks; t++) {
            float current = BoatTiltMath.blendToTarget(held, target, t, blendTicks);
            assertTrue(current >= prevValue - 1e-6f,
                    "Expected monotonic increase at tick " + t + ": prev=" + prevValue + ", current=" + current);
            assertTrue(current >= Math.min(held, target) - 1e-6f && current <= Math.max(held, target) + 1e-6f,
                    "Value must remain bounded within [held, target]");
            prevValue = current;
        }

        // blendTicks <= 0 returns target immediately
        assertEquals(target, BoatTiltMath.blendToTarget(held, target, 0, 0), 1e-6f,
                "blendTicks <= 0 must return target immediately");
        assertEquals(target, BoatTiltMath.blendToTarget(held, target, 2, -1), 1e-6f,
                "Negative blendTicks must return target immediately");
    }

    @Test
    @DisplayName("clampTilt bounds angle within [-maxDeg, maxDeg]")
    public void testClampTiltBounds() {
        float maxDeg = 35.0f;

        // Inside bounds
        assertEquals(0.0f, BoatTiltMath.clampTilt(0.0f, maxDeg), 1e-6f);
        assertEquals(15.0f, BoatTiltMath.clampTilt(15.0f, maxDeg), 1e-6f);
        assertEquals(-15.0f, BoatTiltMath.clampTilt(-15.0f, maxDeg), 1e-6f);
        assertEquals(35.0f, BoatTiltMath.clampTilt(35.0f, maxDeg), 1e-6f);
        assertEquals(-35.0f, BoatTiltMath.clampTilt(-35.0f, maxDeg), 1e-6f);

        // Outside bounds
        assertEquals(35.0f, BoatTiltMath.clampTilt(50.0f, maxDeg), 1e-6f);
        assertEquals(35.0f, BoatTiltMath.clampTilt(180.0f, maxDeg), 1e-6f);
        assertEquals(-35.0f, BoatTiltMath.clampTilt(-50.0f, maxDeg), 1e-6f);
        assertEquals(-35.0f, BoatTiltMath.clampTilt(-180.0f, maxDeg), 1e-6f);

        // Negative maxDeg should also clamp correctly to [-(abs(maxDeg)), abs(maxDeg)]
        assertEquals(35.0f, BoatTiltMath.clampTilt(50.0f, -maxDeg), 1e-6f);
        assertEquals(-35.0f, BoatTiltMath.clampTilt(-50.0f, -maxDeg), 1e-6f);
    }
}
