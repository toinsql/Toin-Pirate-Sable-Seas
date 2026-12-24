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
}
