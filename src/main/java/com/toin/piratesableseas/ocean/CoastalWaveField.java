package com.toin.piratesableseas.ocean;

import com.toin.piratesableseas.network.CoastalWaveSyncPayload;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.network.PacketDistributor;

/** Bounded server terrain prepass and lookup-only client/physics coastal field. */
public final class CoastalWaveField {

    /** Room for a full server: every player sails with a coast of their own. */
    private static final int MAX_CACHE_SIZE = 12288;
    /** Edits, loads and unloads are all reported, so looking again is only a safety net. */
    private static final long STABLE_TTL_NANOS = 120_000_000_000L;
    private static final long ENCLOSURE_TTL_NANOS = 60_000_000_000L;
    private static final long PARTIAL_TTL_NANOS = 750_000_000L;
    private static final int LAND_TTL_TICKS = 100;
    /** A finished field stays good until somebody changes the coast, which is announced at once. */
    private static final int COMPLETE_TTL_TICKS = 600;
    private static final int REBUILD_TICKS = 2400;
    private static final int RAW_CHUNKS_PER_TICK = 4;
    private static final int FIELDS_PER_TICK = 2;
    private static final int HALO = CoastalWaveMath.SEARCH_RADIUS + 9;
    private static final int WATER = 1;
    private static final int BASE = 2;
    private static final int SUPPORT = 4;
    private static final int AMBIGUOUS = 128;
    private static final int VALID = 256;
    private static final int HEIGHT_MASK = 15 << 3;
    private static final int UNKNOWN_NODE = CoastalWaveMath.pack(CoastalWaveMath.SEARCH_RADIUS,
            CoastalWaveMath.UNKNOWN, 0.0);
    private static final int[] NO_NODES = new int[0];
    private static final Map<Level, State> STATES = new WeakHashMap<>();

    /** @param stamp changes only when the blocks do */
    private record Terrain(short[] flags, byte[] supportDepth, byte[] waterDepth, long expiresAtNanos, long stamp, boolean open) {
        Terrain(short[] flags, byte[] supportDepth, byte[] waterDepth, long expiresAtNanos, long stamp) {
            this(flags, supportDepth, waterDepth, expiresAtNanos, stamp, open(flags));
        }
        /** Water from edge to edge with nothing in it or over it. */
        private static boolean open(short[] flags) {
            for (short f : flags) if (f != (WATER | VALID)) return false;
            return true;
        }
    }
    private record EnclosureEntry(float amplitude, long expiresAtNanos) {}
    private record Snapshot(int[] nodes, long revision, long activeFrom, long expiresAt,
                            boolean complete, boolean hasWaves, long basis, long built) {
        Snapshot(int[] nodes, long revision, long activeFrom, long expiresAt, boolean complete, boolean hasWaves) {
            this(nodes, revision, activeFrom, expiresAt, complete, hasWaves, 0, 0);
        }
    }

    private static final class State implements CoastalWaveMath.GridQuery {
        final int seaLevel;
        final Long2ObjectLinkedOpenHashMap<Terrain> terrain = new Long2ObjectLinkedOpenHashMap<>();
        final Long2ObjectLinkedOpenHashMap<EnclosureEntry> coastalEnclosure = new Long2ObjectLinkedOpenHashMap<>();
        final Long2ObjectLinkedOpenHashMap<Snapshot> fields = new Long2ObjectLinkedOpenHashMap<>();
        final LongLinkedOpenHashSet rawQueue = new LongLinkedOpenHashSet();
        final LongLinkedOpenHashSet fieldQueue = new LongLinkedOpenHashSet();
        final LongLinkedOpenHashSet dirty = new LongLinkedOpenHashSet();
        final CoastalShoreCandidates candidates = new CoastalShoreCandidates();
        final int[] missingX = new int[100];
        final int[] missingZ = new int[100];
        final EnclosureMath.SolidGridQuery baseQuery = (x, z) -> (flags(x, z) & (VALID | BASE)) == (VALID | BASE);
        final EnclosureMath.SolidGridQuery supportQuery = (x, z) -> (flags(x, z) & (VALID | SUPPORT)) == (VALID | SUPPORT);
        final EnclosureMath.SolidGridQuery waterQuery = (x, z) ->
                (flags(x, z) & (VALID | WATER | AMBIGUOUS | HEIGHT_MASK)) == (VALID | WATER);
        long revision, stamps;
        int sweep;

        State(int seaLevel) {
            this.seaLevel = seaLevel;
        }

