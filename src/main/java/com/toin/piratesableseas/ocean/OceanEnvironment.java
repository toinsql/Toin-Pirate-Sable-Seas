package com.toin.piratesableseas.ocean;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;

/**
 * Thread-safe spatial analyser deciding WHERE real ocean waves exist and HOW strong they are.
 * <ul>
 *   <li>Inland water (lakes, rivers, swamps, ponds, flooded caves) -> factor 0 (stays flat, still).</li>
 *   <li>Open ocean (ocean biome, &gt;= 2 blocks deep, open sky) -> factor 1.</li>
 *   <li>Shorelines -> smoothstep fall-off to 0 within {@link #getShorelineRadius()} blocks of solid blocks,
 *       so the surface smoothly reaches the resting vanilla water level at beaches, docks and cliffs.</li>
 * </ul>
 * Results are cached per chunk column (256 bytes) and are shared by rendering and physics, which is what
 * keeps what you SEE identical to what the PHYSICS does. Never queries unloaded chunks (would force chunk
 * generation on the server thread or read bogus air on the client).
 */
public final class OceanEnvironment {

    public static final double DEFAULT_SHORELINE_RADIUS = 4.0;
    public static final double DEFAULT_FLAT_RADIUS = 1.5;
    public static final double DEFAULT_BLEND_WIDTH = 2.0;
    public static final double DEFAULT_MIN_FACTOR = 0.45;
    public static final double DEFAULT_FALLOFF_RADIUS = 24.0;
    public static final int MIN_OCEAN_DEPTH = 2;

    private static volatile double flatRadius = DEFAULT_FLAT_RADIUS;
    private static volatile double blendWidth = DEFAULT_BLEND_WIDTH;
    private static volatile double minFactor = DEFAULT_MIN_FACTOR;
    private static volatile double falloffRadius = DEFAULT_FALLOFF_RADIUS;
    private static volatile double shorelineRadius = DEFAULT_FALLOFF_RADIUS;

    private static final byte[] ALL_ZERO = new byte[256];
    private static final byte[] ALL_ONE = new byte[256];

    static {
        for (int i = 0; i < 256; i++) {
            ALL_ONE[i] = (byte) 255;
        }
    }

    /** Cache lifetime for fully-resolved chunks (so player-built docks/terrain changes are picked up). */
    private static final long STABLE_TTL_NANOS = 15_000_000_000L;
    /** Short lifetime used while a neighbouring chunk is not loaded yet. */
    private static final long PARTIAL_TTL_NANOS = 750_000_000L;
    private static final int MAX_CACHE_SIZE = 2048;

    private record Entry(byte[] data, long expiresAtNanos) {}

    private static final Object CACHE_LOCK = new Object();
    private static final Long2ObjectLinkedOpenHashMap<Entry> CHUNK_CACHE = new Long2ObjectLinkedOpenHashMap<>(512);

    private static final ThreadLocal<BlockPos.MutableBlockPos> THREAD_POS =
            ThreadLocal.withInitial(BlockPos.MutableBlockPos::new);

    private OceanEnvironment() {}

    public static double getFlatRadius() {
        return flatRadius;
    }

    public static void setFlatRadius(double radius) {
        flatRadius = Math.clamp(radius, 0.5, 4.0);
        clearCache();
    }

    public static double getBlendWidth() {
        return blendWidth;
    }

    public static void setBlendWidth(double width) {
        blendWidth = Math.clamp(width, 0.5, 8.0);
        clearCache();
    }

    public static double getMinFactor() {
        return minFactor;
    }

    public static void setMinFactor(double factor) {
        minFactor = Math.clamp(factor, 0.0, 1.0);
        clearCache();
    }

    public static double getFalloffRadius() {
        return falloffRadius;
    }

    public static void setFalloffRadius(double radius) {
        falloffRadius = Math.clamp(radius, 4.0, 64.0);
        shorelineRadius = falloffRadius;
        clearCache();
    }

    public static double getShorelineRadius() {
        return falloffRadius;
    }

    public static void setShorelineRadius(double radius) {
        setFalloffRadius(radius);
    }

    private static final class ThreadChunkCache {
        long epoch = -1L;
        long chunkKey = Long.MIN_VALUE;
        byte[] data = null;
        long expiresAtNanos = 0L;
    }

