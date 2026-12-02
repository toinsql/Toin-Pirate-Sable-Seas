package com.toin.piratesableseas.ocean;

import java.util.Arrays;

/** Candidate shores for a chunk and its search margin, filled in increasing Z then X order. */
final class CoastalShoreCandidates {
    private static final int RADIUS = CoastalWaveMath.SEARCH_RADIUS;
    private static final int SIDE = 16 + 2 * RADIUS;
    private static final int DISTANCE_LIMIT = 4 * RADIUS * RADIUS;
    private static final int SPARSE_LIMIT = 64;

    private final int[] xs = new int[SIDE * SIDE];
    private final int[] zs = new int[xs.length];
    private final int[] types = new int[xs.length];
    private final int[] rowZ = new int[SIDE];
    private final int[] rowStart = new int[SIDE + 1];
    private int count;
    private int rows;
    private int nearest;
    private int distance;
    private boolean ambiguous;

    void clear() {
        count = 0;
        rows = 0;
    }

    void add(int x, int z, int type) {
        if (rows == 0 || rowZ[rows - 1] != z) {
            rowStart[rows] = count;
            rowZ[rows++] = z;
        }
        xs[count] = x;
        zs[count] = z;
        types[count++] = type;
        rowStart[rows] = count;
    }

    boolean find(int x, int z) {
        nearest = -1;
        distance = DISTANCE_LIMIT;
        ambiguous = false;
        if (count < SPARSE_LIMIT) {
            for (int i = 0; i < count; i++) {
                consider(i, CoastalWaveMath.squaredHalfBlockDistance(x, z, xs[i], zs[i]));
            }
            return nearest >= 0;
        }

        int above = Arrays.binarySearch(rowZ, 0, rows, z);
        if (above < 0) above = -above - 1;
        int below = above - 1;
        while (above < rows || below >= 0) {
            int aboveDistance = above < rows ? CoastalWaveMath.squaredHalfBlockOffset(z, rowZ[above]) : Integer.MAX_VALUE;
            int belowDistance = below >= 0 ? CoastalWaveMath.squaredHalfBlockOffset(z, rowZ[below]) : Integer.MAX_VALUE;
            int row;
            int zDistance;
            if (belowDistance <= aboveDistance) {
                row = below--;
                zDistance = belowDistance;
            } else {
                row = above++;
                zDistance = aboveDistance;
            }
            if (zDistance > distance) break;

            // Only the adjacent candidates can be closest on this row.
            int start = rowStart[row];
            int end = rowStart[row + 1];
            int column = Arrays.binarySearch(xs, start, end, x);
            if (column >= 0) {
                consider(column, zDistance);
            } else {
                int insertion = -column - 1;
                if (insertion > start) {
                    consider(insertion - 1, zDistance + CoastalWaveMath.squaredHalfBlockOffset(x, xs[insertion - 1]));
                }
                if (insertion < end) {
                    consider(insertion, zDistance + CoastalWaveMath.squaredHalfBlockOffset(x, xs[insertion]));
                }
            }
        }
        return nearest >= 0;
    }

    private void consider(int candidate, int squared) {
        if (squared < distance) {
            nearest = candidate;
            distance = squared;
            ambiguous = false;
        } else if (squared == distance && nearest >= 0) {
            ambiguous |= types[candidate] != types[nearest];
            // The original row order selects which tied shore supplies the water path.
            nearest = Math.min(nearest, candidate);
        }
    }

    int x() { return xs[nearest]; }
    int z() { return zs[nearest]; }
    int type() { return types[nearest]; }
    boolean ambiguous() { return ambiguous; }
}
