package com.toin.piratesableseas.ocean;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CoastalRefractionMathTest {

    @Test
    void testOpenOceanReturnsPureWind() {
        var r = CoastalRefractionMath.computeRefractedDirection(1.0, 0.0, 0.0, 1.0, 40.0, 35.0);
        assertEquals(0.0, r.shoreWeight());
        assertEquals(1.0, r.dirX());
        assertEquals(0.0, r.dirZ());
    }

    @Test
    void testBeachReturnsPureShore() {
        var r = CoastalRefractionMath.computeRefractedDirection(1.0, 0.0, 0.0, 1.0, 0.0, 35.0);
        assertEquals(1.0, r.shoreWeight(), 1e-9);
        assertEquals(0.0, r.dirX(), 1e-9);
        assertEquals(1.0, r.dirZ(), 1e-9);
    }

    @Test
    void testMidpointBlends() {
        var r = CoastalRefractionMath.computeRefractedDirection(1.0, 0.0, 0.0, 1.0, 17.5, 35.0);
        assertEquals(0.5, r.shoreWeight(), 1e-6);
        double s = Math.sqrt(0.5);
        assertEquals(s, r.dirX(), 1e-6);
        assertEquals(s, r.dirZ(), 1e-6);
    }

    @Test
    void testNormalizedOutput() {
        for (double d = 0.0; d < 35.0; d += 0.7) {
            var r = CoastalRefractionMath.computeRefractedDirection(0.6, -0.8, -0.3, 0.9539392014, d, 35.0);
            assertEquals(1.0, Math.hypot(r.dirX(), r.dirZ()), 1e-6);
        }
    }
}
