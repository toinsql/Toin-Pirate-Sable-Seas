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
    public final float[] time;
    /** Blocks to the shoreline along the crest's path. */
    public final float[] distance;
    public final float[] depth;
    /** A wave of offshore height H breaks where H times this value passes 1. Never falls towards the beach. */
    public final float[] shoaling;
    /** Offshore heights that the breaking of a wave is solved for, each a quarter taller than the one before. */
    static final int LEVELS = 12;
    private static final double LOWEST = 0.3, OCTAVE = Math.log(1.25);
    private static final double SOONEST = -1.2, LATEST = 2.0, STEP = (LATEST - SOONEST) / 255;
    /** For each corner and level: seconds since the crest that is here broke, or left until it does if negative. */
    byte[] fell = new byte[0];
    /** For each corner and level: how much of the broken wave is left. Over deeper water it calms down and stands up again. */
    byte[] kept = new byte[0];
    /** 0 in ponds, rivers and harbours, 1 on a coast with room for the swell to grow. */
    public final float[] energy;
    /** Share of the offshore height a wave has here: the energy, fading out where the beach is not felt yet. */
    public final float[] swell;
    /** The offshore height times this moves the water back and forth. It is felt well before the wave shows. */
    public final float[] pull;
    /** Blocks per second of a crest here. */
    public final float[] speed;
    /** Density of the thin lines of old foam that show the water moving. */
    public final float[] lines;
    /** Unit vector towards the beach. */
    public final float[] toX;
    public final float[] toZ;
    public final float[] binMin;
    public final float[] binMax;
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

    /** Position in the lists above of each column of the tile plus one, 0 where the swash never comes. */
    short[] shoreAt = new short[0];
    /** Free for the owner: when somebody last asked for it. */
    int used;

    public SurfTile(int x, int z) {
        this(x, z, N * N, BINS * BINS);
    }

    private SurfTile(int x, int z, int corners, int bins) {
        this.x = x;
        this.z = z;
        time = new float[corners];
        distance = new float[corners];
        depth = new float[corners];
        shoaling = new float[corners];
        energy = new float[corners];
        swell = new float[corners];
        pull = new float[corners];
        speed = new float[corners];
        lines = new float[corners];
        toX = new float[corners];
        toZ = new float[corners];
        binMin = new float[bins];
        binMax = new float[bins];
    }

    /** A square without surf, in next to no memory. */
    static SurfTile still(int x, int z) {
        return new SurfTile(x, z, 0, 0);
    }

    public static int corner(int x, int z) {
        return x * N + z;
    }

    static double height(int level) {
        return LOWEST * Math.exp(level * OCTAVE);
    }

    private static final int RUNGS = 512;
    private static final float[] RUNG = new float[4 * RUNGS + 1];
    static {
        for (int i = 0; i < RUNG.length; i++)
            RUNG[i] = (float) Math.clamp(Math.log(Math.max(i, 1) / (double) RUNGS / LOWEST) / OCTAVE, 0, LEVELS - 1.001);
    }

    /** Position between the levels of a wave of this offshore height, from a table because every vertex asks. */
    static double level(double height) {
        return RUNG[(int) (Math.clamp(height, 0, 4) * RUNGS)];
    }

    /** Whether this column is ground the swash can reach. The waves themselves end before it. */
    boolean dry(int x, int z) {
        int i = shoreAt.length == 0 ? 0 : shoreAt[(x - this.x) * SIZE + z - this.z];
        return i > 0 && !shoreWater[i - 1];
    }

    void breaking(int c, int level, double seconds, double left) {
        fell[c * LEVELS + level] = (byte) (Math.round((Math.clamp(seconds, SOONEST, LATEST) - SOONEST) / STEP) - 128);
        kept[c * LEVELS + level] = (byte) (Math.round(Math.clamp(left, 0.0, 1.0) * 255) - 128);
    }

    double fell(int c, double level) {
        return SOONEST + STEP * between(fell, c, level);
    }

    double kept(int c, double level) {
        return between(kept, c, level) / 255;
    }

    private static double between(byte[] v, int c, double level) {
        int l = (int) level, i = c * LEVELS + l;
        return 128 + v[i] + (v[i + 1] - v[i]) * (level - l);
    }

    /** What the mesher would otherwise work out again for every frame. */
    void finish() {
        for (int cx = 0; cx < N; cx++) for (int cz = 0; cz < N; cz++) {
            int c = corner(cx, cz), wx = x + cx, wz = z + cz;
            swell[c] = energy[c] * (float) (1 - SurfMath.smooth(SurfMath.GROWN, SurfMath.FEEL, distance[c]));
            pull[c] = (float) SurfMath.pull(swell[c], depth[c]);
            speed[c] = (float) SurfMath.speed(depth[c]);
            double place = Math.sin(wx * 0.061 + wz * 0.023 + 1) + Math.sin(wz * 0.071 - wx * 0.031 + 4) + Math.sin((wx + wz) * 0.027);
            lines[c] = 0.17f * swell[c] * (float) SurfMath.smooth(-0.5, 1.6, place);
        }
        bins();
        shoreAt = new short[shoreCount == 0 ? 0 : SIZE * SIZE];
        for (int i = 0; i < shoreCount; i++) shoreAt[shoreCell[i] / N * SIZE + shoreCell[i] % N] = (short) (i + 1);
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
