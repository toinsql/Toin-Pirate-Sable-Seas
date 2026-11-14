package com.toin.piratesableseas.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FoamSurfaceNormalsTest {
    @Test void planesRetainTheirNormalAtCornersClippedPositionsAndDifferentLods() {
        for (int step : new int[]{1, 4, 16}) {
            float[] heights = new float[25], out = new float[3];
            for (int i = 0; i < 5; i++) for (int j = 0; j < 5; j++) heights[i * 5 + j] = 63 + i * step * 0.5f - j * step * 0.25f;
            var normals = new FoamSurfaceNormals(25);
            normals.update(heights, 5, -100, 30, step);
            for (double u : new double[]{0, 0.25, 1, 2.9, 4}) for (double v : new double[]{0, 0.6, 3, 4}) {
                normals.sample(-100 + u * step, 30 + v * step, out);
                double length = Math.sqrt(1.3125);
                assertArrayEquals(new float[]{(float) (-0.5 / length), (float) (1 / length), (float) (0.25 / length)}, out, 1e-6f);
            }
        }
    }

    @Test void curvedSurfaceLightingIsContinuousAcrossQuadEdges() {
        float[] heights = new float[25], a = new float[3], b = new float[3];
        for (int i = 0; i < 5; i++) for (int j = 0; j < 5; j++) heights[i * 5 + j] = i * i * 0.2f + j * j * 0.1f;
        var normals = new FoamSurfaceNormals(25);
        normals.update(heights, 5, 0, 0, 1);
        normals.sample(2 - 1e-6, 1.4, a);
        normals.sample(2 + 1e-6, 1.4, b);
        assertArrayEquals(a, b, 1e-5f);
        assertTrue(a[0] < 0 && a[2] < 0 && a[1] > 0);
        assertEquals(1, a[0] * a[0] + a[1] * a[1] + a[2] * a[2], 1e-6);
    }

    @Test void flatWaterAndGridRecenterDoNotIntroduceTilt() {
        var normals = new FoamSurfaceNormals(4);
        float[] out = new float[3];
        normals.update(new float[]{63, 63, 63, 63}, 2, -16, -32, 16);
        normals.sample(-100, 100, out);
        assertArrayEquals(new float[]{0, 1, 0}, out, 1e-6f);
        normals.update(new float[]{72, 72, 72, 72}, 2, 1000, 2000, 4);
        normals.sample(1002, 2001, out);
        assertArrayEquals(new float[]{0, 1, 0}, out, 1e-6f);
    }
}
