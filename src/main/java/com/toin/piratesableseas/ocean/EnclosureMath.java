package com.toin.piratesableseas.ocean;

import java.util.BitSet;

/**
 * Pure static mathematical helper for water body enclosure classification.
 * Has zero Minecraft / NeoForge dependencies so it can be evaluated identically
 * across server raycasting, client networking, and pure unit tests.
 */
public final class EnclosureMath {

    public static final float DEFAULT_MAX_REDUCTION = 0.95f;
    public static final int DEFAULT_MIN_CLUSTER_SIZE = 9;
    public static final int MAX_SEARCH_DEPTH = 32;
    public static final int MAX_QUEUE_SIZE = 32;

    private static final int[][] CARDINAL_DIRECTIONS = {{0, -1}, {0, 1}, {1, 0}, {-1, 0}};
    private static final ThreadLocal<ClusterSearch> CLUSTER_SEARCH = ThreadLocal.withInitial(ClusterSearch::new);

    public static final int SHALLOW_WATER_DEPTH_THRESHOLD = 10;
    public static final int NARROW_PASSAGE_DISTANCE_THRESHOLD = 150;
    public static final float OPPOSITE_REDUCTION_DEFAULT = 0.70f;
    public static final float OPPOSITE_REDUCTION_NARROW = 0.95f;

    private EnclosureMath() {
        // Pure static utility class
    }

    /**
     * Calculates water body reduction based on the presence of land in 4 cardinal directions.
     *
     * @param north        whether land is detected to the north
     * @param south        whether land is detected to the south
     * @param east         whether land is detected to the east
     * @param west         whether land is detected to the west
     * @param maxReduction maximum reduction factor applied for 4-direction enclosed lakes (clamped [0.90, 1.00])
     * @return wave height reduction factor in [0.0, 1.0]
     */
    public static float calculateReduction(boolean north, boolean south, boolean east, boolean west, float maxReduction) {
        int count = (north ? 1 : 0) + (south ? 1 : 0) + (east ? 1 : 0) + (west ? 1 : 0);
        return switch (count) {
            case 0 -> 0.0f; // open ocean
            case 1 -> 0.10f; // open coast
            case 2 -> ((north && south) || (east && west)) ? OPPOSITE_REDUCTION_DEFAULT : 0.20f; // strait/channel vs adjacent bay corner
            case 3 -> 0.75f; // enclosed bay
            case 4 -> Math.clamp(maxReduction, 0.90f, 1.00f); // enclosed lake
            default -> 0.0f;
        };
    }

    /**
     * Calculates water body reduction using the default maximum reduction (0.95f).
     */
    public static float calculateReduction(boolean north, boolean south, boolean east, boolean west) {
        return calculateReduction(north, south, east, west, DEFAULT_MAX_REDUCTION);
    }

    /**
     * Calculates water body reduction incorporating land distances in 4 directions and water depth.
     *
     * @param north        whether land is detected to the north
     * @param south        whether land is detected to the south
     * @param east         whether land is detected to the east
     * @param west         whether land is detected to the west
     * @param distNorth    distance to land north in blocks (-1 if none)
     * @param distSouth    distance to land south in blocks (-1 if none)
     * @param distEast     distance to land east in blocks (-1 if none)
     * @param distWest     distance to land west in blocks (-1 if none)
     * @param depth        water depth in blocks (-1 if unknown)
     * @param maxReduction maximum reduction factor applied (clamped [0.90, 1.00])
     * @return wave height reduction factor in [0.0, 1.0]
     */
    public static float calculateReduction(
            boolean north,
            boolean south,
            boolean east,
            boolean west,
            int distNorth,
            int distSouth,
            int distEast,
            int distWest,
            int depth,
            float maxReduction) {
        float maxClamped = Math.clamp(maxReduction, 0.90f, 1.00f);

        // Water depth classification: <= 10 blocks is automatically 95% reduction
        if (depth >= 0 && depth <= SHALLOW_WATER_DEPTH_THRESHOLD) {
            return maxClamped;
        }

        int count = (north ? 1 : 0) + (south ? 1 : 0) + (east ? 1 : 0) + (west ? 1 : 0);
        return switch (count) {
            case 0 -> 0.0f; // open ocean
            case 1 -> 0.10f; // open coast
            case 2 -> {
                if (north && south) {
                    boolean narrow = (distNorth >= 0 && distSouth >= 0) &&
                            ((distNorth <= NARROW_PASSAGE_DISTANCE_THRESHOLD && distSouth <= NARROW_PASSAGE_DISTANCE_THRESHOLD)
                            || (distNorth + distSouth <= NARROW_PASSAGE_DISTANCE_THRESHOLD));
                    yield narrow ? maxClamped : OPPOSITE_REDUCTION_DEFAULT;
                }
                if (east && west) {
                    boolean narrow = (distEast >= 0 && distWest >= 0) &&
                            ((distEast <= NARROW_PASSAGE_DISTANCE_THRESHOLD && distWest <= NARROW_PASSAGE_DISTANCE_THRESHOLD)
                            || (distEast + distWest <= NARROW_PASSAGE_DISTANCE_THRESHOLD));
                    yield narrow ? maxClamped : OPPOSITE_REDUCTION_DEFAULT;
                }
                yield 0.20f; // adjacent bay corner
            }
            case 3 -> 0.75f; // enclosed bay
            case 4 -> maxClamped; // enclosed lake
            default -> 0.0f;
        };
    }

