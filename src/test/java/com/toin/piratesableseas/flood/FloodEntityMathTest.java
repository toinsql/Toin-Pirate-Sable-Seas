package com.toin.piratesableseas.flood;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FloodEntityMathTest {
    @Test void normalWaterMovementStartsAtFourTenthsInASingleCell() {
        assertFalse(FloodEntityMath.inWater(0.399f));
        assertTrue(FloodEntityMath.inWater(0.4f));
        assertTrue(FloodEntityMath.inWater(0.6f));
        assertTrue(FloodEntityMath.inWater(1));
    }

    @Test void eyeThresholdAndWadingFactor() {
        assertFalse(FloodEntityMath.eyesInWater(0.699f));
        assertTrue(FloodEntityMath.eyesInWater(0.7f));
        assertEquals(1.0, FloodEntityMath.wadingFactor(0));
        assertEquals(0.93, FloodEntityMath.wadingFactor(0.2f), 1e-8);
    }
}
