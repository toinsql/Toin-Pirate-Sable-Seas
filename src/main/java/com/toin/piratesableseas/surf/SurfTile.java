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
    /** Share of the offshore height a wave has here: the energy, fading out where the beach is not felt yet. */
    public final float[] swell = new float[N * N];
    /** How much taller the water depth makes it. */
    public final float[] growth = new float[N * N];
    /** Blocks per second of a crest here. */
    public final float[] speed = new float[N * N];
    /** Density of the thin lines of old foam that show the water moving. */
    public final float[] lines = new float[N * N];
    /** Unit vector towards the beach. */
    public final float[] toX = new float[N * N];
    public final float[] toZ = new float[N * N];
    public final float[] binMin = new float[BINS * BINS];
    public final float[] binMax = new float[BINS * BINS];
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

    /** What the mesher would otherwise work out again for every frame. */
    void finish() {
        for (int cx = 0; cx < N; cx++) for (int cz = 0; cz < N; cz++) {
            int c = corner(cx, cz), wx = x + cx, wz = z + cz;
            swell[c] = energy[c] * (float) (1 - SurfMath.smooth(SurfMath.GROWN, SurfMath.FEEL, distance[c]));
            growth[c] = (float) SurfMath.growth(depth[c]);
            speed[c] = (float) SurfMath.speed(depth[c]);
            double place = Math.sin(wx * 0.061 + wz * 0.023 + 1) + Math.sin(wz * 0.071 - wx * 0.031 + 4) + Math.sin((wx + wz) * 0.027);
            lines[c] = 0.17f * swell[c] * (float) SurfMath.smooth(-0.5, 1.6, place);
        }
        bins();
    }

    private void bins() {
        hasWaves = false;
        for (int bx = 0; bx < BINS; bx++) for (int bz = 0; bz < BINS; bz++) {
            float lo = Float.POSITIVE_INFINITY, hi = Float.NEGATIVE_INFINITY;
            for (int i = 0; i <= BIN; i++) for (int j = 0; j <= BIN; j++) {
                int c = corner(bx * BIN + i, bz * BIN + j);
                float t = time[c];
                if (!(t == t) || energy[c] <= 0) continue;
                lo = Math.min(lo, t);
                hi = Math.max(hi, t);
            }
            binMin[bx * BINS + bz] = lo;
            binMax[bx * BINS + bz] = hi;
            hasWaves |= hi > 0;
        }
    }
}