        int flags(int x, int z) {
            Terrain entry = terrain.get(ChunkPos.asLong(x >> 4, z >> 4));
            return entry == null ? 0 : entry.flags()[((z & 15) << 4) | (x & 15)];
        }

        int depth(int x, int z, boolean water) {
            Terrain entry = terrain.get(ChunkPos.asLong(x >> 4, z >> 4));
            return entry == null ? 0 : (water ? entry.waterDepth() : entry.supportDepth())[((z & 15) << 4) | (x & 15)];
        }

        int coastalWaterType(double x, double z, double tick) {
            int bx = (int) Math.floor(x);
            int bz = (int) Math.floor(z);
            Snapshot snapshot = fields.get(ChunkPos.asLong(bx >> 4, bz >> 4));
            if (snapshot == null || tick >= snapshot.expiresAt() || snapshot.nodes().length != 256) return CoastalWaveMath.UNKNOWN;
            int type = (snapshot.nodes()[((bz & 15) << 4) | (bx & 15)] >>> 13) & 3;
            return type;
        }

        @Override
        public long node(int x, int z, double tick) {
            Snapshot snapshot = fields.get(ChunkPos.asLong(x >> 4, z >> 4));
            if (snapshot == null || tick >= snapshot.expiresAt() || snapshot.nodes().length != 256) {
                return CoastalWaveMath.readyNode(UNKNOWN_NODE, 0.0f);
            }
            double fade = CoastalWaveMath.smooth(snapshot.activeFrom(), snapshot.activeFrom() + 8.0, tick)
                    * (1.0 - CoastalWaveMath.smooth(snapshot.expiresAt() - 10.0, snapshot.expiresAt(), tick));
            return CoastalWaveMath.readyNode(snapshot.nodes()[((z & 15) << 4) | (x & 15)], (float) fade);
        }

        @Override
        public double readinessDerivative(int x, int z, double tick) {
            Snapshot snapshot = fields.get(ChunkPos.asLong(x >> 4, z >> 4));
            if (snapshot == null || tick >= snapshot.expiresAt() || snapshot.nodes().length != 256) return 0.0;
            double a = CoastalWaveMath.smooth(snapshot.activeFrom(), snapshot.activeFrom() + 8.0, tick);
            double b = CoastalWaveMath.smooth(snapshot.expiresAt() - 10.0, snapshot.expiresAt(), tick);
            return 20.0 * (CoastalWaveMath.slope(snapshot.activeFrom(), snapshot.activeFrom() + 8.0, tick) * (1.0 - b)
                    - a * CoastalWaveMath.slope(snapshot.expiresAt() - 10.0, snapshot.expiresAt(), tick));
        }
    }

    private CoastalWaveField() {}

    private static State state(Level level, boolean create) {
        synchronized (STATES) {
            State state = STATES.get(level);
            if (state != null && state.seaLevel != level.getSeaLevel()) {
                STATES.remove(level);
                state = null;
            }
            if (state == null && create) {
                state = new State(level.getSeaLevel());
                STATES.put(level, state);
            }
            return state;
        }
    }

    public static void clearCache() {
        synchronized (STATES) {
            STATES.clear();
        }
    }

    public static void unload(Level level) {
        synchronized (STATES) {
            STATES.remove(level);
        }
    }

    /** Read-only diagnostics for the server command; never starts a scan. */
    public static String describe(Level level, double x, double z) {
        State state = level == null ? null : state(level, false);
        if (state == null) return "no coastal cache for this world";
        synchronized (state) {
            long key = ChunkPos.asLong(((int) Math.floor(x)) >> 4, ((int) Math.floor(z)) >> 4);
            Snapshot snapshot = state.fields.get(key);
            String field = snapshot == null ? "waiting" : snapshot.nodes().length == 0 ? "invalidated"
                    : snapshot.complete() ? "complete" : "partial";
            long left = snapshot == null ? 0 : Math.max(0, snapshot.expiresAt() - level.getGameTime());
            return "field=" + field + ", expires=" + left + " ticks, terrain queue=" + state.rawQueue.size()
                    + ", field queue=" + state.fieldQueue.size();
        }
    }

