package com.toin.piratesableseas.ocean;

import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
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

    public static final double DEFAULT_SHORELINE_RADIUS = 16.0;
    public static final double DEFAULT_FLAT_RADIUS = 0.5;
    public static final double DEFAULT_BLEND_WIDTH = 2.0;
    public static final double DEFAULT_MIN_FACTOR = 0.0;
    public static final double DEFAULT_FALLOFF_RADIUS = 16.0;
    public static final int MIN_OCEAN_DEPTH = 1;

    private static final TagKey<Biome> C_OCEAN =
            TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_ocean"));

    private static volatile double flatRadius = DEFAULT_FLAT_RADIUS;
    private static volatile double blendWidth = DEFAULT_BLEND_WIDTH;
    private static volatile double minFactor = DEFAULT_MIN_FACTOR;
    private static volatile double falloffRadius = DEFAULT_FALLOFF_RADIUS;
    private static volatile double shorelineRadius = DEFAULT_SHORELINE_RADIUS;
    private static volatile float maxLakeReduction = EnclosureMath.DEFAULT_MAX_REDUCTION;

    private static final byte[] ALL_ZERO = new byte[256];
    private static final byte[] ALL_ONE = new byte[256];

    static {
        for (int i = 0; i < 256; i++) {
            ALL_ONE[i] = (byte) 255;
        }
    }

    /** Cache lifetime for fully-resolved chunks (so player-built docks/terrain changes are picked up). */
    private static final long STABLE_TTL_NANOS = 10_000_000_000L;
    /** Short lifetime used while a neighbouring chunk is not loaded yet. */
    private static final long PARTIAL_TTL_NANOS = 750_000_000L;
    private static final int MAX_CACHE_SIZE = 4096;

    /** @param around which chunks within reach were loaded when it was worked out */
    private record Entry(byte[] data, long expiresAtNanos, long around, long madeAtNanos) {}

    private static final Object CACHE_LOCK = new Object();
    private static final Long2ObjectLinkedOpenHashMap<Entry> CHUNK_CACHE = new Long2ObjectLinkedOpenHashMap<>(512);
    private static final Long2FloatOpenHashMap CLIENT_LAKE_CACHE = new Long2FloatOpenHashMap();

    static {
        CLIENT_LAKE_CACHE.defaultReturnValue(1.0f);
    }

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

    public static float getMaxLakeReduction() {
        return maxLakeReduction;
    }

    public static void setMaxLakeReduction(double reduction) {
        maxLakeReduction = (float) Math.clamp(reduction, 0.90, 1.00);
        clearCache();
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
        CoastalWaveField.clearCache();
        LakeEnclosureScheduler.clear();
        synchronized (CACHE_LOCK) {
            CHUNK_CACHE.clear();
            COLUMNS.clear();
            INLAND.clear();
            LAND_CACHE.clear();
            CLIENT_LAKE_CACHE.clear();
            cacheEpoch++;
        }
    }

    public static void clearClientLakeEnclosures() {
        synchronized (CACHE_LOCK) {
            CLIENT_LAKE_CACHE.clear();
        }
    }

    /* =========================================================================
     * 1. Biome & Open Ocean Verification
     * ========================================================================= */

    private static final MethodHandle LEVEL_SLICE_LEVEL_GETTER;
    private static final MethodHandle LEVEL_SLICE_BIOME_GETTER;
    static {
        MethodHandle levelGetter = null;
        MethodHandle biomeGetter = null;
        try {
            Class<?> cls = Class.forName("net.caffeinemc.mods.sodium.client.world.LevelSlice");
            Field f = cls.getDeclaredField("level");
            f.setAccessible(true);
            levelGetter = MethodHandles.lookup().unreflectGetter(f);
            Method m = cls.getMethod("getBiomeFabric", BlockPos.class);
            biomeGetter = MethodHandles.lookup().unreflect(m);
        } catch (Throwable ignored) {}
        LEVEL_SLICE_LEVEL_GETTER = levelGetter;
        LEVEL_SLICE_BIOME_GETTER = biomeGetter;
    }

    public static Level getLevel(BlockGetter getter) {
        if (getter instanceof Level l) {
            return l;
        }
        if (getter != null && LEVEL_SLICE_LEVEL_GETTER != null
                && LEVEL_SLICE_LEVEL_GETTER.type().parameterType(0).isInstance(getter)) {
            try {
                Object obj = LEVEL_SLICE_LEVEL_GETTER.invoke(getter);
                if (obj instanceof Level l) {
                    return l;
                }
            } catch (Throwable ignored) {}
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

    public static boolean isLoaded(BlockGetter getter, int x, int z) {
        int cx = x >> 4;
        int cz = z >> 4;
        Level l = getLevel(getter);
        if (l != null) {
            try {
                return l.getChunkSource().hasChunk(cx, cz);
            } catch (Throwable ignored) {}
        }
        if (getter instanceof LevelReader lr) {
            return lr.hasChunk(cx, cz);
        }
        return true;
    }

    public static Holder<Biome> getBiomeSafely(BlockGetter level, BlockPos pos) {
        if (level == null || pos == null) {
            return null;
        }
        try {
            Holder<Biome> biome = null;
            if (LEVEL_SLICE_BIOME_GETTER != null
                    && LEVEL_SLICE_BIOME_GETTER.type().parameterType(0).isInstance(level)) {
                try {
                    Object b = LEVEL_SLICE_BIOME_GETTER.invoke(level, pos);
                    if (b instanceof Holder<?> h) {
                        //noinspection unchecked
                        biome = (Holder<Biome>) h;
                    }
                } catch (Throwable ignored) {}
            }
            if (biome == null && level instanceof LevelReader lr) {
                try {
                    biome = lr.getBiome(pos);
                } catch (Throwable ignored) {}
            }
            if (biome == null) {
                Level l = getLevel(level);
                if (l != null && isLoaded(l, pos.getX(), pos.getZ())) {
                    try {
                        biome = l.getBiome(pos);
                    } catch (Throwable ignored) {}
                }
            }
            return biome;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Strictly verifies if the biome is an ocean biome (IS_OCEAN, IS_DEEP_OCEAN, c:is_ocean,
     * or contains 'ocean' in resource path). Excludes beaches, rivers, and shores.
     */
    public static boolean isStrictOceanBiome(Holder<Biome> biome) {
        if (biome == null) {
            return false;
        }
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN) || biome.is(C_OCEAN)) {
            return true;
        }
        ResourceLocation key = biome.unwrapKey().map(ResourceKey::location).orElse(null);
        return key != null && key.getPath().contains("ocean");
    }

    /**
     * Strictly verifies if (level, pos) is an ocean biome. Excludes beaches, rivers, and shores.
     */
    public static boolean isStrictOceanBiome(BlockGetter level, BlockPos pos) {
        return isStrictOceanBiome(getBiomeSafely(level, pos));
    }

    public static boolean isOceanBiome(BlockGetter level, BlockPos pos) {
        Holder<Biome> biome = getBiomeSafely(level, pos);
        if (biome == null) {
            return false;
        }
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN) || biome.is(BiomeTags.IS_BEACH)) {
            return true;
        }
        ResourceLocation key = biome.unwrapKey().map(ResourceKey::location).orElse(null);
        if (key != null) {
            String path = key.getPath();
            if (path.contains("ocean") || path.contains("beach") || path.contains("shore") || path.contains("river")) {
                return true;
            }
        }
        return biome.is(C_OCEAN);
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
        return true;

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

    public static boolean isOpenOceanWaterSurface(BlockGetter level, int x, int y, int z) {
        if (level == null) {
            return false;
        }
        int seaY = (int) Math.round(GerstnerOcean.getSeaLevel());
        if (y < seaY - 3 || y > seaY || !isLoaded(level, x, z)) {
            return false;
        }
        BlockPos.MutableBlockPos pos = THREAD_POS.get();
        pos.set(x, y, z);
        if (isInSubLevel(level, pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        FluidState fluid = state.getFluidState();
        if (!fluid.is(FluidTags.WATER) || !canReplaceWaterSurface(state)) {
            return false;
        }
        return getWaveFactor(level, x + 0.5, z + 0.5) > 0.0f;
    }

    public static boolean isOpenOceanWaterSurface(BlockGetter level, BlockPos pos) {
        if (level == null || pos == null) {
            return false;
        }
        return isOpenOceanWaterSurface(level, pos.getX(), pos.getY(), pos.getZ());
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

        byte[] chunkData = getChunkFactors(level, chunkX, chunkZ, dimensionSalt(level));
        int val = chunkData[((bz & 15) << 4) | (bx & 15)] & 0xFF;
        float shore = val / 255.0f;
        if (shore <= 0.0f) {
            return 0.0f;
        }

        return shore * getMacroEnclosureFactor(level, x, z);
    }

    private static byte[] getChunkFactors(BlockGetter level, int chunkX, int chunkZ, long salt) {
        long chunkKey = (((long) chunkX) << 32) ^ (chunkZ & 0xFFFFFFFFL) ^ (salt * 0x9E3779B97F4A7C15L);
        long now = System.nanoTime();

        ThreadChunkCache local = LOCAL_CHUNK.get();
        if (local.epoch == cacheEpoch && local.chunkKey == chunkKey && now < local.expiresAtNanos) return local.data;
        Entry entry;
        synchronized (CACHE_LOCK) {
            entry = CHUNK_CACHE.getAndMoveToLast(chunkKey);
        }
        if (entry == null || now >= entry.expiresAtNanos()) {
            // The thread that draws never stops for this while an older answer will do. Its own tick renews them, a few at a time.
            if (Thread.currentThread() == patient && (entry != null || !urgent(chunkX, chunkZ))) {
                if (WAITING.size() < MAX_CACHE_SIZE) WAITING.add(ChunkPos.asLong(chunkX, chunkZ));
                return entry != null ? entry.data() : ALL_ZERO;
            }
            entry = renew(level, chunkX, chunkZ, chunkKey, entry, now);
        }
        local.epoch = cacheEpoch;
        local.chunkKey = chunkKey;
        local.data = entry.data();
        local.expiresAtNanos = entry.expiresAtNanos();
        return entry.data();
    }

    private static Entry renew(BlockGetter level, int chunkX, int chunkZ, long chunkKey, Entry old, long now) {
        long around = loadedAround(level, chunkX, chunkZ);
        boolean complete = around == ALL_AROUND;
        byte[] data;
        long made = now;
        if (old != null && !complete && old.around() == around && now - old.madeAtNanos() < STABLE_TTL_NANOS) {
            // Nothing arrived since. The edge of the loaded world stays unfinished for as long as nobody moves.
            data = old.data();
            made = old.madeAtNanos();
        } else {
            data = computeChunkFactors(level, chunkX, chunkZ, complete, chunkKey, now);
        }
        long ttl = complete ? STABLE_TTL_NANOS + ((chunkKey & 0x3FFL) * 4_000_000L) : PARTIAL_TTL_NANOS;
        Entry entry = new Entry(data, now + ttl, around, made);
        synchronized (CACHE_LOCK) {
            while (CHUNK_CACHE.size() >= MAX_CACHE_SIZE) CHUNK_CACHE.removeFirst();
            CHUNK_CACHE.putAndMoveToLast(chunkKey, entry);
        }
        return entry;
    }

    /** The thread that draws the game, and the chunks whose answer it wants to be renewed. */
    private static volatile Thread patient;
    private static final it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet WAITING = new it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet();
    private static int eyeX, eyeZ;
    private static final int RENEWALS_PER_TICK = 6;

    /** Right around the player the water must answer at once: they swim in it. */
    private static boolean urgent(int chunkX, int chunkZ) {
        return Math.abs(chunkX - eyeX) <= 2 && Math.abs(chunkZ - eyeZ) <= 2;
    }

    /** Called once per client tick from the thread that draws. The nearest chunks go first. */
    public static void renewClient(Level level, double x, double z) {
        patient = level == null ? null : Thread.currentThread();
        if (level == null) { WAITING.clear(); return; }
        eyeX = Mth.floor(x) >> 4;
        eyeZ = Mth.floor(z) >> 4;
        if (WAITING.isEmpty()) return;
        long salt = dimensionSalt(level), now = System.nanoTime();
        for (int done = 0; done < RENEWALS_PER_TICK && !WAITING.isEmpty(); done++) {
            long best = 0;
            int nearest = Integer.MAX_VALUE;
            for (var it = WAITING.iterator(); it.hasNext();) {
                long key = it.nextLong();
                int dx = ChunkPos.getX(key) - eyeX, dz = ChunkPos.getZ(key) - eyeZ, d = dx * dx + dz * dz;
                if (d < nearest) { nearest = d; best = key; }
            }
            WAITING.remove(best);
            int cx = ChunkPos.getX(best), cz = ChunkPos.getZ(best);
            if (!isLoaded(level, cx << 4, cz << 4)) continue;
            long key = (((long) cx) << 32) ^ (cz & 0xFFFFFFFFL) ^ (salt * 0x9E3779B97F4A7C15L);
            Entry old;
            synchronized (CACHE_LOCK) { old = CHUNK_CACHE.get(key); }
            if (old == null || now >= old.expiresAtNanos()) renew(level, cx, cz, key, old, now);
        }
    }

    /** Fill one frame's foam grid from the same per-chunk shore cache as the scalar path. */
    static void fillClientWaveFactors(Level level, int x, int z, float[][] factors, float[][] amplitudes) {
        int endX = x + FoamField.GRID_SIZE;
        int endZ = z + FoamField.GRID_SIZE;
        int macroX = (x - 8) >> 4;
        int macroZ = (z - 8) >> 4;
        int macroEndX = ((endX - 9) >> 4) + 1;
        int macroEndZ = ((endZ - 9) >> 4) + 1;
        synchronized (CACHE_LOCK) {
            for (int cx = macroX; cx <= macroEndX; cx++) {
                for (int cz = macroZ; cz <= macroEndZ; cz++) {
                    amplitudes[cx - macroX][cz - macroZ] = CLIENT_LAKE_CACHE.get(ChunkPos.asLong(cx, cz));
                }
            }
        }

        long salt = dimensionSalt(level);
        for (int cx = x >> 4; cx <= (endX - 1) >> 4; cx++) {
            int fromX = Math.max(x, cx << 4);
            int toX = Math.min(endX - 1, (cx << 4) + 15);
            for (int cz = z >> 4; cz <= (endZ - 1) >> 4; cz++) {
                int fromZ = Math.max(z, cz << 4);
                int toZ = Math.min(endZ - 1, (cz << 4) + 15);
                if (!isLoaded(level, fromX, fromZ)) {
                    for (int wx = fromX; wx <= toX; wx++) {
                        java.util.Arrays.fill(factors[wx - x], fromZ - z, toZ - z + 1, 0.0f);
                    }
                    continue;
                }
                byte[] chunk = getChunkFactors(level, cx, cz, salt);
                for (int wx = fromX; wx <= toX; wx++) {
                    float[] row = factors[wx - x];
                    int mx = ((wx - 8) >> 4) - macroX;
                    float tx = ((wx - 8) & 15) / 16.0f;
                    float[] west = amplitudes[mx], east = amplitudes[mx + 1];
                    for (int wz = fromZ; wz <= toZ; wz++) {
                        int shore = chunk[((wz & 15) << 4) | (wx & 15)] & 0xFF;
                        row[wz - z] = shore == 0 ? 0.0f : blendClientWaveFactor(shore, wz, macroZ, tx, west, east);
                    }
                }
            }
        }
    }

    private static float blendClientWaveFactor(int shore, int wz, int macroZ, float tx, float[] west, float[] east) {
        int mz = ((wz - 8) >> 4) - macroZ;
        float tz = ((wz - 8) & 15) / 16.0f;
        float macro = EnclosureMath.interpolateBilinear(west[mz], east[mz], west[mz + 1], east[mz + 1], tx, tz);
        return (shore / 255.0f) * macro;
    }

    /**
     * Stores received lake enclosure amplitudes from the server into the client-side cache.
     */
    public static void putClientLakeEnclosures(long[] keys, byte[] amplitudes) {
        if (keys == null || amplitudes == null) {
            return;
        }
        int len = Math.min(keys.length, amplitudes.length);
        synchronized (CACHE_LOCK) {
            for (int i = 0; i < len; i++) {
                CLIENT_LAKE_CACHE.put(keys[i], EnclosureMath.byteToFactor(amplitudes[i]));
            }
        }
    }

    /**
     * Looks up the client-side cached lake amplitude for chunk (chunkX, chunkZ). Default 1.0f.
     */
    public static float getClientLakeAmplitude(int chunkX, int chunkZ) {
        long key = ChunkPos.asLong(chunkX, chunkZ);
        synchronized (CACHE_LOCK) {
            return CLIENT_LAKE_CACHE.get(key);
        }
    }

    /**
     * Reads the server amplitude or queues it for the next tick. Default 1.0f.
     */
    public static float getServerLakeAmplitude(ServerLevel level, int chunkX, int chunkZ) {
        return LakeEnclosureScheduler.amplitude(level, chunkX, chunkZ);
    }

    /**
     * Returns the lake amplitude for chunk (chunkX, chunkZ) depending on client vs server environment.
     */
    public static float getLakeAmplitude(BlockGetter level, int chunkX, int chunkZ) {
        Level world = getLevel(level);
        if (world instanceof ServerLevel serverLevel) {
            return getServerLakeAmplitude(serverLevel, chunkX, chunkZ);
        }
        return getClientLakeAmplitude(chunkX, chunkZ);
    }

    private static final ThreadLocal<float[]> CORNERS = ThreadLocal.withInitial(() -> new float[4]);

    /**
     * Evaluates the macro water body enclosure factor at world coordinates (x, z)
     * using bilinear interpolation across the 4 surrounding chunk centers.
     */
    public static float getMacroEnclosureFactor(BlockGetter level, double x, double z) {
        double shiftedX = x - 8.0;
        double shiftedZ = z - 8.0;
        int c0x = (int) Math.floor(shiftedX / 16.0);
        int c0z = (int) Math.floor(shiftedZ / 16.0);

        float tx = (float) ((shiftedX - c0x * 16.0) / 16.0);
        float tz = (float) ((shiftedZ - c0z * 16.0) / 16.0);
        tx = Math.clamp(tx, 0.0f, 1.0f);
        tz = Math.clamp(tz, 0.0f, 1.0f);

        if (getLevel(level) instanceof ServerLevel server) {
            float[] near = CORNERS.get();
            LakeEnclosureScheduler.corners(server, c0x, c0z, near);
            return EnclosureMath.interpolateBilinear(near[0], near[1], near[2], near[3], tx, tz);
        }
        float c00 = getLakeAmplitude(level, c0x, c0z);
        float c10 = getLakeAmplitude(level, c0x + 1, c0z);
        float c01 = getLakeAmplitude(level, c0x, c0z + 1);
        float c11 = getLakeAmplitude(level, c0x + 1, c0z + 1);

        return EnclosureMath.interpolateBilinear(c00, c10, c01, c11, tx, tz);
    }

    /* =========================================================================
     * 4. Coastal wave refraction (nearest valid land, cached per 8x8 cell)
     * ========================================================================= */

    private static final int REFRACTION_CELL_SHIFT = 3;
    private static final long NO_LAND = Long.MIN_VALUE;
    private static final long REFRACTION_TTL_NANOS = 5_000_000_000L;

    private record LandEntry(long packedLand, long expiresAtNanos) {}

    private static final Long2ObjectLinkedOpenHashMap<LandEntry> LAND_CACHE = new Long2ObjectLinkedOpenHashMap<>(256);

    /**
     * Wave travel direction at (x, z), bent towards the nearest valid solid land (cluster of at least
     * {@link WaterEnclosureDetector#MIN_CLUSTER_SIZE} blocks) within the configured radius.
     * Open ocean returns the pure global wave travel direction (opposite the wind vector).
     */
    public static CoastalRefractionMath.RefractedDirection getRefractedWaveDirection(BlockGetter level, double x, double z) {
        OceanConfig cfg = com.toin.piratesableseas.ocean.RegionalSea.config(x,z);
        double travelX = -cfg.windDirX();
        double travelZ = -cfg.windDirZ();
        double radius = com.toin.piratesableseas.SableSeasConfig.Resolved.coastalRefractionRadius();
        if (level == null || !com.toin.piratesableseas.SableSeasConfig.Resolved.enableCoastalRefraction()
                || !isLoaded(level, Mth.floor(x), Mth.floor(z))) {
            return new CoastalRefractionMath.RefractedDirection(travelX, travelZ, 0.0, -1.0);
        }

        int cellX = Mth.floor(x) >> REFRACTION_CELL_SHIFT;
        int cellZ = Mth.floor(z) >> REFRACTION_CELL_SHIFT;
        long key = (((long) cellX) << 32) ^ (cellZ & 0xFFFFFFFFL) ^ (dimensionSalt(level) * 0x9E3779B97F4A7C15L);
        long now = System.nanoTime();

        long packed;
        synchronized (CACHE_LOCK) {
            LandEntry e = LAND_CACHE.getAndMoveToLast(key);
            packed = (e != null && now < e.expiresAtNanos()) ? e.packedLand() : Long.MAX_VALUE;
        }
        if (packed == Long.MAX_VALUE) {
            packed = findNearestLand(level,
                    (cellX << REFRACTION_CELL_SHIFT) + 4, (cellZ << REFRACTION_CELL_SHIFT) + 4, radius + 6.0);
            synchronized (CACHE_LOCK) {
                while (LAND_CACHE.size() >= MAX_CACHE_SIZE) {
                    LAND_CACHE.removeFirst();
                }
                LAND_CACHE.putAndMoveToLast(key, new LandEntry(packed, now + REFRACTION_TTL_NANOS));
            }
        }
        if (packed == NO_LAND) {
            return new CoastalRefractionMath.RefractedDirection(travelX, travelZ, 0.0, -1.0);
        }

        double dx = (int) (packed >> 32) + 0.5 - x;
        double dz = (int) packed + 0.5 - z;
        double dist = Math.hypot(dx, dz);
        if (dist < 1e-6) {
            return new CoastalRefractionMath.RefractedDirection(travelX, travelZ, 0.0, dist);
        }
        return CoastalRefractionMath.computeRefractedDirection(travelX, travelZ, dx / dist, dz / dist, dist, radius);
    }

    private static long findNearestLand(BlockGetter level, int centerX, int centerZ, double scanRadius) {
        int seaY = (int) Math.round(GerstnerOcean.getSeaLevel()) - 1;
        int r = (int) Math.ceil(scanRadius);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        EnclosureMath.SolidGridQuery query = (qx, qz) -> {
            if (!isLoaded(level, qx, qz)) {
                return false;
            }
            pos.set(qx, seaY, qz);
            BlockState st = level.getBlockState(pos);
            return st.blocksMotion() && !st.getFluidState().is(FluidTags.WATER);
        };

        double bestSq = scanRadius * scanRadius;
        long best = NO_LAND;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double sq = (double) dx * dx + (double) dz * dz;
                if (sq >= bestSq) {
                    continue;
                }
                int wx = centerX + dx;
                int wz = centerZ + dz;
                if (!query.isSolid(wx, wz) || !isGroundedLand(level, wx, wz, seaY, pos)
                        || !EnclosureMath.hasConnectedCluster(query, wx, wz, WaterEnclosureDetector.MIN_CLUSTER_SIZE)) {
                    continue;
                }
                bestSq = sq;
                best = (((long) wx) << 32) | (wz & 0xFFFFFFFFL);
            }
        }
        return best;
    }

    /** Solid at seaY - 1 and resting on a ground block somewhere below (down to the seabed scan limit). */
    private static boolean isGroundedLand(BlockGetter level, int x, int z, int seaY, BlockPos.MutableBlockPos pos) {
        for (int depth = 1; depth <= WaterEnclosureDetector.MAX_DEPTH_SCAN; depth++) {
            pos.set(x, seaY - depth, z);
            BlockState st = level.getBlockState(pos);
            if (WaterEnclosureDetector.isGroundBlock(st)) {
                return true;
            }
            if (!st.blocksMotion()) {
                return false;
            }
        }
        return false;
    }

    private static long dimensionSalt(BlockGetter level) {
        Level l = getLevel(level);
        if (l != null) {
            return l.dimension().location().hashCode() + 1L;
        }
        return 0L;
    }

    /** One bit for each chunk within reach that is there, and all of them for {@link #ALL_AROUND}. */
    private static long loadedAround(BlockGetter level, int chunkX, int chunkZ) {
        Level world = getLevel(level);
        BlockGetter from = world != null ? world : level;
        int reach = Mth.ceil(Math.ceil(falloffRadius) / 16.0), bit = 0;
        long around = 0;
        boolean all = true;
        for (int cx = -reach; cx <= reach; cx++)
            for (int cz = -reach; cz <= reach; cz++, bit++) {
                if (isLoaded(from, chunkX + cx << 4, chunkZ + cz << 4)) around ^= Long.rotateLeft(0x9E3779B97F4A7C15L, bit) ^ 1L << (bit & 63);
                else all = false;
            }
        return all ? ALL_AROUND : around == ALL_AROUND ? 1 : around;
    }
    private static final long ALL_AROUND = Long.MIN_VALUE;

    /**
     * What the columns of one chunk mean for the waves in and around it. Nine chunks ask for each of them.
     * @param contact solid coast, one bit per column: no water at seaY-1, or solid at seaY (blocks higher above the water do not flatten it)
     * @param roof null under open sky, else the gap under the lowest thing over each column, as a distance
     */
    private record Columns(long[] contact, float[] roof, long madeAtNanos) {
        boolean contact(int x, int z) { return contact != null && (contact[x >> 2] >>> ((x & 3) << 4 | z) & 1) != 0; }
    }
    private static final long COLUMNS_TTL_NANOS = 7_000_000_000L;
    private static final Long2ObjectLinkedOpenHashMap<Columns> COLUMNS = new Long2ObjectLinkedOpenHashMap<>(512);
    /** Chunks with no ocean in or around them. Biomes stay, the water in them may not. */
    private static final it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet INLAND = new it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet(512);

    private static Columns columns(BlockGetter level, int chunkX, int chunkZ, long salt, long now) {
        long key = (((long) chunkX) << 32) ^ (chunkZ & 0xFFFFFFFFL) ^ (salt * 0x9E3779B97F4A7C15L);
        synchronized (CACHE_LOCK) {
            Columns known = COLUMNS.getAndMoveToLast(key);
            if (known != null && now - known.madeAtNanos() < COLUMNS_TTL_NANOS) return known;
        }
        BlockGetter column = stored(level, chunkX, chunkZ);
        if (column == null) return null;
        Columns fresh = scan(level, column, chunkX << 4, chunkZ << 4, now);
        synchronized (CACHE_LOCK) {
            while (COLUMNS.size() >= MAX_CACHE_SIZE) COLUMNS.removeFirst();
            COLUMNS.putAndMoveToLast(key, fresh);
        }
        return fresh;
    }

    private static Columns scan(BlockGetter level, BlockGetter column, int originX, int originZ, long now) {
        int seaY = (int) Math.round(GerstnerOcean.getSeaLevel());
        BlockPos.MutableBlockPos pos = THREAD_POS.get();
        long[] contact = null;
        float[] roof = null;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int wx = originX + x, wz = originZ + z;
                boolean solid = !column.getFluidState(pos.set(wx, seaY - 1, wz)).is(FluidTags.WATER);
                if (!solid) {
                    BlockState above = column.getBlockState(pos.set(wx, seaY, wz));
                    solid = !above.isAir() && above.blocksMotion() && !above.getFluidState().is(FluidTags.WATER);
                }
                if (solid) {
                    if (contact == null) contact = new long[4];
                    contact[x >> 2] |= 1L << ((x & 3) << 4 | z);
                    continue;
                }
                float clear = clearance(level, column, wx, seaY, wz, pos);
                if (clear < SHELTER_HEIGHT) {
                    if (roof == null) {
                        roof = new float[256];
                        java.util.Arrays.fill(roof, SHELTER_REACH);
                    }
                    // Expressed as distance so the same transform spreads it smoothly around the structure.
                    roof[x << 4 | z] = clear / SHELTER_HEIGHT * SHELTER_REACH;
                }
            }
        }
        return new Columns(contact, roof, now);
    }

    private static boolean oceanNear(BlockGetter level, BlockGetter queryLevel, int originX, int originZ, int seaY) {
        BlockPos.MutableBlockPos pos = THREAD_POS.get();
        // Biome probe across the chunk; if not found inside, check the surrounding 2-chunk radius
        for (int px = 0; px <= 16; px += 4)
            for (int pz = 0; pz <= 16; pz += 4)
                if (ocean(level, queryLevel, pos.set(originX + Math.min(15, px), seaY - 1, originZ + Math.min(15, pz)))) return true;
        for (int px = -16; px <= 32; px += 16)
            for (int pz = -16; pz <= 32; pz += 16)
                if (ocean(level, queryLevel, pos.set(originX + px, seaY - 1, originZ + pz))) return true;
        return false;
    }

    private static boolean ocean(BlockGetter level, BlockGetter queryLevel, BlockPos pos) {
        return isOceanBiome(level, pos) || queryLevel != level && isOceanBiome(queryLevel, pos);
    }

    private static byte[] computeChunkFactors(BlockGetter level, int chunkX, int chunkZ, boolean complete, long chunkKey, long now) {
        int originX = chunkX << 4;
        int originZ = chunkZ << 4;
        int seaY = (int) Math.round(GerstnerOcean.getSeaLevel());
        double falloff = falloffRadius;
        int scanDist = (int) Math.ceil(falloff);

        Level world = getLevel(level);
        BlockGetter queryLevel = (world != null) ? world : level;
        BlockPos.MutableBlockPos pos = THREAD_POS.get();

        boolean inland;
        synchronized (CACHE_LOCK) { inland = INLAND.contains(chunkKey); }
        if (!inland && !oceanNear(level, queryLevel, originX, originZ, seaY)) {
            inland = true;
            if (complete) synchronized (CACHE_LOCK) {
                if (INLAND.size() >= MAX_CACHE_SIZE) INLAND.removeFirstLong();
                INLAND.add(chunkKey);
            }
        }
        if (inland) {
            // Failsafe: if water is present across the probe lattice at sea level in the Overworld, treat as ocean
            int waterProbes = 0;
            var column = stored(queryLevel, chunkX, chunkZ);
            for (int px = 0; px <= 16 && column != null; px += 4)
                for (int pz = 0; pz <= 16; pz += 4)
                    if (column.getFluidState(pos.set(originX + Math.min(15, px), seaY - 1, originZ + Math.min(15, pz))).is(FluidTags.WATER)) waterProbes++;
            if (waterProbes < 15) return ALL_ZERO;
        }

        // Contact mask around (and slightly beyond) the chunk
        int size = 16 + 2 * scanDist, reach = Mth.ceil(scanDist / 16.0), span = 2 * reach + 1;
        Columns[] near = new Columns[span * span];
        boolean anyContact = false, anyRoof = false;
        long salt = dimensionSalt(level);
        for (int cx = 0; cx < span; cx++)
            for (int cz = 0; cz < span; cz++) {
                Columns c = columns(queryLevel, chunkX + cx - reach, chunkZ + cz - reach, salt, now);
                near[cx * span + cz] = c;
                if (c == null) continue;
                anyContact |= c.contact() != null;
                anyRoof |= c.roof() != null;
            }

        // Fast path: if no contact anywhere in mask, open ocean is guaranteed 100% full waves
        if (!anyContact && !anyRoof) return ALL_ONE;

        float INF = 1e6f;
        float[] dist = new float[size * size], roof = null;
        if (anyRoof) roof = new float[size * size];
        int edge = reach * 16 - scanDist;
        for (int mx = 0; mx < size; mx++) {
            int ax = mx + edge;
            for (int mz = 0; mz < size; mz++) {
                int az = mz + edge;
                Columns c = near[(ax >> 4) * span + (az >> 4)];
                dist[mx * size + mz] = c != null && c.contact(ax & 15, az & 15) ? 0 : INF;
                if (roof != null) roof[mx * size + mz] = c == null || c.roof() == null ? SHELTER_REACH : c.roof()[(ax & 15) << 4 | az & 15];
            }
        }

        double curFlat = flatRadius;
        double curBlend = blendWidth;
        double curMin = minFactor;

        spread(dist, size);
        if (roof != null) spread(roof, size);

        byte[] factors = new byte[256];
        for (int lz = 0; lz < 16; lz++) {
            for (int lx = 0; lx < 16; lx++) {
                int idx = (lz << 4) | lx;
                int cmx = lx + scanDist;
                int cmz = lz + scanDist;
                float d = dist[cmx * size + cmz];
                float factor = shoreFactorForDistance(d, curFlat, curBlend, curMin, falloff);
                if (roof != null) factor = Math.min(factor, Math.min(1, roof[cmx * size + cmz] / SHELTER_REACH));
                int bVal = (int) Math.round(factor * 255.0);
                if (bVal == 0 && factor > 0.0f) {
                    bVal = 1;
                }
                factors[idx] = (byte) Math.clamp(bVal, 0, 255);
            }
        }

        return ALL_ONE_IF_UNIFORM(factors);
    }

    /** Two-pass chamfer distance transform, in place. */
    private static void spread(float[] dist, int size) {
        final float W_ORTHO = 1.0f, W_DIAG = 1.4142f;
        // Forward pass: propagate from top-left to bottom-right
        for (int mx = 0; mx < size; mx++) {
            int rowBase = mx * size;
            int prevRowBase = (mx - 1) * size;
            for (int mz = 0; mz < size; mz++) {
                float d = dist[rowBase + mz];
                if (d == 0.0f) {
                    continue;
                }
                if (mx > 0) {
                    if (mz > 0) {
                        float v = dist[prevRowBase + mz - 1] + W_DIAG;
                        if (v < d) d = v;
                    }
                    float v = dist[prevRowBase + mz] + W_ORTHO;
                    if (v < d) d = v;
                    if (mz + 1 < size) {
                        float v2 = dist[prevRowBase + mz + 1] + W_DIAG;
                        if (v2 < d) d = v2;
                    }
                }
                if (mz > 0) {
                    float v = dist[rowBase + mz - 1] + W_ORTHO;
                    if (v < d) d = v;
                }
                dist[rowBase + mz] = d;
            }
        }

        // Backward pass: propagate from bottom-right to top-left
        for (int mx = size - 1; mx >= 0; mx--) {
            int rowBase = mx * size;
            int nextRowBase = (mx + 1) * size;
            for (int mz = size - 1; mz >= 0; mz--) {
                float d = dist[rowBase + mz];
                if (d == 0.0f) {
                    continue;
                }
                if (mx + 1 < size) {
                    if (mz + 1 < size) {
                        float v = dist[nextRowBase + mz + 1] + W_DIAG;
                        if (v < d) d = v;
                    }
                    float v = dist[nextRowBase + mz] + W_ORTHO;
                    if (v < d) d = v;
                    if (mz > 0) {
                        float v2 = dist[nextRowBase + mz - 1] + W_DIAG;
                        if (v2 < d) d = v2;
                    }
                }
                if (mz + 1 < size) {
                    float v = dist[rowBase + mz + 1] + W_ORTHO;
                    if (v < d) d = v;
                }
                dist[rowBase + mz] = d;
            }
        }
    }

    /** Structures closer to the water than this lower the waves beneath them, in proportion to the gap. */
    static final float SHELTER_HEIGHT = 8;
    /** Blocks needed to return from a sheltered column to full waves. */
    static final float SHELTER_REACH = 12;

    /**
     * The blocks as saved. On the client, Level.getFluidState finds no water inside a hull, and the ship would count as
     * land and flatten the sea there until the cache expires.
     */
    private static BlockGetter stored(BlockGetter level, int chunkX, int chunkZ) {
        if (!isLoaded(level, chunkX << 4, chunkZ << 4)) return null;
        return level instanceof LevelReader reader ? reader.getChunkForCollisions(chunkX, chunkZ) : level;
    }

    /** Height of the lowest solid shape over a water column, above the still surface. */
    private static float clearance(BlockGetter level, BlockGetter column, int x, int seaY, int z, BlockPos.MutableBlockPos pos) {
        int top = seaY + (int) SHELTER_HEIGHT;
        if (column instanceof net.minecraft.world.level.chunk.ChunkAccess chunk)
            top = Math.min(top, chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x & 15, z & 15) + 1);
        for (int y = seaY; y < top; y++) {
            BlockState state = column.getBlockState(pos.set(x, y, z));
            if (state.isAir()) continue;
            var shape = state.getCollisionShape(level, pos);
            if (!shape.isEmpty()) return (float) Math.max(0, y - seaY + shape.min(net.minecraft.core.Direction.Axis.Y));
        }
        return SHELTER_HEIGHT;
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
