package com.toin.piratesableseas.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FloodSurfaceMathTest {
    @Test void thinUpperFilmTakesOverWithoutMakingTheExistingPoolDisappear() {
        for (int step = 0; step <= 100; step++) {
            float coverage = step / 100.0f;
            float lower = FloodSurfaceMath.ALPHA * FloodSurfaceMath.remainingAlpha(coverage);
            float upper = FloodSurfaceMath.ALPHA * coverage;
            assertEquals(FloodSurfaceMath.ALPHA, upper + lower * (1 - upper), 0.000001f);
            assertEquals(step < 100, FloodSurfaceMath.visibleSurface(1, coverage, false, true));
        }
        assertEquals(1, FloodSurfaceMath.remainingAlpha(0));
        assertEquals(0, FloodSurfaceMath.remainingAlpha(1));
    }
    @Test void unsupportedParcelAboveDoesNotHideStoredPool() {
        assertTrue(FloodSurfaceMath.visibleSurface(0.6f, 0.03f, false, false));
    }
    @Test void fullWaterMeetsTheNextLayerWithoutAHeightGap() {
        assertEquals(1, FloodSurfaceMath.corner(new float[]{1}, 1, 1, 0, 0, 0), 0.000001f);
        float justBelowFull = FloodSurfaceMath.corner(new float[]{0.995f}, 1, 1, 0, 0, 0);
        assertTrue(1 - justBelowFull < 0.02f);
    }
    @Test void receivingLayerDoesNotChatterWithTransfersAroundTheOldFullThreshold() {
        float[] levels = {0, 1, 0, 0};
        boolean[] full = new boolean[4];
        FloodSurfaceMath.updateFullCells(levels, full);
        for (int frame = 0; frame < 240; frame++) {
            levels[1] = frame % 2 == 0 ? 0.979f : 0.981f;
            levels[2] = frame % 3 == 0 ? 0.03f : 0;
            float[] before = levels.clone();
            FloodSurfaceMath.updateFullCells(levels, full);
            assertTrue(full[1]);
            assertEquals(2, FloodSurfaceMath.receivingLayer(full, 1, 0, 2, 4, y -> y == 0));
            assertArrayEquals(before, levels); // Render decisions never modify stored volume.
            assertFalse(FloodSurfaceMath.visibleSurface(levels[1], 1, false, full[1]));
            assertTrue(FloodSurfaceMath.visibleSurface(levels[2], 0, true, full[2]));
        }
        levels[1] = 0.4f; // Scooping must release the old support immediately.
        FloodSurfaceMath.updateFullCells(levels, full);
        assertFalse(full[1]);
        assertEquals(1, FloodSurfaceMath.receivingLayer(full, 1, 0, 2, 4, y -> y == 0));
        assertTrue(FloodSurfaceMath.visibleSurface(levels[1], 0.03f, false, full[1]));
    }
    @Test void nearlyFullCellsDoNotGainSupportBeforeTheyHaveFilled() {
        boolean[] full = new boolean[4];
        for (float amount : new float[]{0.979f, 0.981f, 0.979f, 0.99f}) {
            FloodSurfaceMath.updateFullCells(new float[]{0, amount, 0.03f, 0}, full);
            assertFalse(full[1]);
            assertEquals(1, FloodSurfaceMath.receivingLayer(full, 1, 0, 2, 4, y -> y == 0));
        }
    }
    @Test void receiverUsesItsOwnColumnAndStopsAtSolidCeilings() {
        boolean[] full = {false, false, true, false, false, false, false, false};
        assertEquals(2, FloodSurfaceMath.receivingLayer(full, 2, 0, 2, 4, y -> y == 0));
        assertEquals(1, FloodSurfaceMath.receivingLayer(full, 2, 1, 2, 4, y -> y == 0));
        assertEquals(1, FloodSurfaceMath.receivingLayer(full, 2, 0, 1, 4, y -> y == 0 || y == 2));
    }
    @Test void thinDepthIsPreservedAndLastFivePercentJoinContinuously() {
        assertEquals(0.18f, FloodSurfaceMath.depth(0.2f), 0.000001f);
        assertEquals(FloodSurfaceMath.depth(0.95f), FloodSurfaceMath.depth(0.950001f), 0.00001f);
        float previous = 0;
        for (int i = 0; i <= 1000; i++) {
            float depth = FloodSurfaceMath.depth(i / 1000.0f);
            assertTrue(depth >= previous && depth - previous < 0.003f);
            previous = depth;
        }
        assertEquals(1, previous, 0.000001f);
    }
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