    /** No terrain reads, cache fills, task creation, or allocations on this path. */
    public static void sample(Level level, double x, double z, double tick, double amplitude,
                              double speedScale, double[] out) {
        State state = level == null || level.dimension() != Level.OVERWORLD ? null : state(level, false);
        if (state == null) {
            for (int i = 0; i < CoastalWaveMath.SAMPLE_SIZE; i++) out[i] = 0.0;
            return;
        }
        synchronized (state) {
            int type = state.coastalWaterType(x, z, tick);
            if (type == CoastalWaveMath.LOW_SHORE || type == CoastalWaveMath.HIGH_WALL) {
                CoastalWaveMath.sample(state, x, z, tick, amplitude, speedScale, out);
                // M18 contributes shore foam only. Preserve synchronized shoreline data
                // for foam/current consumers while existing ocean waves own the surface.
                for (int i = 0; i <= 4; i++) out[i] = 0.0;
                out[7] = 0.0;
                out[13] = type;
            } else {
                for (int i = 0; i < CoastalWaveMath.SAMPLE_SIZE; i++) out[i] = 0.0;
            }
        }
    }

    /** Shore foam and currents need the coastal geometry without evaluating the disabled surface contribution. */
    public static void sampleShore(Level level, double x, double z, double tick, double[] out) {
        if (!sampleShore(level, x, z, tick, out, false)) {
            Arrays.fill(out, 0, CoastalWaveMath.SAMPLE_SIZE, 0.0);
        }
    }

    /** One frame of integer mesh queries. Resolve the four-node stencil's chunks once,
     * including the negative-side halo. Snapshot arrays are immutable after publication. */
    public static final class MeshShore implements CoastalWaveMath.GridQuery {
        private final int[][] chunks;
        private final float[] readiness;
        private int startX, startZ, width;
        private double phase;

        public MeshShore(int maxWidth) {
            int span = (maxWidth + 30) / 16 + 1;
            chunks = new int[span * span][];
            readiness = new float[chunks.length];
        }

        public void capture(Level level, int x, int z, int count, double tick) {
            startX = (x - 1) >> 4;
            startZ = (z - 1) >> 4;
            width = ((z + count - 1) >> 4) - startZ + 1;
            int rows = ((x + count - 1) >> 4) - startX + 1;
            phase = tick;
            Arrays.fill(chunks, null);
            State source = level.dimension() == Level.OVERWORLD ? state(level, false) : null;
            if (source == null) return;
            synchronized (source) {
                for (int i = 0; i < rows; i++) for (int j = 0; j < width; j++) {
                    Snapshot s = source.fields.get(ChunkPos.asLong(startX + i, startZ + j));
                    if (s == null || tick >= s.expiresAt() || s.nodes().length != 256) continue;
                    int index = i * width + j;
                    chunks[index] = s.nodes();
                    readiness[index] = (float) (CoastalWaveMath.smooth(s.activeFrom(), s.activeFrom() + 8.0, tick)
                            * (1.0 - CoastalWaveMath.smooth(s.expiresAt() - 10.0, s.expiresAt(), tick)));
                }
            }
        }

        @Override public long node(int x, int z, double tick) {
            int index = ((x >> 4) - startX) * width + ((z >> 4) - startZ);
            int[] nodes = chunks[index];
            return nodes == null ? CoastalWaveMath.readyNode(UNKNOWN_NODE, 0)
                    : CoastalWaveMath.readyNode(nodes[((z & 15) << 4) | (x & 15)], readiness[index]);
        }

        public boolean sampleLowShore(int x, int z, double[] out) {
            if (((node(x, z, phase) >>> 13) & 3) != CoastalWaveMath.LOW_SHORE) return false;
            CoastalWaveMath.sampleShore(this, x, z, phase, out);
            out[13] = CoastalWaveMath.LOW_SHORE;
            return true;
        }
    }

    /** The ocean mesh uses only low shores for foam. A miss leaves the scratch output untouched. */
    public static boolean sampleLowShore(Level level, double x, double z, double tick, double[] out) {
        return sampleShore(level, x, z, tick, out, true);
    }

    private static boolean sampleShore(Level level, double x, double z, double tick, double[] out, boolean lowOnly) {
        State state = level == null || level.dimension() != Level.OVERWORLD ? null : state(level, false);
        if (state != null) {
            synchronized (state) {
                int type = state.coastalWaterType(x, z, tick);
                if (type == CoastalWaveMath.LOW_SHORE || (!lowOnly && type == CoastalWaveMath.HIGH_WALL)) {
                    CoastalWaveMath.sampleShore(state, x, z, tick, out);
                    out[13] = type;
                    return true;
                }
            }
        }
        return false;
    }

