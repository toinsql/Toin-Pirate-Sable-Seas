package com.toin.piratesableseas.surf;

/** What the surf needs to know about a square of columns. Indices run x first, then z. */
public final class SurfTerrain {
    /** Deepest water that still shapes a wave. */
    public static final int MAX_DEPTH = 15;
    public static final byte UNLOADED = -1;
    /** Dry columns no swash can stand on: walls, pits and roofs. */
    public static final byte BLOCKED = 127;
    /** Ground heights are kept in sixteenths of a block above the sea plane. */
    public static final int UNITS = 16;

    public final int size;
    /** Water blocks below the sea plane, 0 on dry columns, {@link #UNLOADED} without a chunk. */
    public final byte[] depth;
    /** Top of the dry ground above the sea plane, or {@link #BLOCKED}. */
    public final byte[] top;
    public final boolean[] ocean;

    public SurfTerrain(int size) {
        this.size = size;
        depth = new byte[size * size];
        top = new byte[size * size];
        ocean = new boolean[size * size];
    }

    public int index(int x, int z) {
        return x * size + z;
    }
}
