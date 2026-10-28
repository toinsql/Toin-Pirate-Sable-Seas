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

    @Test
    @DisplayName("South border seam interpolation matches coarse edge across all sub-steps")
    void testSouthBorderSeamStitch() {
        int radius0 = 16;
        int radius1 = 48;
        int count0 = (radius0 * 2) + 1;
        int steps0 = radius0 * 2;
        int count1 = (radius1 * 2 / 4) + 1;

        int segs0 = steps0 / 4;
        int i1Min = (radius1 - radius0) / 4;
        int j1Max = (radius1 + radius0) / 4;

        float[] vertY0 = new float[count0 * count0];
        float[] vertY1 = new float[count1 * count1];

        // Assign different wave heights along Ring 1's south boundary (j = j1Max)
        for (int k = 0; k <= segs0; k++) {
            int i1 = i1Min + k;
            vertY1[i1 * count1 + j1Max] = 60.0f + k * 2.5f;
        }

        // Simulate South border stitching in OceanRenderer
        for (int k = 0; k < segs0; k++) {
            int i0Start = k * 4;
            int i1A = i1Min + k;
            int i1B = i1Min + k + 1;

            int idx1RightA = i1A * count1 + j1Max;
            int idx1RightB = i1B * count1 + j1Max;

            float yRightA = vertY1[idx1RightA];
            float yRightB = vertY1[idx1RightB];

            vertY0[i0Start * count0 + steps0] = yRightA;
            for (int d = 1; d < 4; d++) {
                float t = d * 0.25f;
                vertY0[(i0Start + d) * count0 + steps0] = (1.0f - t) * yRightA + t * yRightB;
            }
        }

        // Verify that every single vertex along the South border matches the linear coarse edge
        for (int k = 0; k < segs0; k++) {
            int i0Start = k * 4;
            int i1A = i1Min + k;
            int i1B = i1Min + k + 1;
            float yA = vertY1[i1A * count1 + j1Max];
            float yB = vertY1[i1B * count1 + j1Max];

            for (int d = 0; d < 4; d++) {
                float t = d * 0.25f;
                float expected = (1.0f - t) * yA + t * yB;
                float actual = vertY0[(i0Start + d) * count0 + steps0];
                assertEquals(expected, actual, 1e-5f, "Mismatch at segment " + k + " sub-step " + d);
            }
        }
    }

    @Test
    @DisplayName("computeFresnelAlpha scales smoothly from overhead to grazing")
    void testFresnelAlpha() {
        // Overhead view: player directly above water (dx=0, dz=0, dy=10)
        float overheadAlpha = OceanMeshMath.computeFresnelAlpha(100.0, 100.0, 63.0f, 100.0, 73.0, 100.0);
        assertEquals(OceanMeshMath.WATER_MIN_OPACITY, overheadAlpha, 0.02f);

        // Grazing angle: player far horizontally (dx=200, dz=0, dy=2)
        float grazingAlpha = OceanMeshMath.computeFresnelAlpha(300.0, 100.0, 63.0f, 100.0, 65.0, 100.0);
        assertEquals(OceanMeshMath.WATER_MAX_OPACITY, grazingAlpha, 0.02f);

        // Monotonicity: alpha increases with horizontal distance
        float prev = 0.0f;
        for (double dist = 0.0; dist <= 200.0; dist += 20.0) {
            float a = OceanMeshMath.computeFresnelAlpha(100.0 + dist, 100.0, 63.0f, 100.0, 65.0, 100.0);
            assertTrue(a >= prev, "Alpha should be monotonically increasing with distance");
            assertTrue(a >= OceanMeshMath.WATER_MIN_OPACITY && a <= OceanMeshMath.WATER_MAX_OPACITY,
                    "Alpha must stay within [" + OceanMeshMath.WATER_MIN_OPACITY + ", " + OceanMeshMath.WATER_MAX_OPACITY + "]");
            prev = a;
        }
    }

    @Test
    @DisplayName("balanceWaterColor preserves foam white and lifts dark channels at grazing angles")
    void testBalanceWaterColor() {
        // Foam white (1.0) is preserved untouched
        assertEquals(1.0f, OceanMeshMath.balanceWaterColor(1.0f, 0.20f, 0.45f, 0.8f), 1e-5f);

        // Overhead view (fresnel = 0): returns original value if above floor
        float originalR = 0.247f;
        assertEquals(originalR, OceanMeshMath.balanceWaterColor(originalR, 0.20f, 0.45f, 0.0f), 1e-5f);

        // Floor clamping: very dark value is lifted to minFloor
        float veryDarkR = 0.05f;
        assertEquals(0.20f, OceanMeshMath.balanceWaterColor(veryDarkR, 0.20f, 0.45f, 0.0f), 1e-5f);

        // Grazing view (fresnel = 1.0): channel is lifted towards skyTarget
        float grazingR = OceanMeshMath.balanceWaterColor(originalR, 0.20f, 0.45f, 1.0f);
        assertTrue(grazingR > originalR, "Grazing angle should lift red channel to prevent crushing to dark navy");
        assertTrue(grazingR <= 0.45f, "Lifted channel should not overshoot sky target");
    }
}
