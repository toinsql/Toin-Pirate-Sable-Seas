package com.toin.piratesableseas.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShoreFoamStabilizerTest {
    @Test
    void transientGapDoesNotEraseFoamInOneFrame() {
        ShoreFoamStabilizer foam = new ShoreFoamStabilizer();
        assertEquals(0.8f, foam.sample(10, -4, 100, 0.8f));
        assertTrue(foam.sample(10, -4, 100.1, 0) > 0.78f);
        assertEquals(0.8f, foam.sample(10, -4, 100.2, 0.8f));
        assertTrue(foam.sample(10, -4, 110.2, 0) > 0.0f);
        assertEquals(0.0f, foam.sample(10, -4, 125.2, 0));
    }

    @Test
    void differentPositionsAndWorldResetDoNotReuseOldValues() {
        ShoreFoamStabilizer foam = new ShoreFoamStabilizer();
        foam.sample(-1, 0, 20, 1);
        assertEquals(0.0f, foam.sample(255, 0, 20.1, 0));
        foam.sample(-1, 0, 21, 1);
        foam.forget(-1, 0);
        assertEquals(0.0f, foam.sample(-1, 0, 21.1, 0));
        foam.sample(-1, 0, 22, 1);
        foam.clear();
        assertEquals(0.0f, foam.sample(-1, 0, 22.1, 0));
    }
}