    /**
     * Calculates water body reduction incorporating land distances and water depth using default max reduction (0.95f).
     */
    public static float calculateReduction(
            boolean north,
            boolean south,
            boolean east,
            boolean west,
            int distNorth,
            int distSouth,
            int distEast,
            int distWest,
            int depth) {
        return calculateReduction(north, south, east, west, distNorth, distSouth, distEast, distWest, depth, DEFAULT_MAX_REDUCTION);
    }

    /**
     * Converts a reduction factor into an amplitude multiplier.
     *
     * @param reduction wave height reduction factor
     * @return amplitude multiplier clamped in [0.0, 1.0]
     */
    public static float amplitudeMultiplier(float reduction) {
        return Math.clamp(1.0f - reduction, 0.0f, 1.0f);
    }

    /** Coastal breakers retain bay/strait/lake protection without the separate shallow-water override. */
    public static float coastalAmplitude(boolean north, boolean south, boolean east, boolean west,
                                         int distNorth, int distSouth, int distEast, int distWest,
                                         float maxReduction) {
        return amplitudeMultiplier(calculateReduction(north, south, east, west,
                distNorth, distSouth, distEast, distWest, -1, maxReduction));
    }

    /**
     * Quantizes a normalized factor [0.0, 1.0] into a byte [0, 255] for network synchronization.
     */
    public static byte factorToByte(float factor) {
        return (byte) Math.clamp((int) (factor * 255.0f), 0, 255);
    }

    /**
     * Restores a quantized byte into a normalized factor [0.0, 1.0].
     */
    public static float byteToFactor(byte b) {
        return (b & 0xFF) / 255.0f;
    }

    /**
     * Standard bilinear interpolation across normalized coordinates [0, 1] x [0, 1].
     *
     * @param c00 value at (0, 0)
     * @param c10 value at (1, 0)
     * @param c01 value at (0, 1)
     * @param c11 value at (1, 1)
     * @param tx  fractional x offset [0, 1]
     * @param tz  fractional z offset [0, 1]
     * @return interpolated value
     */
    public static float interpolateBilinear(float c00, float c10, float c01, float c11, float tx, float tz) {
        float c0 = c00 * (1.0f - tx) + c10 * tx;
        float c1 = c01 * (1.0f - tx) + c11 * tx;
        return c0 * (1.0f - tz) + c1 * tz;
    }

    /**
     * Query interface to check if a 2D grid block at sea level is solid.
     */
    @FunctionalInterface
    public interface SolidGridQuery {
        boolean isSolid(int x, int z);
    }

    /**
     * Checks if the solid block at (startX, startZ) belongs to a connected cluster of at least {@code minSize} blocks.
     * Performs a 4-cardinal breadth-first search / flood-fill at sea level with early exit and bounded queue/depth.
     *
     * @param query   query callback for solid blocks
     * @param startX  start X coordinate
     * @param startZ  start Z coordinate
     * @param minSize minimum connected solid blocks required to return true (default 9)
     * @return true if visited solid count reaches or exceeds minSize, false otherwise
     */
    public static boolean hasConnectedCluster(SolidGridQuery query, int startX, int startZ, int minSize) {
        if (minSize <= 0) {
            return true;
        }
        if (query == null || !query.isSolid(startX, startZ)) {
            return false;
        }
        if (minSize <= 1) {
            return true;
        }

        ClusterSearch search = CLUSTER_SEARCH.get();
        if (search.inUse) search = new ClusterSearch();
        search.inUse = true;
        try {
            return search.contains(query, startX, startZ, minSize);
        } finally {
            search.inUse = false;
        }
    }

    private static final class ClusterSearch {
        private final BitSet visited = new BitSet();
        private final int[] queueX = new int[MAX_QUEUE_SIZE];
        private final int[] queueZ = new int[MAX_QUEUE_SIZE];
        private final int[] queueDepth = new int[MAX_QUEUE_SIZE];
        private boolean inUse;

        private boolean contains(SolidGridQuery query, int startX, int startZ, int minSize) {
            // Each tested neighbour is at most one step beyond the solid path already counted.
            int radius = Math.min(MAX_SEARCH_DEPTH, minSize - 1);
            int width = 2 * radius + 1;
            visited.clear();
            visited.set(radius * width + radius);
            queueX[0] = startX;
            queueZ[0] = startZ;
            queueDepth[0] = 0;
            int head = 0, size = 1, count = 1;
            while (size > 0) {
                int x = queueX[head], z = queueZ[head], depth = queueDepth[head];
                head = (head + 1) % MAX_QUEUE_SIZE;
                size--;
                if (depth >= MAX_SEARCH_DEPTH) continue;

                for (int[] direction : CARDINAL_DIRECTIONS) {
                    int nx = x + direction[0], nz = z + direction[1];
                    int bit = (nx - startX + radius) * width + (nz - startZ + radius);
                    if (visited.get(bit)) continue;
                    visited.set(bit);
                    if (!query.isSolid(nx, nz)) continue;
                    if (++count >= minSize) return true;
                    if (size < MAX_QUEUE_SIZE) {
                        int tail = (head + size) % MAX_QUEUE_SIZE;
                        queueX[tail] = nx;
                        queueZ[tail] = nz;
                        queueDepth[tail] = depth + 1;
                        size++;
                    }
                }
            }
            return false;
        }
    }

    /**
     * Checks if the solid block at (startX, startZ) belongs to a connected cluster of at least {@link #DEFAULT_MIN_CLUSTER_SIZE} (9) blocks.
     */
    public static boolean hasConnectedCluster(SolidGridQuery query, int startX, int startZ) {
        return hasConnectedCluster(query, startX, startZ, DEFAULT_MIN_CLUSTER_SIZE);
    }
}
