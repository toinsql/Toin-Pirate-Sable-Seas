package com.toin.piratesableseas.flood;

import java.util.HashMap;
import java.util.Map;

/** Sparse bucket-sized puddles, including plot cells outside classified compartments. */
public final class SurfaceFloodGrid {
    public static final int LIMIT = 4096;
    public record Cell(int x, int y, int z) { public Cell offset(int x, int y, int z) { return new Cell(this.x + x, this.y + y, this.z + z); } }
    public interface Terrain { boolean loaded(Cell cell); boolean solid(Cell cell); boolean water(Cell cell); }
    private final Map<Cell, Float> cells = new HashMap<>();
    public Map<Cell, Float> cells() { return java.util.Collections.unmodifiableMap(cells); }
    public float get(Cell cell) { return cells.getOrDefault(cell, 0f); }
    public float add(Cell cell, float amount) {
        if (!Float.isFinite(amount) || amount < 0) throw new IllegalArgumentException("Invalid water");
        if (!cells.containsKey(cell) && cells.size() >= LIMIT) return 0;
        float accepted = Math.min(amount, 1 - get(cell));
        if (accepted > 0) cells.put(cell, get(cell) + accepted);
        return accepted;
    }
    public float drain(Cell cell, float amount) {
        float removed = Math.min(Math.max(0, amount), get(cell)), left = get(cell) - removed;
        if (left <= 0) cells.remove(cell); else cells.put(cell, left);
        return removed;
    }
    public float total() { float sum = 0; for (float v : cells.values()) sum += v; return sum; }
    public void step(Terrain terrain) {
        var sorted = new java.util.ArrayList<>(cells.keySet());
        sorted.sort(java.util.Comparator.comparingInt(Cell::y).thenComparingInt(Cell::x).thenComparingInt(Cell::z));
        for (Cell c : sorted) {
            if (!terrain.loaded(c)) continue;
            if (terrain.water(c) || terrain.solid(c)) { cells.remove(c); continue; }
            Cell below = c.offset(0, -1, 0);
            if (!terrain.loaded(below)) continue;
            if (!terrain.solid(below)) {
                if (terrain.water(below)) cells.remove(c);
                else drain(c, add(below, Math.min(get(c), 0.5f)));
            }
        }
        Map<Cell, Float> delta = new HashMap<>();
        for (Cell c : sorted) {
            float available = get(c); if (available <= 0 || !terrain.loaded(c)) continue;
            Cell below = c.offset(0, -1, 0);
            if (!terrain.loaded(below) || (!terrain.solid(below) && get(below) < 0.98f)) continue;
            for (int d = 0; d < 4; d++) {
                Cell n = c.offset(d == 0 ? 1 : d == 1 ? -1 : 0, 0, d == 2 ? 1 : d == 3 ? -1 : 0);
                if (!terrain.loaded(n) || terrain.solid(n)) continue;
                float diff = available - get(n); if (diff <= 0.001f) continue;
                float move = diff * 0.125f;
                if (!cells.containsKey(n) && !delta.containsKey(n) && cells.size() + delta.size() >= LIMIT) continue;
                delta.merge(c, -move, Float::sum);
                if (!terrain.water(n)) delta.merge(n, move, Float::sum);
            }
        }
        for (var e : delta.entrySet()) {
            float value = Math.max(0, Math.min(1, get(e.getKey()) + e.getValue()));
            if (value <= 0) cells.remove(e.getKey()); else cells.put(e.getKey(), value);
        }
    }
}
