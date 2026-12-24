package com.toin.piratesableseas.surf;

/**
 * The surf of one 64 by 64 square, solved once per terrain change and read-only afterwards.
 * Water fields sit on block corners, so a mesh vertex reads them without interpolation.
 */
public final class SurfTile {
    public static final int SIZE = 64;
    public static final int N = SIZE + 1;
    /** Side of the squares that let the mesher skip water no crest is crossing. */
    public static final int BIN = 8;
    public static final int BINS = SIZE / BIN;

    public final int x, z;
    /** Seconds a crest still needs to reach the shoreline. Negative past it, NaN where there is no surf. */
    public final float[] time = new float[N * N];
    /** Blocks to the shoreline along the crest's path. */
    public final float[] distance = new float[N * N];
    public final float[] depth = new float[N * N];
    /** A wave of offshore height H breaks where H times this value passes 1. Never falls towards the beach. */
    public final float[] shoaling = new float[N * N];
    /** 0 in ponds, rivers and harbours, 1 on a coast with room for the swell to grow. */
    public final float[] energy = new float[N * N];
    /** Unit vector towards the beach. */
    public final float[] toX = new float[N * N];
    public final float[] toZ = new float[N * N];
    public final float[] binMin = new float[BINS * BINS];
    public final float[] binMax = new float[BINS * BINS];
    /** Smallest offshore height that breaks somewhere in the square. */
    public final float[] binBreak = new float[BINS * BINS];
    public boolean hasWaves;

    /** Cells within reach of the swash, and the last few blocks of water before them. */
    public int shoreCount;
    public int[] shoreCell = new int[0];
    /** Ground above the sea plane in blocks. On water, the still surface. */
    public float[] shoreTop = new float[0];
    public boolean[] shoreWater = new boolean[0];
    /** Height of the faces that rise from the cell towards -x, +x, -z and +z, for the water to climb. */
    public float[] shoreWall = new float[0];
    /** Four corners per cell in the order 00, 01, 11, 10: how far the swash has to run to reach them. */
    public float[] shoreRun = new float[0];
    public float[] shoreEnergy = new float[0];
    public float[] shoreToX = new float[0];
    public float[] shoreToZ = new float[0];

    /** Walls the sea hits head on: two corners per wall in tile blocks, the way out to sea, and the surf in front. */
    public int cliffCount;
    public float[] cliffEdge = new float[0];
    public float[] cliffOut = new float[0];
    public float[] cliffEnergy = new float[0];

    public SurfTile(int x, int z) {
        this.x = x;
        this.z = z;
    }

    public static int corner(int x, int z) {
        return x * N + z;
    }

    void bins() {
        hasWaves = false;
        for (int bx = 0; bx < BINS; bx++) for (int bz = 0; bz < BINS; bz++) {
            float lo = Float.POSITIVE_INFINITY, hi = Float.NEGATIVE_INFINITY, most = 0;
            for (int i = 0; i <= BIN; i++) for (int j = 0; j <= BIN; j++) {
                int c = corner(bx * BIN + i, bz * BIN + j);
                float t = time[c];
                if (!(t == t) || energy[c] <= 0) continue;
                lo = Math.min(lo, t);
                hi = Math.max(hi, t);
                most = Math.max(most, shoaling[c] * energy[c]);
            }
            binMin[bx * BINS + bz] = lo;
            binMax[bx * BINS + bz] = hi;
            binBreak[bx * BINS + bz] = most <= 0 ? Float.POSITIVE_INFINITY : 1 / most;
            hasWaves |= hi > 0;
        }
    }
}
