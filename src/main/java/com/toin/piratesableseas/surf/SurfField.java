package com.toin.piratesableseas.surf;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

/** The solved tiles around a viewer. Looked up by one thread at a time. */
public final class SurfField {
    private final Long2ObjectOpenHashMap<SurfTile> tiles = new Long2ObjectOpenHashMap<>();
    private SurfTile last;

    public static long key(int tileX, int tileZ) {
        return (long) tileX << 32 | tileZ & 0xFFFFFFFFL;
    }

    public Long2ObjectOpenHashMap<SurfTile> tiles() {
        return tiles;
    }

    public void put(SurfTile tile) {
        tiles.put(key(Math.floorDiv(tile.x, SurfTile.SIZE), Math.floorDiv(tile.z, SurfTile.SIZE)), tile);
        last = null;
    }

    public void remove(SurfTile tile) {
        tiles.remove(key(Math.floorDiv(tile.x, SurfTile.SIZE), Math.floorDiv(tile.z, SurfTile.SIZE)), tile);
        last = null;
    }

    public void clear() {
        tiles.clear();
        last = null;
    }

    public SurfTile at(int x, int z) {
        var tile = last;
        if (tile != null && x >= tile.x && z >= tile.z && x < tile.x + SurfTile.SIZE && z < tile.z + SurfTile.SIZE) return tile;
        tile = tiles.get(key(x >> 6, z >> 6));
        if (tile != null) last = tile;
        return tile;
    }

    /** Fields at a point: time, shoaling. False where no surf is solved. */
    boolean probe(double x, double z, double[] out) {
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        var tile = at(ix, iz);
        if (tile == null) return false;
        double fx = x - ix, fz = z - iz;
        int c = SurfTile.corner(ix - tile.x, iz - tile.z);
        double a = (1 - fx) * (1 - fz), b = (1 - fx) * fz, d = fx * (1 - fz), e = fx * fz;
        out[0] = a * tile.time[c] + b * tile.time[c + 1] + d * tile.time[c + SurfTile.N] + e * tile.time[c + SurfTile.N + 1];
        out[1] = a * tile.shoaling[c] + b * tile.shoaling[c + 1] + d * tile.shoaling[c + SurfTile.N] + e * tile.shoaling[c + SurfTile.N + 1];
        return out[0] == out[0];
    }
}
