package com.toin.piratesableseas.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FloodSurfaceMathTest {
    @Test void wetNeighboursShareTheirWholeEdge() {
        float[] levels = {0.8f, 0.2f, 0.6f, 0.1f};
        float shared0 = FloodSurfaceMath.corner(levels, 2, 2, 0, 1, 0);
        float shared1 = FloodSurfaceMath.corner(levels, 2, 2, 0, 1, 1);
        for (float t : new float[]{0, 0.2f, 0.5f, 1}) {
            float left = FloodSurfaceMath.height(0.72f, 0.54f, shared1, shared0, 1, t);
            float right = FloodSurfaceMath.height(shared0, shared1, 0.09f, 0.18f, 0, t);
            assertEquals(left, right, 0.000001f);
        }
        assertEquals(0.45f, shared0, 0.000001f);
    }
    @Test void ingressBendsProgressivelyDownAndMeetsBothEnds() {
        assertEquals(5, FloodSurfaceMath.fallingHeight(5, 1, 0));
        assertEquals(1, FloodSurfaceMath.fallingHeight(5, 1, 1));
        double previous = 5, previousDrop = 0;
        for (int i = 1; i <= 8; i++) {
            double height = FloodSurfaceMath.fallingHeight(5, 1, i / 8.0);
            assertTrue(height <= previous);
            assertTrue(previous - height >= previousDrop);
            previousDrop = previous - height; previous = height;
        }
    }
    @Test void dryCellsDoNotRaiseWaterAndSmallAmountsRemainVisible() {
        assertEquals(0, FloodSurfaceMath.corner(new float[4], 2, 2, 0, 1, 1));
        assertTrue(FloodSurfaceMath.corner(new float[]{0.004f, 0, 0, 0}, 2, 2, 0, 1, 1) > 0);
    }
    @Test void nearlyEmptyNeighbourDoesNotMakeSharedSurfaceJumpAtVisibilityThreshold() {
        float[] levels = {0.8f, 0.00099f};
        float before = FloodSurfaceMath.corner(levels, 2, 1, 0, 1, 0);
        levels[1] = 0.00101f;
        float after = FloodSurfaceMath.corner(levels, 2, 1, 0, 1, 0);
        assertEquals(before, after, 0.001f);
        assertTrue(after > 0.70f);
    }
    @Test void repeatedArrivalAndDepartureOfTinyParcelsKeepsPoolHeightStable() {
        float[] levels = {0.8f, 0};
        float dryNeighbour = FloodSurfaceMath.corner(levels, 2, 1, 0, 1, 0);
        for (int frame = 0; frame < 120; frame++) {
            levels[1] = frame % 2 == 0 ? 0.0011f : 0;
            assertEquals(dryNeighbour, FloodSurfaceMath.corner(levels, 2, 1, 0, 1, 0), 0.005f);
        }
    }
}