    public static void accept(Level level, CoastalWaveSyncPayload payload) {
        if (level == null || !level.isClientSide() || !level.dimension().location().equals(payload.dimension())
                || level.getSeaLevel() != payload.seaLevel()
                || (payload.nodes().length != 0 && payload.nodes().length != 256)) return;
        State state = state(level, true);
        synchronized (state) {
            Snapshot old = state.fields.get(payload.chunkKey());
            if (old != null && old.revision() >= payload.revision()) return;
            putBounded(state.fields, payload.chunkKey(), new Snapshot(payload.nodes(), payload.revision(),
                    payload.activeFrom(), payload.expiresAt(), true, true));
        }
    }

    public static void watch(ServerPlayer player, ServerLevel level, int chunkX, int chunkZ) {
        if (level.dimension() != Level.OVERWORLD) return;
        State state = state(level, true);
        synchronized (state) {
            // Interpolation at chunk edges also needs the adjacent authoritative nodes.
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    long key = ChunkPos.asLong(chunkX + dx, chunkZ + dz);
                    request(state, key, level.getGameTime(), false);
                    Snapshot snapshot = state.fields.get(key);
                    if (snapshot != null && snapshot.expiresAt() > level.getGameTime()) {
                        PacketDistributor.sendToPlayer(player, payload(level, key, snapshot));
                    }
                }
            }
        }
    }

    public static void terrainChanged(ServerLevel level, int chunkX, int chunkZ) {
        State state = state(level, false);
        if (state == null) return;
        long key = ChunkPos.asLong(chunkX, chunkZ);
        synchronized (state) {
            // Nobody has asked about this chunk. The decks of ships lie in such places too.
            if (state.terrain.containsKey(key)) addBounded(state.dirty, key, false);
        }
    }

    /** Runs on the owning server thread before entity physics, with fixed work limits. */
    public static void tick(ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD) return;
        State state = state(level, true);
        synchronized (state) {
            long tick = level.getGameTime();
            for (int i = 0; i < 8 && !state.dirty.isEmpty(); i++) {
                long key = state.dirty.removeFirstLong();
                Terrain known = state.terrain.get(key);
                LevelChunk edited = known == null ? null : level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
                if (edited == null) { state.terrain.remove(key); continue; }
                Terrain seen = scanChunk(level, state, edited, key);
                putBounded(state.terrain, key, seen);
                // A lever or a crop near the water leaves the coast as it was.
                if (seen.stamp() == known.stamp()) continue;
                state.coastalEnclosure.clear();
                int cx = ChunkPos.getX(key);
                int cz = ChunkPos.getZ(key);
                for (var it = state.fields.long2ObjectEntrySet().iterator(); it.hasNext();) {
                    var entry = it.next();
                    if (Math.abs(ChunkPos.getX(entry.getLongKey()) - cx) <= 4
                            && Math.abs(ChunkPos.getZ(entry.getLongKey()) - cz) <= 4
                            && entry.getValue().nodes().length != 0) {
                        Snapshot empty = new Snapshot(NO_NODES, ++state.revision, tick, tick + 15, false, false);
                        entry.setValue(empty);
                        send(level, entry.getLongKey(), empty);
                        addBounded(state.fieldQueue, entry.getLongKey(), true);
                    }
                }
            }
            int radius = Math.min(32, level.getServer().getPlayerList().getViewDistance());
            int side = radius * 2 + 1;
            for (ServerPlayer player : level.players()) {
                int pcx = player.chunkPosition().x;
                int pcz = player.chunkPosition().z;
                for (int i = 0; i < 16; i++) {
                    int index = Math.floorMod(state.sweep++, side * side);
                    request(state, ChunkPos.asLong(pcx + index % side - radius, pcz + index / side - radius), tick, false);
                }
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        request(state, ChunkPos.asLong(pcx + dx, pcz + dz), tick, true);
                    }
                }
            }
            if (tick % 5 == 0) for (var entry : state.fields.long2ObjectEntrySet()) {
                Snapshot s = entry.getValue();
                if ((s.hasWaves() || !s.complete()) && tick >= s.expiresAt() - (s.complete() || s.hasWaves() ? 20 : 0)) {
                    addBounded(state.fieldQueue, entry.getLongKey(), false);
                }
            }
            // Discover dependencies before scanning any blocks. No missing chunk is loaded here.
            CoastalPreparationQueue.prepare(state.fieldQueue, 16, key -> {
                if (level.hasChunk(ChunkPos.getX(key), ChunkPos.getZ(key))) {
                    dependencies(level, state, key);
                }
            });
            for (int i = 0; i < RAW_CHUNKS_PER_TICK && !state.rawQueue.isEmpty(); i++) {
                long key = state.rawQueue.removeFirstLong();
                if (level.hasChunk(ChunkPos.getX(key), ChunkPos.getZ(key))) {
                    LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
                    if (chunk != null) putBounded(state.terrain, key, scanChunk(level, state, chunk, key));
                }
            }
            int built = 0;
            int attempts = Math.min(16, state.fieldQueue.size());
            for (int i = 0; i < attempts && built < FIELDS_PER_TICK; i++) {
                long key = state.fieldQueue.removeFirstLong();
                if (!level.hasChunk(ChunkPos.getX(key), ChunkPos.getZ(key))) continue;
                int readiness = dependencies(level, state, key);
                if (readiness == 0) {
                    addBounded(state.fieldQueue, key, false);
                    continue;
                }
                Snapshot old = state.fields.get(key), snapshot;
                long basis = readiness == 1 ? basis(state, key) : 0;
                if (basis != 0 && old != null && old.basis() == basis && old.nodes().length == 256 && old.expiresAt() > tick
                        && tick - old.built() < REBUILD_TICKS) {
                    // The same coast as last time: only its date moves on.
                    snapshot = new Snapshot(old.nodes(), ++state.revision, old.activeFrom(), tick + COMPLETE_TTL_TICKS, true, old.hasWaves(), basis, old.built());
                } else {
                    var fresh = build(level, state, key, readiness == 1);
                    snapshot = new Snapshot(fresh.nodes(), fresh.revision(), fresh.activeFrom(), fresh.expiresAt(), fresh.complete(), fresh.hasWaves(), basis, tick);
                    built++;
                }
                putBounded(state.fields, key, snapshot);
                send(level, key, snapshot);
            }
        }
    }

    private static void request(State state, long key, long tick, boolean priority) {
        Snapshot snapshot = state.fields.get(key);
        if (snapshot == null || tick >= snapshot.expiresAt() - (snapshot.complete() || snapshot.hasWaves() ? 20 : 0)) {
            addBounded(state.fieldQueue, key, priority);
        }
    }

    /** 0 = pending loaded terrain, 1 = complete, 2 = missing world coverage. */
    private static int dependencies(ServerLevel level, State state, long key) {
        int ox = ChunkPos.getX(key) << 4;
        int oz = ChunkPos.getZ(key) << 4;
        long now = System.nanoTime();
        boolean pending = false;
        boolean complete = true;
        for (int cx = (ox - HALO) >> 4; cx <= (ox + 15 + HALO) >> 4; cx++) {
            for (int cz = (oz - HALO) >> 4; cz <= (oz + 15 + HALO) >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) {
                    complete = false;
                    state.terrain.remove(ChunkPos.asLong(cx, cz));
                    continue;
                }
                long dependency = ChunkPos.asLong(cx, cz);
                Terrain terrain = state.terrain.getAndMoveToLast(dependency);
                if (terrain == null || now >= terrain.expiresAtNanos()) {
                    addBounded(state.rawQueue, dependency, false);
                    pending = true;
                }
            }
        }
        return pending ? 0 : complete ? 1 : 2;
    }

    private static final int[] OPEN_SEA = new int[256];
    static { Arrays.fill(OPEN_SEA, CoastalWaveMath.pack(CoastalWaveMath.SEARCH_RADIUS, CoastalWaveMath.NONE, 0.0)); }
    /** No shore as far as anybody would look for one. */
    private static boolean openSea(State state, long key) {
        int ox = ChunkPos.getX(key) << 4, oz = ChunkPos.getZ(key) << 4;
        for (int cx = (ox - HALO) >> 4; cx <= (ox + 15 + HALO) >> 4; cx++)
            for (int cz = (oz - HALO) >> 4; cz <= (oz + 15 + HALO) >> 4; cz++) {
                Terrain terrain = state.terrain.get(ChunkPos.asLong(cx, cz));
                if (terrain == null || !terrain.open()) return false;
            }
        return true;
    }

    /** What the field of this chunk was made from. Zero when part of it is missing. */
    private static long basis(State state, long key) {
        int ox = ChunkPos.getX(key) << 4, oz = ChunkPos.getZ(key) << 4;
        long all = 1;
        for (int cx = (ox - HALO) >> 4; cx <= (ox + 15 + HALO) >> 4; cx++)
            for (int cz = (oz - HALO) >> 4; cz <= (oz + 15 + HALO) >> 4; cz++) {
                Terrain terrain = state.terrain.get(ChunkPos.asLong(cx, cz));
                if (terrain == null) return 0;
                all = all * 0x9E3779B97F4A7C15L + terrain.stamp();
            }
        return all == 0 ? 1 : all;
    }

    /** What a kind of block means here. Shapes that depend on the place are asked each time. */
    private static final int KIND_WATER = 1, KIND_SOLID = 2, KIND_OPEN = 4, KIND_ASK = 8;
    private static final it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap<BlockState> KINDS = new it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap<>();
    static {
        KINDS.defaultReturnValue(-1);
    }
    /** What counts as water is a tag, and tags can be loaded again. */
    public static void forgetKinds() { synchronized (KINDS) { KINDS.clear(); } }
    private static int kind(ServerLevel level, BlockState block, BlockPos pos) {
        int kind = KINDS.getInt(block);
        if (kind >= 0 && (kind & KIND_ASK) == 0) return kind;
        boolean water = block.getFluidState().is(FluidTags.WATER);
        boolean solid = block.blocksMotion() && !water && block.isCollisionShapeFullBlock(level, pos);
        kind = (water ? KIND_WATER : 0) | (solid ? KIND_SOLID : 0) | (block.getCollisionShape(level, pos).isEmpty() ? KIND_OPEN : 0);
        KINDS.put(block, block.getBlock().hasDynamicShape() || block.hasOffsetFunction() ? KIND_ASK : kind);
        return kind;
    }

    private static Terrain scanChunk(ServerLevel level, State state, LevelChunk chunk, long key) {
        synchronized (KINDS) { return scanBlocks(level, state, chunk, key); }
    }
    private static Terrain scanBlocks(ServerLevel level, State state, LevelChunk chunk, long key) {
        short[] data = new short[256];
        byte[] supportDepth = new byte[256];
        byte[] waterDepth = new byte[256];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int sea = level.getSeaLevel();
        if (sea - 2 < level.getMinBuildHeight() || sea + 3 >= level.getMaxBuildHeight()) {
            return new Terrain(data, supportDepth, waterDepth, System.nanoTime() + PARTIAL_TTL_NANOS, ++state.stamps);
        }
        int ox = ChunkPos.getX(key) << 4;
        int oz = ChunkPos.getZ(key) << 4;
        // Over the open sea there is only air, and whole sections of it can be passed over.
        int highest = 3;
        while (highest >= 0 && chunk.getSection(chunk.getSectionIndex(sea + highest)).hasOnlyAir()) highest--;
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                int flags = VALID;
                for (int dy = -2; dy <= highest; dy++) {
                    pos.set(ox + x, sea + dy, oz + z);
                    int kind = kind(level, chunk.getBlockState(pos), pos);
                    boolean water = (kind & KIND_WATER) != 0, solid = (kind & KIND_SOLID) != 0;
                    if (dy == -1) {
                        if (water && (kind & KIND_OPEN) != 0) flags |= WATER;
                        if (solid) flags |= BASE;
                    } else if (dy == -2) {
                        if (solid) flags |= SUPPORT;
                    } else if (solid) {
                        flags |= 1 << (dy + 3);
                    } else if (water || (kind & KIND_OPEN) == 0) {
                        flags |= AMBIGUOUS;
                    }
                }
                int index = (z << 4) | x;
                data[index] = (short) flags;
                // Geometry-only grounding: connect the boundary down to its adjacent seabed depth.
                if ((flags & (WATER | BASE)) != 0) {
                    boolean land = (flags & BASE) != 0;
                    // Nothing between the surface and the sea floor stops anybody, so the search may begin right above it.
                    int from = land ? 1 : Math.clamp(sea - 2 - chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, x, z), 1, WaterEnclosureDetector.MAX_DEPTH_SCAN);
                    for (int depth = from; depth <= WaterEnclosureDetector.MAX_DEPTH_SCAN; depth++) {
                        if (sea - 1 - depth < level.getMinBuildHeight()) break;
                        pos.set(ox + x, sea - 1 - depth, oz + z);
                        boolean solid = (kind(level, chunk.getBlockState(pos), pos) & KIND_SOLID) != 0;
                        if (land) {
                            if (!solid) break;
                            supportDepth[index] = (byte) depth;
                        } else if (solid || depth == WaterEnclosureDetector.MAX_DEPTH_SCAN) {
                            waterDepth[index] = (byte) depth;
                            break;
                        }
                    }
                }
            }
        }
        Terrain old = state.terrain.get(key);
        boolean same = old != null && Arrays.equals(old.flags(), data) && Arrays.equals(old.supportDepth(), supportDepth) && Arrays.equals(old.waterDepth(), waterDepth);
        return new Terrain(data, supportDepth, waterDepth, System.nanoTime() + STABLE_TTL_NANOS, same ? old.stamp() : ++state.stamps);
    }

    private static Snapshot build(ServerLevel level, State state, long key, boolean complete) {
        long tick = level.getGameTime();
        if (complete && openSea(state, key)) {
            Snapshot before = state.fields.get(key);
            return new Snapshot(shared(OPEN_SEA), ++state.revision, before != null && before.nodes().length == 256 && before.expiresAt() > tick
                    ? before.activeFrom() : tick + 5, tick + COMPLETE_TTL_TICKS, true, false);
        }
        int[] nodes = new int[256];
        Arrays.fill(nodes, UNKNOWN_NODE);
        int ox = ChunkPos.getX(key) << 4;
        int oz = ChunkPos.getZ(key) << 4;
        int r = CoastalWaveMath.SEARCH_RADIUS;
        CoastalShoreCandidates candidates = state.candidates;
        candidates.clear();
        int missingCount = 0;
        if (!complete) {
            for (int cx = (ox - HALO) >> 4; cx <= (ox + 15 + HALO) >> 4; cx++) {
                for (int cz = (oz - HALO) >> 4; cz <= (oz + 15 + HALO) >> 4; cz++) {
                    if (!level.hasChunk(cx, cz)) {
                        state.missingX[missingCount] = cx;
                        state.missingZ[missingCount++] = cz;
                    }
                }
            }
        }
        {
            for (int z = oz - r; z <= oz + 15 + r; z++) {
                for (int x = ox - r; x <= ox + 15 + r; x++) {
                    int flags = state.flags(x, z);
                    if ((flags & (BASE | SUPPORT | VALID)) != (BASE | SUPPORT | VALID)
                            || (flags & AMBIGUOUS) != 0) continue;
                    if (!state.waterQuery.isSolid(x - 1, z) && !state.waterQuery.isSolid(x + 1, z)
                            && !state.waterQuery.isSolid(x, z - 1) && !state.waterQuery.isSolid(x, z + 1)) continue;
                    int requiredDepth = 0;
                    if (state.waterQuery.isSolid(x - 1, z)) requiredDepth = Math.max(requiredDepth, state.depth(x - 1, z, true));
                    if (state.waterQuery.isSolid(x + 1, z)) requiredDepth = Math.max(requiredDepth, state.depth(x + 1, z, true));
                    if (state.waterQuery.isSolid(x, z - 1)) requiredDepth = Math.max(requiredDepth, state.depth(x, z - 1, true));
                    if (state.waterQuery.isSolid(x, z + 1)) requiredDepth = Math.max(requiredDepth, state.depth(x, z + 1, true));
                    if (!CoastalWaveMath.isSupported(state.depth(x, z, false), requiredDepth)) continue;
                    boolean cluster = EnclosureMath.hasConnectedCluster(state.baseQuery, x, z, WaterEnclosureDetector.MIN_CLUSTER_SIZE)
                            && EnclosureMath.hasConnectedCluster(state.supportQuery, x, z, WaterEnclosureDetector.MIN_CLUSTER_SIZE);
                    int type = CoastalWaveMath.classify(true, cluster, true, (flags >> 3) & 15);
                    if (type != CoastalWaveMath.LOW_SHORE && type != CoastalWaveMath.HIGH_WALL) continue;
                    candidates.add(x, z, type);
                }
            }
        }
        boolean hasWaves = false;
        {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    int wx = ox + x;
                    int wz = oz + z;
                    if (!state.waterQuery.isSolid(wx, wz)) {
                        nodes[(z << 4) | x] = CoastalWaveMath.pack(0.0, CoastalWaveMath.NONE, 0.0);
                        continue;
                    }
                    boolean nearest = candidates.find(wx, wz);
                    double best = nearest
                            ? CoastalWaveMath.distanceToColumn(wx + 0.5, wz + 0.5, candidates.x(), candidates.z()) : r;
                    int type = CoastalWaveMath.NONE;
                    if (!complete && CoastalCoverageMath.missingCouldBeCloser(wx + 0.5, wz + 0.5, best,
                            state.missingX, state.missingZ, missingCount)) {
                        type = CoastalWaveMath.UNKNOWN;
                    } else if (nearest) {
                        type = candidates.ambiguous() || !CoastalWaveMath.clearWaterPath(state.waterQuery, wx, wz,
                                candidates.x(), candidates.z()) ? CoastalWaveMath.UNKNOWN : candidates.type();
                    }
                    double macro = type == CoastalWaveMath.LOW_SHORE || type == CoastalWaveMath.HIGH_WALL
                            ? coastalEnclosure(level, state, wx + 0.5, wz + 0.5) : 0.0;
                    nodes[(z << 4) | x] = CoastalWaveMath.pack(best, type, macro);
                    hasWaves |= type == CoastalWaveMath.LOW_SHORE || type == CoastalWaveMath.HIGH_WALL;
                }
            }
        }
        nodes = shared(nodes);
        Snapshot old = state.fields.get(key);
        // A refreshed field already visible to clients must not restart its fade-in
        // merely because one of its packed samples changed.
        long activeFrom = old != null && old.nodes().length == 256 && old.expiresAt() > tick
                ? old.activeFrom() : tick + 5;
        return new Snapshot(nodes, ++state.revision, activeFrom, tick + (complete ? COMPLETE_TTL_TICKS : hasWaves ? LAND_TTL_TICKS : 15), complete, hasWaves);
    }

    /** Most of the world is open sea or dry land from edge to edge, and one copy of that will do. */
    private static int[] shared(int[] nodes) {
        for (int i = 1; i < nodes.length; i++) if (nodes[i] != nodes[0]) return nodes;
        return UNIFORM.computeIfAbsent(nodes[0], value -> nodes);
    }
    private static final Map<Integer, int[]> UNIFORM = new java.util.concurrent.ConcurrentHashMap<>();

    private static float coastalEnclosure(ServerLevel level, State state, double x, double z) {
        double shiftedX = x - 8.0;
        double shiftedZ = z - 8.0;
        int cx = (int) Math.floor(shiftedX / 16.0);
        int cz = (int) Math.floor(shiftedZ / 16.0);
        float tx = (float) Math.clamp((shiftedX - cx * 16.0) / 16.0, 0.0, 1.0);
        float tz = (float) Math.clamp((shiftedZ - cz * 16.0) / 16.0, 0.0, 1.0);
        return EnclosureMath.interpolateBilinear(coastalChunkEnclosure(level, state, cx, cz),
                coastalChunkEnclosure(level, state, cx + 1, cz), coastalChunkEnclosure(level, state, cx, cz + 1),
                coastalChunkEnclosure(level, state, cx + 1, cz + 1), tx, tz);
    }

    private static float coastalChunkEnclosure(ServerLevel level, State state, int cx, int cz) {
        long key = ChunkPos.asLong(cx, cz);
        long now = System.nanoTime();
        EnclosureEntry cached = state.coastalEnclosure.getAndMoveToLast(key);
        if (cached != null && now < cached.expiresAtNanos()) return cached.amplitude();
        WaterEnclosureDetector.EnclosureResult result = WaterEnclosureDetector.evaluateChunkEnclosure(
                level, cx, cz, OceanEnvironment.getMaxLakeReduction());
        float amplitude = EnclosureMath.coastalAmplitude(result.north(), result.south(), result.east(), result.west(),
                result.distNorth(), result.distSouth(), result.distEast(), result.distWest(), OceanEnvironment.getMaxLakeReduction());
        putBounded(state.coastalEnclosure, key, new EnclosureEntry(amplitude, now + ENCLOSURE_TTL_NANOS));
        return amplitude;
    }

    private static CoastalWaveSyncPayload payload(ServerLevel level, long key, Snapshot snapshot) {
        return new CoastalWaveSyncPayload(level.dimension().location(), level.getSeaLevel(), key, snapshot.revision(),
                snapshot.activeFrom(), snapshot.expiresAt(), snapshot.nodes());
    }

    private static void send(ServerLevel level, long key, Snapshot snapshot) {
        PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(key), payload(level, key, snapshot));
    }

    private static void addBounded(LongLinkedOpenHashSet queue, long key, boolean priority) {
        if (!queue.contains(key) && queue.size() >= MAX_CACHE_SIZE) queue.removeFirstLong();
        if (priority) queue.addAndMoveToFirst(key); else queue.add(key);
    }

    private static <T> void putBounded(Long2ObjectLinkedOpenHashMap<T> cache, long key, T value) {
        if (!cache.containsKey(key) && cache.size() >= MAX_CACHE_SIZE) cache.removeFirst();
        cache.putAndMoveToLast(key, value);
    }
}