    private static final ThreadLocal<ThreadChunkCache> LOCAL_CHUNK =
            ThreadLocal.withInitial(ThreadChunkCache::new);

    private static volatile long cacheEpoch = 0L;

    public static void clearCache() {
        synchronized (CACHE_LOCK) {
            CHUNK_CACHE.clear();
            cacheEpoch++;
        }
    }

    /* =========================================================================
     * 1. Biome & Open Ocean Verification
     * ========================================================================= */

    public static Level getLevel(BlockGetter getter) {
        if (getter instanceof Level l) {
            return l;
        }
        return ClientLevelHolder.get();
    }

    private static final class ClientLevelHolder {
        private static Level get() {
            try {
                net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
                return (mc != null) ? mc.level : null;
            } catch (Throwable ignored) {
                return null;
            }
        }
    }

    private static boolean isLoaded(BlockGetter getter, int x, int z) {
        Level l = getLevel(getter);
        if (l != null) {
            return l.hasChunk(x >> 4, z >> 4);
        }
        return false;
    }

    public static boolean isOceanBiome(BlockGetter level, BlockPos pos) {
        if (level == null || pos == null) {
            return false;
        }
        try {
            Level l = getLevel(level);
            if (l != null) {
                Holder<Biome> biome = l.getBiome(pos);
                return biome != null && biome.is(BiomeTags.IS_OCEAN);
            }
        } catch (Throwable ignored) {
            return false;
        }
        return false;
    }

    /**
     * True when (x, z) is an open-ocean water column: ocean biome, water at sea level and
     * {@link #MIN_OCEAN_DEPTH} blocks beneath it, and no solid roof overhead.
     */
    public static boolean isOpenOcean(BlockGetter level, int x, int z) {
        if (level == null || !isLoaded(level, x, z)) {
            return false;
        }

        int seaY = (int) Math.round(GerstnerOcean.getSeaLevel());
        BlockPos.MutableBlockPos pos = THREAD_POS.get();

        pos.set(x, seaY - 1, z);
        if (!isOceanBiome(level, pos)) {
            return false;
        }

        FluidState surfaceFluid = level.getBlockState(pos).getFluidState();
        if (!surfaceFluid.is(FluidTags.WATER)) {
            return false;
        }

        for (int d = 2; d <= MIN_OCEAN_DEPTH; d++) {
            pos.set(x, seaY - d, z);
            if (!level.getBlockState(pos).getFluidState().is(FluidTags.WATER)) {
                return false;
            }
        }

        pos.set(x, seaY, z);
        BlockState aboveState = level.getBlockState(pos);
        if (aboveState.blocksMotion() && !aboveState.getFluidState().is(FluidTags.WATER)) {
            return false;
        }
        pos.set(x, seaY + 1, z);
        BlockState above2 = level.getBlockState(pos);
        return !(above2.blocksMotion() && !above2.getFluidState().is(FluidTags.WATER));
    }

    /* =========================================================================
     * 2. Selective water helpers (kept for API compatibility)
     * ========================================================================= */

    public static boolean canReplaceWaterSurface(BlockState state) {
        if (state == null || state.blocksMotion()) {
            return false;
        }
        return !(state.hasProperty(BlockStateProperties.WATERLOGGED)
                && Boolean.TRUE.equals(state.getValue(BlockStateProperties.WATERLOGGED)));
    }

    public static boolean isInSubLevel(BlockGetter level, BlockPos pos) {
        Level l = getLevel(level);
        if (l != null) {
            try {
                return dev.ryanhcode.sable.Sable.HELPER.getContaining(l, pos) != null;
            } catch (Throwable ignored) {}
        }
        return false;
    }

