package com.toin.piratesableseas.hull;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HullQuadClipTest {
    private static final double[][] FLAT = {{0, 0, 0}, {0, 0, 1}, {1, 0, 1}, {1, 0, 0}};

    @Test void highCrestMaskFollowsTheVisibleRimInsteadOfItsVerticalFootprint() {
        var box = new HullInteriorMap.Box(1, 3, 1, 6, 2048, 6);
        double[][] coveringRoom = {{-0.6, 6, -0.6}, {-0.6, 6, 0.6}, {0.6, 6, 0.6}, {0.6, 6, -0.6}};
        HullQuadClip clip = new HullQuadClip(); clip.reset();
        clip.subtractViewColumn(coveringRoom, box, -6, 12, -6);
        assertTrue(clip.isEmpty(), "An elevated foreground wave must not cover the room seen behind it");
    }

    @Test void highCrestOutsideTheVisibleRoomDoesNotOpenABlackGap() {
        var box = new HullInteriorMap.Box(1, 3, 1, 6, 2048, 6);
        double[][] besideRoom = {{4, 6, 4}, {4, 6, 5}, {5, 6, 5}, {5, 6, 4}};
        HullQuadClip clip = new HullQuadClip(); clip.reset();
        clip.subtractViewColumn(besideRoom, box, -6, 12, -6);
        assertTrue(clip.isFull(), "World footprint alone must not cut a crest projecting outside the ship");
    }

    @Test void viewProjectionPreservesEverythingBelowTheRimAndFallsBackForALowerCamera() {
        var box = new HullInteriorMap.Box(1, 3, 1, 6, 2048, 6);
        double[][] aperture = {{2, 2.5, 2}, {2, 2.5, 3}, {3, 2.5, 3}, {3, 2.5, 2}};
        HullQuadClip clip = new HullQuadClip(); clip.reset();
        clip.subtractViewColumn(aperture, box, -6, 12, -6);
        assertTrue(clip.isFull());
        double[][] crest = {{2, 6, 2}, {2, 6, 3}, {3, 6, 3}, {3, 6, 2}};
        clip.reset(); clip.subtractViewColumn(crest, box, 3, 2, 3);
        assertTrue(clip.isEmpty());
    }

    @Test void projectedNonplanarCrestsMatchCameraRaysAtEveryAngleAndLargeCoordinates() {
        for (double offset : new double[]{0, 30_000_000}) for (double cx : new double[]{-10, 10}) for (double cz : new double[]{-8, 8}) {
            var box = new HullInteriorMap.Box(offset - 3, 3, -3, offset + 3, 2048, 3);
            double[][] quad = {{offset - 12, 2, -12}, {offset - 12, 8, 12}, {offset + 12, 15, 12}, {offset + 12, 5, -12}};
            HullQuadClip clip = new HullQuadClip(); clip.reset();
            clip.subtractViewColumn(quad, box, offset + cx, 12, cz);
            for (int i = 0; i < 60; i++) for (int j = 0; j < 60; j++) {
                double u = (i + 0.37) / 60, v = (j + 0.61) / 60;
                double x = -12 + 24 * u, z = -12 + 24 * v;
                double y = u <= v ? 2 * (1 - v) + 8 * (v - u) + 15 * u : 2 * (1 - u) + 15 * v + 5 * (u - v);
                double t = 9 / (12 - y), baseX = cx + (x - cx) * t, baseZ = cz + (z - cz) * t;
                boolean removed = y >= 3 && y < 12 && baseX >= -3 && baseX < 3 && baseZ >= -3 && baseZ < 3;
                assertEquals(!removed, visible(clip, u, v), "View cut mismatch at " + u + ", " + v);
            }
        }
    }

    private static boolean visible(HullQuadClip clip, double u, double v) {
        for (int p = 0; p < clip.polygonCount(); p++) {
            boolean positive = false, negative = false;
            for (int i = 0; i < clip.vertexCount(p); i++) {
                int j = (i + 1) % clip.vertexCount(p);
                double cross = (clip.u(p, j) - clip.u(p, i)) * (v - clip.v(p, i)) - (clip.v(p, j) - clip.v(p, i)) * (u - clip.u(p, i));
                positive |= cross > 1e-7; negative |= cross < -1e-7;
            }
            if (!(positive && negative)) return true;
        }
        return false;
    }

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
