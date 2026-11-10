package com.toin.piratesableseas.hull;

import java.util.BitSet;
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
    public final long version;

    private HullInteriorMap(int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
            int sizeX, int sizeZ, BitSet interior, long version) {
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxY = maxY;
        this.maxZ = maxZ;
        this.sizeX = sizeX;
        this.sizeZ = sizeZ;
        this.interior = interior;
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
        return new HullInteriorMap(minX, minY, minZ, maxX, maxY, maxZ, sizeX, sizeZ, bits, version);
    }

    public boolean isInterior(int x, int y, int z) {
        if (x < minX || x > maxX || y < minY || y > maxY || z < minZ || z > maxZ) return false;
        return interior.get(((y - minY) * sizeZ + (z - minZ)) * sizeX + (x - minX));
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