    public static boolean isOpenOceanWaterSurface(BlockGetter level, BlockPos pos) {
        if (level == null || pos == null) {
            return false;
        }
        int seaY = (int) Math.round(GerstnerOcean.getSeaLevel());
        if (pos.getY() != seaY - 1 || !isLoaded(level, pos.getX(), pos.getZ())) {
            return false;
        }
        if (isInSubLevel(level, pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        FluidState fluid = state.getFluidState();
        if (!fluid.is(FluidTags.WATER) || !fluid.isSource() || !canReplaceWaterSurface(state)) {
            return false;
        }
        if (!isOceanBiome(level, pos)) {
            return false;
        }
        return getWaveFactor(level, pos.getX() + 0.5, pos.getZ() + 0.5) > 0.05f;
    }

    /* =========================================================================
     * 3. Shoreline wave attenuation (cached per chunk column)
     * ========================================================================= */

    /**
     * Wave amplitude factor in [0, 1] at world (x, z). 0 for unloaded chunks and every non-ocean body.
     */
    public static float getWaveFactor(BlockGetter level, double x, double z) {
        if (level == null) {
            return 1.0f;
        }

        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        int chunkX = bx >> 4;
        int chunkZ = bz >> 4;

        if (!isLoaded(level, bx, bz)) {
            return 0.0f;
        }

        long salt = dimensionSalt(level);
        long chunkKey = (((long) chunkX) << 32) ^ (chunkZ & 0xFFFFFFFFL) ^ (salt * 0x9E3779B97F4A7C15L);
        long now = System.nanoTime();

        ThreadChunkCache local = LOCAL_CHUNK.get();
        byte[] chunkData;

        if (local.epoch == cacheEpoch && local.chunkKey == chunkKey && now < local.expiresAtNanos) {
            chunkData = local.data;
        } else {
            chunkData = null;
            synchronized (CACHE_LOCK) {
                Entry e = CHUNK_CACHE.getAndMoveToLast(chunkKey);
                if (e != null && now < e.expiresAtNanos()) {
                    chunkData = e.data();
                }
            }

            if (chunkData == null) {
                boolean[] complete = new boolean[1];
                chunkData = computeChunkFactors(level, chunkX, chunkZ, complete);
                long ttl = complete[0] ? STABLE_TTL_NANOS + ((chunkKey & 0x3FFL) * 4_000_000L) : PARTIAL_TTL_NANOS;
                long expires = now + ttl;
                synchronized (CACHE_LOCK) {
                    while (CHUNK_CACHE.size() >= MAX_CACHE_SIZE) {
                        CHUNK_CACHE.removeFirst();
                    }
                    CHUNK_CACHE.putAndMoveToLast(chunkKey, new Entry(chunkData, expires));
                }
                local.epoch = cacheEpoch;
                local.chunkKey = chunkKey;
                local.data = chunkData;
                local.expiresAtNanos = expires;
            } else {
                local.epoch = cacheEpoch;
                local.chunkKey = chunkKey;
                local.data = chunkData;
                local.expiresAtNanos = now + PARTIAL_TTL_NANOS;
            }
        }

        int val = chunkData[((bz & 15) << 4) | (bx & 15)] & 0xFF;
        return val / 255.0f;
    }

    private static long dimensionSalt(BlockGetter level) {
        Level l = getLevel(level);
        if (l != null) {
            return l.dimension().location().hashCode() + 1L;
        }
        return 0L;
    }

    private static byte[] computeChunkFactors(BlockGetter level, int chunkX, int chunkZ, boolean[] complete) {
        int originX = chunkX << 4;
        int originZ = chunkZ << 4;
        int seaY = (int) Math.round(GerstnerOcean.getSeaLevel());
        double r = shorelineRadius;
        int scanDist = (int) Math.ceil(r);

        // Neighbouring chunks within the scan radius must be loaded to give a trustworthy answer.
        boolean neighboursLoaded = true;
        for (int cx = -1; cx <= 1 && neighboursLoaded; cx++) {
            for (int cz = -1; cz <= 1; cz++) {
                if (!isLoaded(level, originX + (cx << 4), originZ + (cz << 4))) {
                    neighboursLoaded = false;
                    break;
                }
            }
        }
        complete[0] = neighboursLoaded;

        BlockPos.MutableBlockPos pos = THREAD_POS.get();

        // Biome probe on a 5x5 lattice across the chunk
        int oceanProbes = 0;
        for (int px = 0; px <= 16; px += 4) {
            int qx = Math.min(15, px);
            for (int pz = 0; pz <= 16; pz += 4) {
                int qz = Math.min(15, pz);
                pos.set(originX + qx, seaY - 1, originZ + qz);
                if (isOceanBiome(level, pos)) {
                    oceanProbes++;
                }
            }
        }
        if (oceanProbes == 0) {
            return ALL_ZERO;
        }

        // Boundary mask around (and slightly beyond) the chunk:
        // Any column that is solid, non-water, or NOT open ocean is a boundary obstacle.
        int size = 16 + 2 * scanDist;
        boolean[] boundary = new boolean[size * size];
        boolean anyBoundary = false;

        for (int mx = 0; mx < size; mx++) {
            for (int mz = 0; mz < size; mz++) {
                int wx = originX - scanDist + mx;
                int wz = originZ - scanDist + mz;
                if (!isLoaded(level, wx, wz)) {
                    boundary[mx * size + mz] = true;
                    anyBoundary = true;
                    continue;
                }

                // If not open ocean (e.g. river, inland lake, flooded cave, or shallow depth < 2):
                if (!isOpenOcean(level, wx, wz)) {
                    boundary[mx * size + mz] = true;
                    anyBoundary = true;
                    continue;
                }

                // Check for motion-blocking solid geometry at/around sea level (docks, cliffs, beaches)
                boolean s = false;
                for (int dy = -1; dy <= 1 && !s; dy++) {
                    pos.set(wx, seaY + dy, wz);
                    BlockState state = level.getBlockState(pos);
                    if (state.blocksMotion() && !state.getFluidState().is(FluidTags.WATER)) {
                        s = true;
                    }
                }
                if (!s) {
                    pos.set(wx, seaY - 1, wz);
                    BlockState surface = level.getBlockState(pos);
                    if (!surface.getFluidState().is(FluidTags.WATER)) {
                        s = surface.blocksMotion();
                    }
                }

                boundary[mx * size + mz] = s;
                anyBoundary |= s;
            }
        }

        boolean allOcean = (oceanProbes == 25);
        if (allOcean && !anyBoundary) {
            return ALL_ONE;
        }

        byte[] factors = new byte[256];
        double rSq = r * r;

        for (int lz = 0; lz < 16; lz++) {
            for (int lx = 0; lx < 16; lx++) {
                int idx = (lz << 4) | lx;
                int cmx = lx + scanDist;
                int cmz = lz + scanDist;

                // If this column itself is a boundary (land, river, lake, or shallow), factor is strictly 0
                if (boundary[cmx * size + cmz]) {
                    factors[idx] = 0;
                    continue;
                }

                if (!anyBoundary) {
                    factors[idx] = (byte) 255;
                    continue;
                }

                // Find minimum distance to the nearest boundary column within scanDist
                double minDistanceSq = rSq;
                boolean foundBoundary = false;

                for (int dx = -scanDist; dx <= scanDist; dx++) {
                    double distXSq = (double) dx * dx;
                    if (distXSq >= minDistanceSq) continue;
                    int rowBase = (cmx + dx) * size;
                    for (int dz = -scanDist; dz <= scanDist; dz++) {
                        double distSq = distXSq + (double) dz * dz;
                        if (distSq >= minDistanceSq) continue;
                        if (boundary[rowBase + cmz + dz]) {
                            minDistanceSq = distSq;
                            foundBoundary = true;
                        }
                    }
                }

                if (!foundBoundary) {
                    factors[idx] = (byte) 255;
                } else {
                    float factor = smoothstep(0.0f, (float) r, (float) Math.sqrt(minDistanceSq));
                    factors[idx] = (byte) Math.clamp((int) (factor * 255.0f), 0, 255);
                }
            }
        }

        return ALL_ONE_IF_UNIFORM(factors);
    }

    private static byte[] ALL_ONE_IF_UNIFORM(byte[] factors) {
        for (byte b : factors) {
            if (b != (byte) 255) {
                return factors;
            }
        }
        return ALL_ONE;
    }

    public static float shoreFactorForDistance(double dist, double flat, double blend, double min, double falloff) {
        double attenuated = min + (1.0 - min) * smoothstep(0.0f, (float) falloff, (float) dist);
        double ramp = smoothstep((float) flat, (float) (flat + blend), (float) dist);
        return (float) Math.clamp(ramp * attenuated, 0.0, 1.0);
    }

    public static float shoreFactorForDistance(double dist) {
        return shoreFactorForDistance(dist, flatRadius, blendWidth, minFactor, falloffRadius);
    }

    private static float smoothstep(float edge0, float edge1, float x) {
        float t = Math.clamp((x - edge0) / (edge1 - edge0), 0.0f, 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }
}
