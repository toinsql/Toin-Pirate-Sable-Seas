package com.toin.piratesableseas.flood;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FloodEntityMathTest {
    @Test void swimmingRequiresDepthAndSupportFromAbove() {
        assertFalse(FloodEntityMath.swimming(0.399f, 1));
        assertFalse(FloodEntityMath.swimming(0.4f, 0));
        assertTrue(FloodEntityMath.swimming(0.4f, 0.01f));
        assertFalse(FloodEntityMath.swimming(0.899f, 0));
        assertTrue(FloodEntityMath.swimming(0.9f, 0));
    }

    @Test void eyeThresholdAndWadingFactor() {
        assertFalse(FloodEntityMath.eyesInWater(0.699f));
        assertTrue(FloodEntityMath.eyesInWater(0.7f));
        assertEquals(1.0, FloodEntityMath.wadingFactor(0));
        assertEquals(0.93, FloodEntityMath.wadingFactor(0.2f), 1e-8);
    }
}
