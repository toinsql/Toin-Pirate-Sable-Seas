package com.toin.piratesableseas.client;

import java.util.function.IntBinaryOperator;

/** The ocean tint lattice, with the rendered part prefetched on each refresh. */
final class BiomeWaterColorGrid {
    private static final int STEP = 8;
    private static final int HALF_WIDTH = 512;
    private static final int CENTER = HALF_WIDTH / STEP;
    private static final int STEPS = CENTER * 2;
    private static final int COUNT = STEPS + 1;
    private static final int SNAP_MARGIN = 16;

    private final int[] colors = new int[COUNT * COUNT];
    private final IntBinaryOperator source;
    private int minCell, maxCell = STEPS;
    private int originX, originZ;

    BiomeWaterColorGrid(IntBinaryOperator source) {
        this.source = source;
    }

    void refresh(int centerX, int centerZ, int drawRadius) {
        originX = centerX - HALF_WIDTH;
        originZ = centerZ - HALF_WIDTH;
        // The camera can cross one snap boundary before moving far enough to refresh.
        // The outermost interpolated color also accesses the next lattice point.
        int span = Math.min(CENTER, (drawRadius + SNAP_MARGIN + STEP - 1) / STEP + 1);
        minCell = CENTER - span;
        maxCell = CENTER + span;
        for (int i = minCell; i <= maxCell; i++) {
            int x = originX + i * STEP;
            int row = i * COUNT;
            for (int j = minCell; j <= maxCell; j++) {
                colors[row + j] = source.applyAsInt(x, originZ + j * STEP);
            }
        }
    }

    int sample(float worldX, float worldZ) {
        float cellX = (worldX - originX) / (float) STEP;
        float cellZ = (worldZ - originZ) / (float) STEP;
        int i = (int) Math.floor(cellX);
        int j = (int) Math.floor(cellZ);
        float tx = cellX - i;
        float tz = cellZ - j;
        if (i < 0) {
            i = 0;
            tx = 0;
        } else if (i >= STEPS) {
            i = STEPS - 1;
            tx = 1;
        }
        if (j < 0) {
            j = 0;
            tz = 0;
        } else if (j >= STEPS) {
            j = STEPS - 1;
            tz = 1;
        }

        int c00, c01, c10, c11;
        if (i >= minCell && j >= minCell && i < maxCell && j < maxCell) {
            int row = i * COUNT + j;
            c00 = colors[row];
            c01 = colors[row + 1];
            c10 = colors[row + COUNT];
            c11 = colors[row + COUNT + 1];
        } else {
            c00 = colorAt(i, j);
            c01 = colorAt(i, j + 1);
            c10 = colorAt(i + 1, j);
            c11 = colorAt(i + 1, j + 1);
        }
        return WaterColorBlend.lerpRgb(WaterColorBlend.lerpRgb(c00, c01, tz),
                WaterColorBlend.lerpRgb(c10, c11, tz), tx);
    }

    private int colorAt(int i, int j) {
        if (i >= minCell && i <= maxCell && j >= minCell && j <= maxCell) return colors[i * COUNT + j];
        return source.applyAsInt(originX + i * STEP, originZ + j * STEP);
    }
}
