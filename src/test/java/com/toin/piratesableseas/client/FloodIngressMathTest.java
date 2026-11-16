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
        assertEquals(0.85f, FloodIngressMath.cellHead(5, 0));
        assertEquals(0.25f, FloodIngressMath.cellHead(2.25, 2));
        assertEquals(2, FloodIngressMath.head(2, 0));
        assertTrue(FloodIngressMath.head(2, 1) < 2);
        assertTrue(FloodIngressMath.head(2, 2) < FloodIngressMath.head(2, 1));
        assertEquals(0, FloodIngressMath.head(2, 3));
    }
}
