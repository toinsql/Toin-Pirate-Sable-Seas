package com.toin.piratesableseas.ocean;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ReturnCurrentMathTest {
    @Test
    void lowShoreReturnIsBoundedAndSmoothAtTwentyFive() {
        assertEquals(0.0, ReturnCurrentMath.speed(25, CoastalWaveMath.LOW_SHORE, 1, 0));
        assertEquals(0.0, ReturnCurrentMath.speed(26, CoastalWaveMath.LOW_SHORE, 1, 0));
        assertEquals(ReturnCurrentMath.MAX_SPEED, ReturnCurrentMath.speed(20, CoastalWaveMath.LOW_SHORE, 1, 0), 1e-12);
        assertTrue(ReturnCurrentMath.speed(24.999, CoastalWaveMath.LOW_SHORE, 1, 0) < 1e-8);
        for (double d = 0; d < 25; d += 0.1) {
            double speed = ReturnCurrentMath.speed(d, CoastalWaveMath.LOW_SHORE, 1, 0);
            assertTrue(speed > 0 && speed <= ReturnCurrentMath.MAX_SPEED);
            assertTrue(-speed < 0, "A positive landward direction yields a seaward impulse");
        }
    }

    @Test
    void highWallsAndMissingDataDoNotAddReturnCurrent() {
        assertEquals(0.0, ReturnCurrentMath.speed(10, CoastalWaveMath.HIGH_WALL, 1, 1));
        assertEquals(0.0, ReturnCurrentMath.speed(10, CoastalWaveMath.UNKNOWN, 1, 0));
        assertEquals(0.0, ReturnCurrentMath.speed(10, CoastalWaveMath.LOW_SHORE, 0, 0));
        assertEquals(1.0, ReturnCurrentMath.m17Scale(10, CoastalWaveMath.HIGH_WALL));
        assertEquals(1.0, ReturnCurrentMath.m17Scale(10, CoastalWaveMath.UNKNOWN));
        assertTrue(ReturnCurrentMath.speed(10, CoastalWaveMath.LOW_SHORE, 0.05, 0) > 0.003,
                "The default shallow-water enclosure should not make return drift imperceptible");
    }

    @Test
    void m17AndReturnCompositionCrossesSmoothlyAtTheChosenBoundary() {
        for (double d = 0; d < 25; d += 0.25) {
            double m17 = 0.005 * ReturnCurrentMath.m17Scale(d, CoastalWaveMath.LOW_SHORE);
            double outward = ReturnCurrentMath.speed(d, CoastalWaveMath.LOW_SHORE, 1, 0);
            assertTrue(m17 - outward < 0.0);
        }
        assertEquals(0.0, ReturnCurrentMath.m17Scale(25, CoastalWaveMath.LOW_SHORE));
        assertEquals(1.0, ReturnCurrentMath.m17Scale(30, CoastalWaveMath.LOW_SHORE));
        assertEquals(1.0, ReturnCurrentMath.m17Scale(31, CoastalWaveMath.LOW_SHORE));
        assertTrue(ReturnCurrentMath.m17Scale(25.001, CoastalWaveMath.LOW_SHORE) < 1e-6);
        assertTrue(1.0 - ReturnCurrentMath.m17Scale(29.999, CoastalWaveMath.LOW_SHORE) < 1e-6);
    }
}
