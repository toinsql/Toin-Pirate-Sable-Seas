package com.toin.piratesableseas.ocean;

import com.toin.piratesableseas.network.LakeEnclosureSyncPayload;
import it.unimi.dsi.fastutil.longs.Long2FloatLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/** Resolves lake amplitudes on the level thread, independently of chunk delivery and physics. */
public final class LakeEnclosureScheduler {
    private static final int CHUNKS_PER_TICK = 8;
    private static final int MAX_QUEUED = 8192;
    private static final int MAX_CACHED = 16384;
    private static final Map<ServerLevel, State> LEVELS = new WeakHashMap<>();

    static final class Pending {
        private final LongLinkedOpenHashSet nearby = new LongLinkedOpenHashSet();
        private final LongLinkedOpenHashSet watched = new LongLinkedOpenHashSet();

        void add(long key, boolean urgent) {
            if (urgent) {
                watched.remove(key);
                nearby.add(key);
            } else if (!nearby.contains(key)) {
                watched.add(key);
            }
            if (nearby.size() + watched.size() > MAX_QUEUED) {
                if (watched.isEmpty()) nearby.removeFirstLong();
                else watched.removeFirstLong();
            }
        }

        int take(long[] batch) {
            int size = 0;
            while (size < batch.length && !(nearby.isEmpty() && watched.isEmpty())) {
                // Give both queues a share when both are busy.
                boolean prioritizeNearby = nearby.size() > 0 && (watched.isEmpty() || (size & 1) == 0);
                batch[size++] = prioritizeNearby ? nearby.removeFirstLong() : watched.removeFirstLong();
            }
            return size;
        }
    }

    private static final class State {
        final Pending pending = new Pending();
        final Long2FloatLinkedOpenHashMap cache = new Long2FloatLinkedOpenHashMap();
        final long[] work = new long[CHUNKS_PER_TICK];
        final long[] resolved = new long[CHUNKS_PER_TICK];
        final byte[] amplitudes = new byte[CHUNKS_PER_TICK];

        // Every water sample asks for the same four chunks as its neighbours. Read again once a second, so that chunks in use stay
        // the last ones to be dropped from the cache behind it.
        static final int FRONT = 512, FRESH = 20;
        final long[] frontKey = new long[FRONT], frontUntil = new long[FRONT];
        final float[] front = new float[FRONT * 4];

        State() {
            cache.defaultReturnValue(Float.NaN);
            Arrays.fill(frontUntil, Long.MIN_VALUE);
        }
    }

    /** The last level somebody asked about, which is nearly always the overworld. */
    private static volatile Last last;
    private record Last(java.lang.ref.WeakReference<ServerLevel> level, State state) {}

    private LakeEnclosureScheduler() {}

    private static State state(ServerLevel level) {
        Last known = last;
        if (known != null && known.level.get() == level) return known.state;
        synchronized (LakeEnclosureScheduler.class) {
            State state = LEVELS.computeIfAbsent(level, ignored -> new State());
            last = new Last(new java.lang.ref.WeakReference<>(level), state);
            return state;
        }
    }

    static synchronized void clear() {
        LEVELS.clear();
        last = null;
    }

    public static synchronized void unload(ServerLevel level) {
        LEVELS.remove(level);
        last = null;
    }

    /** Amplitudes of the chunk and of its neighbours to the east, to the south and to the south-east. */
    static void corners(ServerLevel level, int x, int z, float[] out) {
        if (level == null || level.dimension() != Level.OVERWORLD) {
            Arrays.fill(out, 0, 4, 1.0f);
            return;
        }
        State state = state(level);
        long key = ChunkPos.asLong(x, z), now = level.getGameTime();
        int slot = (x * 31 + z) & State.FRONT - 1;
        synchronized (state) {
            if (state.frontKey[slot] == key && now < state.frontUntil[slot] && state.frontUntil[slot] - now <= State.FRESH) {
                System.arraycopy(state.front, slot * 4, out, 0, 4);
                return;
            }
            boolean whole = true;
            for (int i = 0; i < 4; i++) {
                long chunk = ChunkPos.asLong(x + (i & 1), z + (i >> 1));
                float amp = state.cache.getAndMoveToLast(chunk);
                if (Float.isNaN(amp)) {
                    state.pending.add(chunk, true);
                    amp = 1.0f;
                    whole = false;
                }
                out[i] = amp;
            }
            state.frontUntil[slot] = Long.MIN_VALUE;
            if (!whole) return;
            state.frontKey[slot] = key;
            state.frontUntil[slot] = now + State.FRESH;
            System.arraycopy(out, 0, state.front, slot * 4, 4);
        }
    }

