package com.toin.piratesableseas.flood;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BucketPourMathTest {
    @Test void atomizedMistStaysAtItsReleasePointEvenForFastMovingPlayers() {
        double x = 0, y = 0, vx = BucketPourMath.initialVelocity(8, true), vy = BucketPourMath.initialVelocity(5, true);
        for (int tick = 0; tick < BucketPourMath.MIST_LIFETIME; tick++) {
            vx = BucketPourMath.horizontal(vx, true); vy = BucketPourMath.vertical(vy, true);
            x += vx; y += vy;
        }
        assertEquals(0, x); assertEquals(0, y);
    }
    @Test void waterSheetsMoveForwardSlowlyAndFallRatherThanFlyingLikeAnEgg() {
        double vx = BucketPourMath.initialVelocity(BucketPourMath.SPEED, false), vy = 0, x = 0, y = 0;
        for (int tick = 0; tick < 20; tick++) {
            double previous = vx;
            vx = BucketPourMath.horizontal(vx, false); vy = BucketPourMath.vertical(vy, false);
            assertTrue(vx > 0 && vx < previous);
            x += vx; y += vy;
        }
        assertTrue(x > 1 && x < 2.1, "Short pour, not the old twelve-block launch");
        assertTrue(y < 0);
    }
    @Test void carriedVolumesAreFiniteAndNeverAmplified() {
        for (float value : new float[]{Float.NaN, Float.POSITIVE_INFINITY, -1}) assertEquals(0, BucketPourMath.volume(value));
        assertEquals(1, BucketPourMath.volume(2));
        assertEquals(0.02f, BucketPourMath.volume(0.02f));
    }
}
