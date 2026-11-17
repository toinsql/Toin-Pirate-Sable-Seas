package com.toin.piratesableseas.client;

import org.junit.jupiter.api.Test;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;

class FloodIngressMathTest {
    @Test void lowSideMustNotClimbTowardTheHullBecauseTheOtherSideHasACrest() {
        float lowSide = 1.2f;
        float interior = FloodIngressMath.openingFanHeight(lowSide, 1.4f, 3, 1, 1, 1, -0.5);
        assertTrue(interior <= lowSide - 1 + 0.00001f);
        float previous = lowSide - 1;
        for (int i = 0; i <= 25; i++) {
            float height = FloodIngressMath.openingFanHeight(lowSide, 1.4f, 3, 1, 1, i / 10.0, -0.5);
            assertTrue(height <= previous + 0.00001f);
            previous = height;
        }
    }
    @Test void lateralWallVerticesAreNotAdditionalOceanSources() {
        for (double lateral : new double[]{-2.5, -1.5, 1.5, 2.5}) {
            assertEquals(0.2f, FloodIngressMath.openingFanHeight(2, 3, 4, 1.2, 1, 0, lateral), 0.000001f);
        }
        assertEquals(1, FloodIngressMath.openingFanHeight(2, 3, 4, 1.2, 1, 0, -0.5), 0.000001f);
        assertEquals(3, FloodIngressMath.openingFanHeight(2, 3, 4, 1.2, 1, 0, 0.5), 0.000001f);
        assertTrue(FloodIngressMath.openingFanHeight(2, 3, 4, 1.2, 1, 1, 1.5) > 0.2f);
    }
    @Test void crestAboveShipAtOneEndDoesNotDisableTheOtherWetEnd() {
        float left = FloodIngressMath.contactInlet(2, 1, 1, 3);
        float right = FloodIngressMath.contactInlet(3.1, 1, 1, 3);
        assertEquals(2, left);
        assertEquals(1, right);
        assertEquals(2, FloodIngressMath.contactProfile(left, 1.5f, right, -0.5));
    }
    @Test void currentContactProfileHasNoGeometryHistoryOrOppositeEdgeMaximum() {
        assertEquals(1.2f, FloodIngressMath.contactProfile(1.2f, 1.4f, 3, -0.5));
        assertEquals(1.4f, FloodIngressMath.contactProfile(1.2f, 1.4f, 3, 0));
        assertEquals(3, FloodIngressMath.contactProfile(1.2f, 1.4f, 3, 0.5));
        float highFrame = FloodIngressMath.openingFanHeight(2, 2, 2, 1, 1, 1, -0.5);
        float lowFrame = FloodIngressMath.openingFanHeight(1.2f, 1.2f, 1.2f, 1, 1, 1, -0.5);
        assertEquals(highFrame * 0.2f, lowFrame, 0.000001f);
    }
    @Test void excludesOpenDeckAndWavesAboveShip() {
        assertFalse(FloodIngressMath.openingAllowed(4, 1, 5, false));
        assertFalse(FloodIngressMath.openingAllowed(6, 1, 5, true));
        assertFalse(FloodIngressMath.openingAllowed(1, 1, 5, true));
        assertTrue(FloodIngressMath.openingAllowed(3, 1, 5, true));
    }
    @Test void fanOccupiesWholeNeighbourCellsThroughFacePaths() {
        boolean[] free = new boolean[25]; Arrays.fill(free, true);
        int[] distance = new int[25];
        FloodIngressMath.footprint(free, 5, 5, 12, distance, new int[25]);
        assertEquals(13, Arrays.stream(distance).filter(d -> d >= 0).count());
        assertEquals(0, distance[12]); assertEquals(1, distance[13]);
        assertEquals(2, distance[14]); assertEquals(2, distance[18]);
        assertEquals(-1, distance[0]);
    }
    @Test void wallsBlockNeighbourFlow() {
        boolean[] free = new boolean[25]; Arrays.fill(free, true);
        for (int z = 0; z < 5; z++) free[z * 5 + 3] = false;
        int[] distance = new int[25];
        FloodIngressMath.footprint(free, 5, 5, 12, distance, new int[25]);
        assertEquals(-1, distance[13]); assertEquals(-1, distance[14]);
        assertEquals(1, distance[11]);
    }
    @Test void slopeFadesToFloorWithoutNegativeHeights() {
        assertEquals(2, FloodIngressMath.head(2, 0));
        assertTrue(FloodIngressMath.head(2, 1) < 2);
        assertTrue(FloodIngressMath.head(2, 2) < FloodIngressMath.head(2, 1));
        assertEquals(0, FloodIngressMath.head(2, 3));
    }
    @Test void beginsImmediatelyAboveTheVisiblePoolOrAdjacentFloor() {
        assertFalse(FloodIngressMath.openingAllowed(1.4, 1.4, 5, true));
        assertTrue(FloodIngressMath.openingAllowed(1.401, 1.4, 5, true));
        assertTrue(FloodIngressMath.openingAllowed(1.001, 1, 5, true));
    }
    @Test void slopeTracksWaveHeightAndUsesWholeOpeningWidth() {
        assertEquals(2.25f, FloodIngressMath.inletHeight(2.25, 1, 2));
        assertEquals(3, FloodIngressMath.inletHeight(4.5, 1, 2)); // Full hole, not the ship's open top.
        assertEquals(1.2f, FloodIngressMath.fanHeight(2.2, 1, 1, 0, -0.5), 0.00001f);
        assertEquals(1.2f, FloodIngressMath.fanHeight(2.2, 1, 1, 0, 0.5), 0.00001f);
        float low = FloodIngressMath.fanHeight(1.5, 1.2, 1, 1, 0);
        float high = FloodIngressMath.fanHeight(2.5, 1.2, 1, 1, 0);
        assertTrue(high > low);
        assertEquals(0.2f, FloodIngressMath.fanHeight(2.5, 1.2, 1, 3, 0), 0.00001f);
        assertTrue(FloodIngressMath.fanHeight(2.5, 1.2, 1, 0, 1.5) > 0.2f);
    }
    @Test void incomingWaterAboveDoesNotHideTheReceivingSlope() {
        assertTrue(FloodSurfaceMath.visibleSurface(0, 0.05f, true, false));
        assertTrue(FloodSurfaceMath.visibleSurface(0, 0, true, false));
        assertTrue(FloodSurfaceMath.visibleSurface(0.1f, 0.05f, false, false));
        assertTrue(FloodSurfaceMath.visibleSurface(1, 0.05f, false, true));
        assertFalse(FloodSurfaceMath.visibleSurface(1, 1, false, true));
        assertFalse(FloodSurfaceMath.visibleSurface(1, 1, true, true));
        assertFalse(FloodSurfaceMath.visibleSurface(0, 0, false, false));
    }
    @Test void thinFlowFadesInWithoutChangingExistingPoolOpacity() {
        assertEquals(0, FloodIngressMath.visibilityAlpha(0, 0.003f));
        float thin = FloodIngressMath.visibilityAlpha(0, 0.004f);
        float deeper = FloodIngressMath.visibilityAlpha(0, 0.02f);
        assertTrue(thin > 0 && thin < deeper && deeper < 1);
        assertEquals(1, FloodIngressMath.visibilityAlpha(0, 0.1f));
        assertEquals(1, FloodIngressMath.visibilityAlpha(0.1f, 0.003f));
    }
    @Test void shipTopLimitFadesContinuouslyInsteadOfSwitchingFullFlowOff() {
        assertEquals(1, FloodIngressMath.topFade(4, 5));
        float near = FloodIngressMath.topFade(4.9, 5);
        float nearer = FloodIngressMath.topFade(4.99, 5);
        assertTrue(near > nearer && nearer > 0 && near < 1);
        assertEquals(0, FloodIngressMath.topFade(5, 5));
        assertEquals(0, FloodIngressMath.topFade(5.1, 5));
    }
    @Test void partialWaveContactAtAnOpeningEdgeIsNotLost() {
        float wet = FloodIngressMath.contactInlet(1.4, 1, 1, 5);
        float dry = FloodIngressMath.contactInlet(Double.NaN, 1, 1, 5);
        assertEquals(1.4f, wet);
        assertEquals(1, dry);
        assertEquals(wet, FloodIngressMath.contactProfile(wet, dry, dry, -0.5));
        assertEquals(dry, FloodIngressMath.contactProfile(wet, dry, dry, 0.5));
    }
    @Test void tinyIncomingParcelsDoNotToggleFlowToFullOpacity() {
        float dry = FloodIngressMath.visibilityAlpha(0, 0.008f);
        for (float amount : new float[]{0.00099f, 0.00101f, 0.0011f, 0}) {
            assertEquals(dry, FloodIngressMath.visibilityAlpha(amount, 0.008f), 0.001f);
        }
        float previous = 0;
        for (int i = 0; i <= 100; i++) {
            float alpha = FloodIngressMath.visibilityAlpha(i * 0.001f, 0.003f);
            assertTrue(alpha >= previous && alpha - previous < 0.03f);
            previous = alpha;
        }
        assertEquals(1, previous);
    }
}
