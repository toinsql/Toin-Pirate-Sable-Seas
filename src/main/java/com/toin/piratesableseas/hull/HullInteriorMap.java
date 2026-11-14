package com.toin.piratesableseas.hull;

import java.util.BitSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CancellationException;

/**
 * Immutable interior classification for an inclusive block-coordinate box.
 * Computation takes O(cells * (1 + 8 * maxRayLength)) time in the worst case;
 * columns with no solid cell below the current cell skip the ray checks.
 */
public final class HullInteriorMap {
    @FunctionalInterface
    public interface SolidQuery {
        boolean isSolid(int x, int y, int z);
    }

    private static final int[][] DIRECTIONS = {
            {1, 0}, {-1, 0}, {0, 1}, {0, -1},
            {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
    };

    private final int minX, minY, minZ, maxX, maxY, maxZ, sizeX, sizeZ;
    private final BitSet interior;
    private final BitSet waterExcluded;
    private final List<Box> renderBoxes;
    public final long version;

    private HullInteriorMap(int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
            int sizeX, int sizeZ, BitSet interior, List<Box> renderBoxes, long version) {
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxY = maxY;
        this.maxZ = maxZ;
        this.sizeX = sizeX;
        this.sizeZ = sizeZ;
        this.interior = interior;
        this.renderBoxes = renderBoxes;
        this.waterExcluded = new BitSet();
        for (Box box : renderBoxes) {
            for (int y = (int) box.minY; y < box.maxY; y++) for (int z = (int) box.minZ; z < box.maxZ; z++) {
                int start = ((y - minY) * sizeZ + z - minZ) * sizeX;
                waterExcluded.set(start + (int) box.minX - minX, start + (int) box.maxX - minX);
            }
        }
        this.version = version;
    }

    /** Computes a map with version zero when no version is supplied. */
    public static HullInteriorMap compute(SolidQuery solid, int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ, int maxRayLength, int minRayHits) {
        return compute(solid, minX, minY, minZ, maxX, maxY, maxZ, maxRayLength, minRayHits, 0L);
    }

    /** Computes a map with the supplied version, normally the current game time. */
    public static HullInteriorMap compute(SolidQuery solid, int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ, int maxRayLength, int minRayHits, long version) {
        Objects.requireNonNull(solid, "solid");
        long sx = (long) maxX - minX + 1;
        long sy = (long) maxY - minY + 1;
        long sz = (long) maxZ - minZ + 1;
        if (sx <= 0 || sy <= 0 || sz <= 0 || sx > Integer.MAX_VALUE
                || sy > Integer.MAX_VALUE || sz > Integer.MAX_VALUE
                || sx * sz > Integer.MAX_VALUE || sx * sz * sy > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Invalid or too large box");
        }
        if (maxRayLength < 0 || minRayHits < 0 || minRayHits > 8) {
            throw new IllegalArgumentException("Invalid ray parameters");
        }
        int sizeX = (int) sx;
        int sizeY = (int) sy;
        int sizeZ = (int) sz;
        BitSet bits = new BitSet((int) (sx * sz * sy));
        for (int z = 0; z < sizeZ; z++) {
            for (int x = 0; x < sizeX; x++) {
                if (Thread.currentThread().isInterrupted()) throw new CancellationException("Hull computation cancelled");
                boolean solidBelow = false;
                for (int y = 0; y < sizeY; y++) {
                    if (solid.isSolid(minX + x, minY + y, minZ + z)) {
                        solidBelow = true;
                        continue;
                    }
                    if (!solidBelow) continue;
                    int hits = 0;
                    for (int[] direction : DIRECTIONS) {
                        int rx = x;
                        int rz = z;
                        for (int step = 0; step < maxRayLength; step++) {
                            rx += direction[0];
                            rz += direction[1];
                            if (rx < 0 || rx >= sizeX || rz < 0 || rz >= sizeZ) break;
                            if (solid.isSolid(minX + rx, minY + y, minZ + rz)) {
                                hits++;
                                break;
                            }
                        }
                    }
                    if (hits >= minRayHits) bits.set((y * sizeZ + z) * sizeX + x);
                }
            }
        }
        if (!bits.isEmpty()) removeOpenCells(solid, minX, minY, minZ, sizeX, sizeY, sizeZ, bits);
        return new HullInteriorMap(minX, minY, minZ, maxX, maxY, maxZ, sizeX, sizeZ, bits,
                buildRenderBoxes(solid, bits, minX, minY, minZ, sizeX, sizeY, sizeZ), version);
    }

    /** Half-open plot-space box. */
    public record Box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {}

    public List<Box> renderBoxes() { return renderBoxes; }

    /**
     * A falling entity can touch a wave above the rim before reaching dry air.
     * Suppress that entry splash when the same plot column contains protected
     * hull volume beneath it. Points below the hull and breached columns remain wet.
     */
    public boolean occludesSplash(double x, double y, double z) {
        for (int i = 0; i < renderBoxes.size(); i++) {
            Box box = renderBoxes.get(i);
            if (x >= box.minX && x < box.maxX && z >= box.minZ && z < box.maxZ && y >= box.minY) return true;
        }
        return false;
    }

    private static List<Box> buildRenderBoxes(SolidQuery solid, BitSet interior, int ox, int oy, int oz,
            int sx, int sy, int sz) {
        if (interior.isEmpty()) return List.of();
        BitSet pending = (BitSet) interior.clone();
        int layer = sx * sz;
        for (int i = interior.nextSetBit(0); i >= 0; i = interior.nextSetBit(i + 1)) {
            int x = i % sx, z = (i / sx) % sz, y = i / layer;
            // Include bordering solids in the visual mask. Their occupied cells are not
            // dry air, but water must not render through machinery or inside wall thickness.
            if (x > 0 && solid.isSolid(ox + x - 1, oy + y, oz + z)) pending.set(i - 1);
            if (x + 1 < sx && solid.isSolid(ox + x + 1, oy + y, oz + z)) pending.set(i + 1);
            if (z > 0 && solid.isSolid(ox + x, oy + y, oz + z - 1)) pending.set(i - sx);
            if (z + 1 < sz && solid.isSolid(ox + x, oy + y, oz + z + 1)) pending.set(i + sx);
            if (y > 0 && solid.isSolid(ox + x, oy + y - 1, oz + z)) pending.set(i - layer);
            if (y + 1 < sy && solid.isSolid(ox + x, oy + y + 1, oz + z)) pending.set(i + layer);
        }
        // The deck under a fixture can be two cells away from dry air. Include
        // its solid support as well, without extending the mask into open water.
        for (int i = pending.nextSetBit(layer); i >= 0; i = pending.nextSetBit(i + 1)) {
            if (interior.get(i)) continue;
            int support = i - layer;
            int x = support % sx, z = (support / sx) % sz, y = support / layer;
            if (solid.isSolid(ox + x, oy + y, oz + z)) pending.set(support);
        }
        List<Box> boxes = new ArrayList<>();
        for (int i = pending.nextSetBit(0); i >= 0; i = pending.nextSetBit(i)) {
            if (Thread.currentThread().isInterrupted()) throw new CancellationException("Hull computation cancelled");
            int x = i % sx, z = (i / sx) % sz, y = i / layer;
            int width = Math.min(sx - x, pending.nextClearBit(i) - i);
            int endZ = z + 1;
            while (endZ < sz && pending.nextClearBit(i + (endZ - z) * sx) >= i + (endZ - z) * sx + width) endZ++;
            int endY = y + 1;
            layers: while (endY < sy) {
                for (int row = z; row < endZ; row++) {
                    int start = (endY * sz + row) * sx + x;
                    if (pending.nextClearBit(start) < start + width) break layers;
                }
                endY++;
            }
            for (int yy = y; yy < endY; yy++) for (int zz = z; zz < endZ; zz++) {
                int start = (yy * sz + zz) * sx + x;
                pending.clear(start, start + width);
            }
            boxes.add(new Box((double) ox + x, (double) oy + y, (double) oz + z,
                    (double) ox + x + width, (double) oy + endY, (double) oz + endZ));
        }
        return List.copyOf(boxes);
    }

    // Exterior access spreads across a layer and up from lower openings. Air over an
    // open deck cannot mark the protected layers below it as open.
    private static void removeOpenCells(SolidQuery solid, int minX, int minY, int minZ,
            int sizeX, int sizeY, int sizeZ, BitSet interior) {
        int layerSize = sizeX * sizeZ;
        BitSet below = new BitSet(layerSize);
        BitSet open = new BitSet(layerSize);
        BitSet blocked = new BitSet(layerSize);
        int[] queue = new int[layerSize];
        for (int y = 0; y < sizeY; y++) {
            if (Thread.currentThread().isInterrupted()) throw new CancellationException("Hull computation cancelled");
            int tail = 0;
            for (int z = 0; z < sizeZ; z++) {
                for (int x = 0; x < sizeX; x++) {
                    int index = z * sizeX + x;
                    if (solid.isSolid(minX + x, minY + y, minZ + z)) {
                        blocked.set(index);
                    } else if (y == 0 || below.get(index) || x == 0 || x == sizeX - 1 || z == 0 || z == sizeZ - 1) {
                        open.set(index);
                        queue[tail++] = index;
                    }
                }
            }
            for (int head = 0; head < tail; head++) {
                int index = queue[head];
                interior.clear(y * layerSize + index);
                int x = index % sizeX;
                if (x > 0) tail = enqueueOpen(index - 1, blocked, open, queue, tail);
                if (x < sizeX - 1) tail = enqueueOpen(index + 1, blocked, open, queue, tail);
                if (index >= sizeX) tail = enqueueOpen(index - sizeX, blocked, open, queue, tail);
                if (index < layerSize - sizeX) tail = enqueueOpen(index + sizeX, blocked, open, queue, tail);
            }
            BitSet previous = below;
            below = open;
            open = previous;
            open.clear();
            blocked.clear();
        }
    }

    private static int enqueueOpen(int index, BitSet blocked, BitSet open, int[] queue, int tail) {
        if (!blocked.get(index) && !open.get(index)) {
            open.set(index);
            queue[tail++] = index;
        }
        return tail;
    }

    public boolean isInterior(int x, int y, int z) {
        if (x < minX || x > maxX || y < minY || y > maxY || z < minZ || z > maxZ) return false;
        return interior.get(((y - minY) * sizeZ + (z - minZ)) * sizeX + (x - minX));
    }

    /** Includes the solid border cells used by the rendered water mask. */
    public boolean excludesWater(int x, int y, int z) {
        if (x < minX || x > maxX || y < minY || y > maxY || z < minZ || z > maxZ) return false;
        return waterExcluded.get(((y - minY) * sizeZ + z - minZ) * sizeX + x - minX);
    }

    public int interiorCount() { return interior.cardinality(); }
    public int minX() { return minX; }
    public int minY() { return minY; }
    public int minZ() { return minZ; }
    public int maxX() { return maxX; }
    public int maxY() { return maxY; }
    public int maxZ() { return maxZ; }
    public long version() { return version; }
}
