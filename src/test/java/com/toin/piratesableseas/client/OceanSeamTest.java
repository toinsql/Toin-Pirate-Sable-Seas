package com.toin.piratesableseas.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OceanSeamTest {
    @Test
    void matchesAllFourCoarseEdgesButPreservesLocalLightingAndInterior() {
        for (int count : new int[] {9, 33, 49, 65, 97}) {
            int outerCount = 33;
            OceanSeam fine = grid(count), coarse = grid(outerCount);
            for (int i = 0; i < outerCount * outerCount; i++) {
                coarse.height()[i] = i;
                coarse.foam()[i] = i + 1;
                coarse.storm()[i] = i + 2;
                coarse.whitecaps()[i] = i + 3;
                coarse.alpha()[i] = i + 4;
                coarse.light()[i] = i + 5;
                coarse.setColor(i, ((i / outerCount) << 16) | ((i % outerCount) << 8) | 255);
            }
            fine.seal(count, coarse, outerCount, true);
            for (int row = 0; row < count; row++) {
                for (int col = 0; col < count; col++) {
                    int i = row * count + col;
                    boolean edge = row == 0 || col == 0 || row == count - 1 || col == count - 1;
                    float x = (outerCount - 1) / 2f + (row - count / 2) / 4f;
                    float z = (outerCount - 1) / 2f + (col - count / 2) / 4f;
                    float value = x * outerCount + z;
                    assertEquals(edge ? x / 255f : 0, fine.red()[i], 1e-6f);
                    assertEquals(edge ? z / 255f : 0, fine.green()[i], 1e-6f);
                    assertEquals(edge ? 1 : 0, fine.blue()[i]);
                    assertEquals(edge ? value : 0, fine.height()[i]);
                    assertEquals(edge ? value + 1 : 0, fine.foam()[i]);
                    assertEquals(edge ? value + 2 : 0, fine.storm()[i]);
                    assertEquals(edge ? value + 3 : 0, fine.whitecaps()[i]);
                    assertEquals(edge ? value + 4 : 0, fine.alpha()[i]);
                    assertEquals(edge && row % 4 == 0 && col % 4 == 0 ? (int) value + 5 : 0, fine.light()[i]);
                }
            }
        }
    }

    @Test
    void untexturedNearEdgeKeepsBakedFoamColor() {
        OceanSeam near = grid(9);
        near.setColor(1, 0xFFFFFF);
        near.seal(9, grid(9), 9, false);
        assertEquals(1f, near.red()[1]);
        assertEquals(1f, near.green()[1]);
        assertEquals(1f, near.blue()[1]);
    }

    private static OceanSeam grid(int width) {
        int n = width * width;
        return new OceanSeam(new float[n], new float[n], new float[n], new float[n], new float[n], new int[n],
                new float[n], new float[n], new float[n]);
    }
}
