package com.toin.piratesableseas.ocean;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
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
     * @param north     whether land is detected to the north
     * @param south     whether land is detected to the south
     * @param east      whether land is detected to the east
     * @param west      whether land is detected to the west
     * @param reduction wave height reduction factor in [0.0, 1.0]
     * @param amplitude amplitude multiplier in [0.0, 1.0]
     */
    public record EnclosureResult(
            boolean north,
            boolean south,
            boolean east,
            boolean west,
            float reduction,
            float amplitude
    ) {}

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

        boolean north = rayMarch(level, cx, cz, 0, -1, seaY, query, rayPos);
        boolean south = rayMarch(level, cx, cz, 0, 1, seaY, query, rayPos);
        boolean east = rayMarch(level, cx, cz, 1, 0, seaY, query, rayPos);
        boolean west = rayMarch(level, cx, cz, -1, 0, seaY, query, rayPos);

        float reduction = EnclosureMath.calculateReduction(north, south, east, west, maxReduction);
        float amplitude = EnclosureMath.amplitudeMultiplier(reduction);

        return new EnclosureResult(north, south, east, west, reduction, amplitude);
    }

    /**
     * Evaluates water enclosure using the default maximum reduction (0.95f).
     */
    public static EnclosureResult evaluateChunkEnclosure(ServerLevel level, int chunkX, int chunkZ) {
        return evaluateChunkEnclosure(level, chunkX, chunkZ, EnclosureMath.DEFAULT_MAX_REDUCTION);
    }

    private static boolean rayMarch(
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
                        return false;
                    }

                    mutPos.set(fx, seaY, fz);
                    BlockState fineState = level.getBlockState(mutPos);

                    if (fineState.blocksMotion() && !fineState.getFluidState().is(FluidTags.WATER)) {
                        if (EnclosureMath.hasConnectedCluster(query, fx, fz, MIN_CLUSTER_SIZE)) {
                            return true;
                        }
                        // Cluster < 9 (e.g. single buoy, isolated fence/pillar, or tiny 2-block reef):
                        // ignore and continue raycasting forward.
                    }
                }
            }
        }

        return false;
    }
}
