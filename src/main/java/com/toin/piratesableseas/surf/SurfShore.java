package com.toin.piratesableseas.surf;

/**
 * The strip of ground the swash runs over, as a mesh that never changes: the shader moves the water.
 * Coordinates are relative to the tile corner and to the sea plane.
 */
public final class SurfShore {
    /** TALL is a side that goes on above the mesh, so the water has to fade out before its end. */
    public static final int GROUND = 0, SIDE = 1, WATER = 2, TALL = 3;

    @FunctionalInterface public interface Sink {
        /**
         * One corner. The run is the distance the swash covers before it gets here, climbs included.
         * The side is the wall of the cell in the order of {@link SurfTile#shoreWall}, or -1 for the ground.
         */
        void vertex(int cell, int kind, int side, float x, float y, float z, float run, float u, float v);
    }

    private SurfShore() {}

    /** Corner of the tile under a vertex, or -1 where the surf fields end and the cell's own values have to do. */
    public static int corner(SurfTile tile, float x, float z) {
        int c = SurfTile.corner(Math.round(x), Math.round(z));
        return tile.energy[c] > 0 && tile.toX[c] * tile.toX[c] + tile.toZ[c] * tile.toZ[c] > 0.5f ? c : -1;
    }

    public static void build(SurfTile tile, Sink sink) {
        for (int i = 0; i < tile.shoreCount; i++) {
            int x = tile.shoreCell[i] / SurfTile.N, z = tile.shoreCell[i] % SurfTile.N;
            float y = tile.shoreTop[i];
            var run = tile.shoreRun;
            int kind = tile.shoreWater[i] ? WATER : GROUND;
            sink.vertex(i, kind, -1, x, y, z, run[i * 4], 0, 0);
            sink.vertex(i, kind, -1, x, y, z + 1, run[i * 4 + 1], 0, 1);
            sink.vertex(i, kind, -1, x + 1, y, z + 1, run[i * 4 + 2], 1, 1);
            sink.vertex(i, kind, -1, x + 1, y, z, run[i * 4 + 3], 1, 0);
            for (int side = 0; side < 4; side++) {
                float rise = tile.shoreWall[i * 4 + side];
                if (rise < 0.06f) continue;
                // Walls sit on the far edge of the cell and face back into it.
                int a = side == 0 ? 0 : side == 1 ? 2 : side == 2 ? 3 : 1;
                int b = side == 0 ? 1 : side == 1 ? 3 : side == 2 ? 0 : 2;
                float ax = x + (a >= 2 ? 1 : 0), az = z + (a == 1 || a == 2 ? 1 : 0);
                float bx = x + (b >= 2 ? 1 : 0), bz = z + (b == 1 || b == 2 ? 1 : 0);
                int kindOfSide = rise > 1.4f ? TALL : SIDE;
                float climb = (float) SurfMath.CLIMB * rise;
                sink.vertex(i, kindOfSide, side, ax, y, az, run[i * 4 + a], 0, 1);
                sink.vertex(i, kindOfSide, side, bx, y, bz, run[i * 4 + b], 1, 1);
                sink.vertex(i, kindOfSide, side, bx, y + rise, bz, run[i * 4 + b] + climb, 1, 1 - Math.min(1, rise));
                sink.vertex(i, kindOfSide, side, ax, y + rise, az, run[i * 4 + a] + climb, 0, 1 - Math.min(1, rise));
            }
        }
    }
}