    static float amplitude(ServerLevel level, int x, int z) {
        if (level == null || level.dimension() != Level.OVERWORLD) return 1.0f;
        State state = state(level);
        long key = ChunkPos.asLong(x, z);
        synchronized (state) {
            float amp = state.cache.getAndMoveToLast(key);
            if (!Float.isNaN(amp)) return amp;
            state.pending.add(key, true);
            return 1.0f;
        }
    }

    public static void watch(ServerPlayer player, ServerLevel level, int x, int z, int radius) {
        if (level.dimension() != Level.OVERWORLD || player.level() != level) return;
        State state = state(level);
        int capacity = (2 * radius + 1) * (2 * radius + 1);
        long[] keys = new long[capacity];
        byte[] amplitudes = new byte[capacity];
        int size = 0;
        synchronized (state) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    long key = ChunkPos.asLong(x + dx, z + dz);
                    float amp = state.cache.getAndMoveToLast(key);
                    if (Float.isNaN(amp)) {
                        state.pending.add(key, radius == 2);
                    } else {
                        keys[size] = key;
                        amplitudes[size++] = EnclosureMath.factorToByte(amp);
                    }
                }
            }
        }
        send(player, keys, amplitudes, size);
    }

    public static void tick(ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD) return;
        State state = state(level);
        int count;
        synchronized (state) {
            count = state.pending.take(state.work);
        }
        int size = 0;
        for (int i = 0; i < count; i++) {
            long key = state.work[i];
            float amp = WaterEnclosureDetector.loadedAmplitude(
                    level, ChunkPos.getX(key), ChunkPos.getZ(key), OceanEnvironment.getMaxLakeReduction());
            if (Float.isNaN(amp)) continue;
            synchronized (state) {
                state.cache.putAndMoveToLast(key, amp);
                Arrays.fill(state.frontUntil, Long.MIN_VALUE);
                if (state.cache.size() > MAX_CACHED) state.cache.removeFirstFloat();
            }
            state.resolved[size] = key;
            state.amplitudes[size++] = EnclosureMath.factorToByte(amp);
        }
        if (size == 0) return;
        for (ServerPlayer player : level.players()) {
            ChunkTrackingView view = player.getChunkTrackingView();
            long[] keys = new long[size];
            byte[] amplitudes = new byte[size];
            int matches = 0;
            for (int i = 0; i < size; i++) {
                long key = state.resolved[i];
                if (!tracksWithHalo(view, ChunkPos.getX(key), ChunkPos.getZ(key))) continue;
                keys[matches] = key;
                amplitudes[matches++] = state.amplitudes[i];
            }
            send(player, keys, amplitudes, matches);
        }
    }

    // Bilinear sampling around a received chunk also reads its immediate neighbors.
    static boolean tracksWithHalo(ChunkTrackingView view, int x, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (view.contains(x + dx, z + dz)) return true;
            }
        }
        return false;
    }

    private static void send(ServerPlayer player, long[] keys, byte[] amplitudes, int size) {
        if (size > 0) PacketDistributor.sendToPlayer(player, new LakeEnclosureSyncPayload(
                size == keys.length ? keys : Arrays.copyOf(keys, size),
                size == amplitudes.length ? amplitudes : Arrays.copyOf(amplitudes, size)));
    }
}
