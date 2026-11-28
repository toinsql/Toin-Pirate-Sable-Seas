package com.toin.piratesableseas.hull;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HullQuadClipTest {
    private static final double[][] FLAT = {{0, 0, 0}, {0, 0, 1}, {1, 0, 1}, {1, 0, 0}};

    @Test void clipsAtTheExactWallAndKeepsExteriorArea() {
        HullQuadClip clip = new HullQuadClip();
        clip.reset();
        clip.subtract(FLAT, new HullInteriorMap.Box(0, -1, 0, 0.37, 1, 1));

        assertFalse(clip.isFull());
        assertEquals(0.63, visibleArea(clip), 1e-6);
        for (int i = 0; i < clip.polygonCount(); i++) {
            for (int j = 0; j < clip.vertexCount(i); j++) {
                assertTrue(clip.u(i, j) >= 0.37 - 1e-6);
            }
        }
    }

    @Test void clipsADiagonalWallWithoutGridStairSteps() {
        double[][] rotated = {{0, 0, 0}, {1, 0, 1}, {2, 0, 0}, {1, 0, -1}};
        HullQuadClip clip = new HullQuadClip();
        clip.reset();
        clip.subtract(rotated, new HullInteriorMap.Box(0, -1, -2, 0.7, 1, 2));

        assertEquals(1 - 0.7 * 0.7 / 2, visibleArea(clip), 1e-6);
        for (int i = 0; i < clip.polygonCount(); i++) {
            for (int j = 0; j < clip.vertexCount(i); j++) {
                assertTrue(clip.u(i, j) + clip.v(i, j) >= 0.7 - 1e-6);
            }
        }
    }

    @Test void overlappingBoxesOnlySubtractTheirUnion() {
        HullQuadClip clip = new HullQuadClip();
        clip.reset();
        clip.subtract(FLAT, new HullInteriorMap.Box(0, 0, 0, 0.7, 1, 1));
        clip.subtract(FLAT, new HullInteriorMap.Box(0.4, 0, 0, 0.9, 1, 1));
        assertEquals(0.1, visibleArea(clip), 1e-6);
        clip.subtract(FLAT, new HullInteriorMap.Box(0, -1, 0, 1, 1, 1));
        assertTrue(clip.isEmpty());
    }

    @Test void slopedSurfaceClipsAtTheHeightOfTheHull() {
        double[][] slope = {{0, 0, 0}, {0, 0, 1}, {1, 2, 1}, {1, 2, 0}};
        HullQuadClip clip = new HullQuadClip();
        clip.reset();
        clip.subtract(slope, new HullInteriorMap.Box(0, -1, 0, 1, 0.8, 1));
        assertEquals(0.6, visibleArea(clip), 1e-6);
    }

    @Test void aMissKeepsTheOriginalQuad() {
        HullQuadClip clip = new HullQuadClip();
        clip.reset();
        clip.subtract(FLAT, new HullInteriorMap.Box(0.2, 0.5, 0.2, 0.8, 1, 0.8));
        assertTrue(clip.isFull());
        assertEquals(1, visibleArea(clip), 1e-6);
    }

    @Test void resetRestoresAllFloodSurfaceTrianglesBetweenShips() {
        HullQuadClip clip = new HullQuadClip();
        clip.reset();
        clip.subtract(FLAT, new HullInteriorMap.Box(0, -1, 0, 1, 1, 1));
        assertTrue(clip.isEmpty());

        clip.reset();
        assertTrue(clip.isFull());
        assertEquals(1, visibleArea(clip));
        clip.subtract(FLAT, new HullInteriorMap.Box(0.6, -1, 0, 1, 1, 1));
        assertEquals(0.6, visibleArea(clip), 1e-6);
    }

    @Test void overlayCutsDoNotAccumulateAcrossLayersOrAlterTheWaterMesh() {
        HullQuadClip water = new HullQuadClip();
        water.reset();
        water.subtract(FLAT, new HullInteriorMap.Box(-1, -1, -1, 0.2, 1, 2));
        HullQuadClip foam = new HullQuadClip();
        foam.copyFrom(water);
        foam.subtract(FLAT, new HullInteriorMap.Box(-1, -1, -1, 0.7, 1, 2));
        assertEquals(0.3, visibleArea(foam), 1e-6);
        assertEquals(0.8, visibleArea(water), 1e-6);

        foam.copyFrom(water);
        foam.subtract(FLAT, new HullInteriorMap.Box(-1, -1, -1, 0.3, 1, 2));
        assertEquals(0.7, visibleArea(foam), 1e-6);
        assertEquals(0.8, visibleArea(water), 1e-6);
    }

    @Test void raisedOverlayAlsoClipsItsShiftedBoundaryOnATiltedHull() {
        HullQuadClip clip = new HullQuadClip();
        clip.reset();
        var box = new HullInteriorMap.Box(-1, -1, -1, 0.5, 1, 2);
        clip.subtract(FLAT, box);
        double[][] raisedInHullSpace = {{-0.2, 0.2, 0}, {-0.2, 0.2, 1},
                {0.8, 0.2, 1}, {0.8, 0.2, 0}};
        clip.subtract(raisedInHullSpace, box);
        assertEquals(0.3, visibleArea(clip), 1e-6);
        for (int p = 0; p < clip.polygonCount(); p++) {
            for (int v = 0; v < clip.vertexCount(p); v++) assertTrue(clip.u(p, v) >= 0.7 - 1e-6);
        }
    }

    private static double visibleArea(HullQuadClip clip) {
        double area = 0;
        for (int i = 0; i < clip.polygonCount(); i++) {
            int n = clip.vertexCount(i);
            for (int j = 0; j < n; j++) {
                int k = (j + 1) % n;
                area += clip.v(i, j) * clip.u(i, k) - clip.u(i, j) * clip.v(i, k);
            }
        }
        return area / 2;
    }
}
