package com.toin.piratesableseas.ocean;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Server-side detector for water body enclosure classification.
 * Performs cardinal raycasts up to {@link #MAX_RAY_DISTANCE} at sea level,
 * identifying coasts, bays, straits, and enclosed lakes to dampen ocean waves.
 */
public final class WaterEnclosureDetector {

    public static final int MAX_RAY_DISTANCE = 500;
    public static final int WATER_STEP = 16;
    public static final int MIN_CLUSTER_SIZE = 9;

    /**
     * Enclosure classification result for a chunk.
     *
     * @param north      whether land is detected to the north
     * @param south      whether land is detected to the south
     * @param east       whether land is detected to the east
     * @param west       whether land is detected to the west
     * @param distNorth  distance in blocks to land north (-1 if none)
     * @param distSouth  distance in blocks to land south (-1 if none)
     * @param distEast   distance in blocks to land east (-1 if none)
     * @param distWest   distance in blocks to land west (-1 if none)
     * @param waterDepth water column depth in blocks (-1 if unknown)
     * @param reduction  wave height reduction factor in [0.0, 1.0]
     * @param amplitude  amplitude multiplier in [0.0, 1.0]
     */
    public record EnclosureResult(
            boolean north,
            boolean south,
            boolean east,
            boolean west,
            int distNorth,
            int distSouth,
            int distEast,
            int distWest,
            int waterDepth,
            float reduction,
            float amplitude
    ) {
        public EnclosureResult(boolean north, boolean south, boolean east, boolean west, float reduction, float amplitude) {
            this(north, south, east, west, -1, -1, -1, -1, -1, reduction, amplitude);
        }
    }

    private static final ThreadLocal<BlockPos.MutableBlockPos> THREAD_RAY_POS =
            ThreadLocal.withInitial(BlockPos.MutableBlockPos::new);

    private static final class ServerLandQuery implements EnclosureMath.SolidGridQuery {
        private ServerLevel level;
        private int seaY;
        private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        void init(ServerLevel level, int seaY) {
            this.level = level;
            this.seaY = seaY;
        }

        @Override
        public boolean isSolid(int x, int z) {
            if (level == null || !level.hasChunk(x >> 4, z >> 4)) {
                return false;
            }
            pos.set(x, seaY, z);
            BlockState st = level.getBlockState(pos);
            return st.blocksMotion() && !st.getFluidState().is(FluidTags.WATER);
        }
    }

    private static final ThreadLocal<ServerLandQuery> THREAD_QUERY =
            ThreadLocal.withInitial(ServerLandQuery::new);

    private WaterEnclosureDetector() {
        // Pure static utility class
    }

    /**
     * Evaluates water enclosure around a given chunk using cardinal raycasting.
     *
     * @param level        the server level
     * @param chunkX       chunk X coordinate
     * @param chunkZ       chunk Z coordinate
     * @param maxReduction maximum wave reduction for enclosed lakes (clamped [0.90, 1.00])
     * @return the enclosure classification result
     */
    public static EnclosureResult evaluateChunkEnclosure(ServerLevel level, int chunkX, int chunkZ, float maxReduction) {
        if (level == null || !level.hasChunk(chunkX, chunkZ)) {
            return new EnclosureResult(false, false, false, false, 0.0f, 1.0f);
        }

        int cx = (chunkX << 4) + 8;
        int cz = (chunkZ << 4) + 8;
        int seaY = (int) Math.round(GerstnerOcean.getSeaLevel()) - 1;

        ServerLandQuery query = THREAD_QUERY.get();
        query.init(level, seaY);
        BlockPos.MutableBlockPos rayPos = THREAD_RAY_POS.get();

        int distNorth = rayMarch(level, cx, cz, 0, -1, seaY, query, rayPos);
        int distSouth = rayMarch(level, cx, cz, 0, 1, seaY, query, rayPos);
        int distEast = rayMarch(level, cx, cz, 1, 0, seaY, query, rayPos);
        int distWest = rayMarch(level, cx, cz, -1, 0, seaY, query, rayPos);

        boolean north = distNorth > 0;
        boolean south = distSouth > 0;
        boolean east = distEast > 0;
        boolean west = distWest > 0;

        int waterDepth = measureWaterDepth(level, cx, cz, seaY, rayPos);

        float reduction = EnclosureMath.calculateReduction(
                north, south, east, west,
                distNorth, distSouth, distEast, distWest,
                waterDepth, maxReduction);
        float amplitude = EnclosureMath.amplitudeMultiplier(reduction);

        return new EnclosureResult(
                north, south, east, west,
                distNorth, distSouth, distEast, distWest,
                waterDepth, reduction, amplitude);
    }

    /**
     * Evaluates water enclosure using the default maximum reduction (0.95f).
     */
    public static EnclosureResult evaluateChunkEnclosure(ServerLevel level, int chunkX, int chunkZ) {
        return evaluateChunkEnclosure(level, chunkX, chunkZ, EnclosureMath.DEFAULT_MAX_REDUCTION);
    }

    public static final int MAX_DEPTH_SCAN = 32;

    /**
     * Checks whether a block state is considered a valid seabed/ground block.
     * Only ground blocks (Dirt, sand, gravel, clay, magma block, obsidian) count;
     * marine vegetation, corals, kelp, sea pickles and any other blocks are ignored.
     */
    public static boolean isGroundBlock(BlockState state) {
        if (state == null) {
            return false;
        }
        return state.is(BlockTags.DIRT)
                || state.is(BlockTags.SAND)
                || state.is(Blocks.GRAVEL)
                || state.is(Blocks.SUSPICIOUS_GRAVEL)
                || state.is(Blocks.CLAY)
                || state.is(Blocks.MAGMA_BLOCK)
                || state.is(Blocks.OBSIDIAN)
                || state.is(Blocks.CRYING_OBSIDIAN);
    }

    /**
     * Measures the water column depth in blocks downwards starting at sea level.
     * Counts only valid ground blocks (Dirt, sand, gravel, clay, magma block, obsidian)
     * as the seabed, ignoring marine vegetation, corals, kelp, sea pickles, etc.
     *
     * @return water column depth in blocks down to the first ground block, or -1 if chunk is not loaded
     */
    public static int measureWaterDepth(ServerLevel level, int x, int z, int seaY, BlockPos.MutableBlockPos pos) {
        if (!level.hasChunk(x >> 4, z >> 4)) {
            return -1;
        }

        for (int depth = 0; depth <= MAX_DEPTH_SCAN; depth++) {
            pos.set(x, seaY - depth, z);
            BlockState st = level.getBlockState(pos);
            if (isGroundBlock(st)) {
                return depth;
            }
        }
        return MAX_DEPTH_SCAN + 1;
    }

    private static int rayMarch(
            ServerLevel level,
            int cx,
            int cz,
            int dx,
            int dz,
            int seaY,
            ServerLandQuery query,
            BlockPos.MutableBlockPos mutPos) {

        int dist = 0;
        while (dist < MAX_RAY_DISTANCE) {
            int prevDist = dist;
            dist = Math.min(dist + WATER_STEP, MAX_RAY_DISTANCE);
            int targetX = cx + dx * dist;
            int targetZ = cz + dz * dist;

            if (!level.hasChunk(targetX >> 4, targetZ >> 4)) {
                // Chunk not loaded, stop ray safely to avoid triggering synchronous disk generation lag
                break;
            }

            mutPos.set(targetX, seaY, targetZ);
            BlockState state = level.getBlockState(mutPos);

            // Coarse step while blocks are loaded water.
            // When a non-water block is detected: back up by WATER_STEP and march in 1-block steps
            // to find the exact first solid block at sea level.
            if (!state.getFluidState().is(FluidTags.WATER)) {
                for (int fineDist = prevDist + 1; fineDist <= dist; fineDist++) {
                    int fx = cx + dx * fineDist;
                    int fz = cz + dz * fineDist;

                    if (!level.hasChunk(fx >> 4, fz >> 4)) {
                        return -1;
                    }

                    mutPos.set(fx, seaY, fz);
                    BlockState fineState = level.getBlockState(mutPos);

                    if (fineState.blocksMotion() && !fineState.getFluidState().is(FluidTags.WATER)) {
                        if (EnclosureMath.hasConnectedCluster(query, fx, fz, MIN_CLUSTER_SIZE)) {
                            return fineDist;
                        }
                        // Cluster < 9 (e.g. single buoy, isolated fence/pillar, or tiny 2-block reef):
                        // ignore and continue raycasting forward.
                    }
                }
            }
        }

        return -1;
    }
}
