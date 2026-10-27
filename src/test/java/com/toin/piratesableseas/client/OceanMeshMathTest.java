package com.toin.piratesableseas.client;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OceanMeshMathTest {

    @Test
    @DisplayName("sampleFaceHeight returns exact corner heights")
    void testCornerHeights() {
        int steps = 4;
        int count = steps + 1;
        int step = 4;
        int minX = 0;
        int minZ = 0;
        float[] buffer = new float[count * count];

        // Assign distinct heights to a 4x4m cell at (x0=4, z0=8) -> i=1, j=2
        int i = 1;
        int j = 2;
        float y00 = 63.5f;
        float y01 = 64.2f;
        float y10 = 62.8f;
        float y11 = 65.0f;

        buffer[i * count + j] = y00;
        buffer[i * count + (j + 1)] = y01;
        buffer[(i + 1) * count + j] = y10;
        buffer[(i + 1) * count + (j + 1)] = y11;

        double wx0 = minX + i * step;      // 4.0
        double wz0 = minZ + j * step;      // 8.0
        double wx1 = minX + (i + 1) * step; // 8.0
        double wz1 = minZ + (j + 1) * step; // 12.0

        assertEquals(y00, OceanMeshMath.sampleFaceHeight(buffer, wx0, wz0, minX, minZ, step, steps, count), 1e-5f);
        assertEquals(y01, OceanMeshMath.sampleFaceHeight(buffer, wx0, wz1, minX, minZ, step, steps, count), 1e-5f);
        assertEquals(y10, OceanMeshMath.sampleFaceHeight(buffer, wx1, wz0, minX, minZ, step, steps, count), 1e-5f);
        assertEquals(y11, OceanMeshMath.sampleFaceHeight(buffer, wx1, wz1, minX, minZ, step, steps, count), 1e-5f);
    }

    @Test
    @DisplayName("sampleFaceHeight is continuous across the triangle diagonal u = v")
    void testDiagonalContinuity() {
        int steps = 2;
        int count = steps + 1;
        int step = 4;
        float[] buffer = new float[count * count];

        buffer[0 * count + 0] = 60.0f;
        buffer[0 * count + 1] = 64.0f;
        buffer[1 * count + 0] = 62.0f;
        buffer[1 * count + 1] = 68.0f;

        // Along the diagonal u = v: wx = t * 4, wz = t * 4
        for (double t = 0.0; t <= 1.0; t += 0.1) {
            double wx = t * 4.0;
            double wz = t * 4.0;
            float height = OceanMeshMath.sampleFaceHeight(buffer, wx, wz, 0, 0, step, steps, count);
            float expected = (float) (60.0 + t * (68.0 - 60.0));
            assertEquals(expected, height, 1e-4f, "Failed at t=" + t);
        }
    }

    @Test
    @DisplayName("sampleFaceHeight is linear along all 4 cell edges")
    void testEdgeLinearity() {
        int steps = 2;
        int count = steps + 1;
        int step = 4;
        float[] buffer = new float[count * count];

        buffer[0 * count + 0] = 10.0f; // V00
        buffer[0 * count + 1] = 20.0f; // V01
        buffer[1 * count + 0] = 30.0f; // V10
        buffer[1 * count + 1] = 50.0f; // V11

        // Edge u = 0 (West edge: wx = 0, wz = 0..4)
        for (int d = 1; d < 4; d++) {
            float h = OceanMeshMath.sampleFaceHeight(buffer, 0.0, (double) d, 0, 0, step, steps, count);
            float expected = 10.0f + (d / 4.0f) * 10.0f;
            assertEquals(expected, h, 1e-4f);
        }

        // Edge u = 1 (East edge: wx = 4, wz = 0..4)
        for (int d = 1; d < 4; d++) {
            float h = OceanMeshMath.sampleFaceHeight(buffer, 4.0, (double) d, 0, 0, step, steps, count);
            float expected = 30.0f + (d / 4.0f) * 20.0f;
            assertEquals(expected, h, 1e-4f);
        }

        // Edge v = 0 (North edge: wz = 0, wx = 0..4)
        for (int d = 1; d < 4; d++) {
            float h = OceanMeshMath.sampleFaceHeight(buffer, (double) d, 0.0, 0, 0, step, steps, count);
            float expected = 10.0f + (d / 4.0f) * 20.0f;
            assertEquals(expected, h, 1e-4f);
        }

        // Edge v = 1 (South edge: wz = 4, wx = 0..4)
        for (int d = 1; d < 4; d++) {
            float h = OceanMeshMath.sampleFaceHeight(buffer, (double) d, 4.0, 0, 0, step, steps, count);
            float expected = 20.0f + (d / 4.0f) * 30.0f;
            assertEquals(expected, h, 1e-4f);
        }
    }

    @Test
    @DisplayName("morphToFace smoothly connects fine height to face height")
    void testMorphToFace() {
        float fineY = 68.0f;
        float faceY = 62.0f;
        double blendStart = 12.0;
        double blendWidth = 12.0;

        // Inside full quality zone: returns fineY
        assertEquals(fineY, OceanMeshMath.morphToFace(fineY, faceY, 0.0, blendStart, blendWidth), 1e-5f);
        assertEquals(fineY, OceanMeshMath.morphToFace(fineY, faceY, 12.0, blendStart, blendWidth), 1e-5f);

        // At outer boundary: returns faceY
        assertEquals(faceY, OceanMeshMath.morphToFace(fineY, faceY, 24.0, blendStart, blendWidth), 1e-5f);
        assertEquals(faceY, OceanMeshMath.morphToFace(fineY, faceY, 30.0, blendStart, blendWidth), 1e-5f);

        // Inside transition zone: monotonic blend
        float mid = OceanMeshMath.morphToFace(fineY, faceY, 18.0, blendStart, blendWidth);
        assertEquals(65.0f, mid, 1e-4f); // Hermite smoothstep at midpoint is exactly 0.5
        assertTrue(mid < fineY && mid > faceY);
    }
}
