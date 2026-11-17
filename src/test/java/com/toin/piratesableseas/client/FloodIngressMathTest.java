package com.toin.piratesableseas.client;

import org.junit.jupiter.api.Test;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;

class FloodIngressMathTest {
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
        assertEquals(1.4, FloodIngressMath.highestContact(0.8, 1.4, 0.7));
        assertEquals(1.4, FloodIngressMath.highestContact(Double.NaN, 1.4, Double.NaN));
        assertTrue(Double.isNaN(FloodIngressMath.highestContact(Double.NaN, Double.NaN, Double.NaN)));
        assertTrue(FloodIngressMath.openingAllowed(FloodIngressMath.highestContact(0.8, 1.4, 0.7), 1, 5, true));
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
