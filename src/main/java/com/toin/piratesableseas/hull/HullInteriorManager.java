package com.toin.piratesableseas.hull;

import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;

/** Caches interior maps independently for each level and sublevel. */
public final class HullInteriorManager {
    private static final int MAX_MAPS = 64;
    private static final int ASYNC_THRESHOLD = 20_000;
    private static final long REFRESH_TICKS = 40;
    private static final ConcurrentHashMap<Key, Entry> CACHE = new ConcurrentHashMap<>();
    private static final ScheduledThreadPoolExecutor EXECUTOR = new ScheduledThreadPoolExecutor(1, task -> {
        Thread thread = new Thread(task, "sableseas-hull-interior");
        thread.setDaemon(true);
        return thread;
    });
    private static long accessSequence;

    static { EXECUTOR.setRemoveOnCancelPolicy(true); }

    private HullInteriorManager() {}

    private record Key(Level level, Object id) {}
    private record Identity(Object value) {
        @Override public boolean equals(Object other) { return other instanceof Identity i && i.value == value; }
        @Override public int hashCode() { return System.identityHashCode(value); }
    }
    private record Bounds(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        long cells() { return ((long) maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1); }
    }
    private static final class Entry {
        final Level level;
        final Object subLevel;
        final Object plot;
        HullInteriorMap map;
        boolean dirty;
        Bounds pendingBounds;
        Future<?> pending;
        long generation;
        long access;
        Entry(Level level, Object subLevel, Object plot) {
            this.level = level;
            this.subLevel = subLevel;
            this.plot = plot;
        }
    }

    /** Returns the latest completed map, scheduling larger computations on a daemon thread. */
    public static HullInteriorMap getOrCompute(Level level, Object subLevel, long gameTime) {
        try {
            if (level == null || subLevel == null || SableSubLevelHandler.isRemoved(subLevel)) return null;
            Object plot = subLevel.getClass().getMethod("getPlot").invoke(subLevel);
            if (plot == null) return null;
            Object rawBounds = plot.getClass().getMethod("getBoundingBox").invoke(plot);
            if (rawBounds == null) return null;
            Bounds bounds = new Bounds(coord(rawBounds, "minX"), coord(rawBounds, "minY"), coord(rawBounds, "minZ"),
                    coord(rawBounds, "maxX"), coord(rawBounds, "maxY"), coord(rawBounds, "maxZ"));
            if (!valid(bounds)) return null;
            Object id;
            try { id = subLevel.getClass().getMethod("getUniqueId").invoke(subLevel); }
            catch (Throwable ignored) { id = null; }
            Key key = new Key(level, id != null ? id : new Identity(subLevel));
            synchronized (CACHE) {
                Entry entry = CACHE.get(key);
                if (entry != null && entry.subLevel != subLevel) {
                    remove(key, entry);
                    entry = null;
                }
                if (entry == null) {
                    if (CACHE.size() >= MAX_MAPS) evictLeastRecent();
                    entry = new Entry(level, subLevel, plot);
                    CACHE.put(key, entry);
                }
                entry.access = ++accessSequence;
                boolean sameMapBounds = matches(entry.map, bounds);
                boolean fresh = sameMapBounds && gameTime >= entry.map.version
                        && gameTime - entry.map.version < REFRESH_TICKS;
                if (fresh && !entry.dirty && entry.pending == null) return entry.map;
                if (entry.pending != null && bounds.equals(entry.pendingBounds)) return entry.map;
                if (entry.pending != null) entry.pending.cancel(true);
                entry.pending = null;
                entry.pendingBounds = null;
                long generation = ++entry.generation;
                BitSet solids = snapshot(plot, bounds);
                if (solids == null) return null;
                if (bounds.cells() <= ASYNC_THRESHOLD) {
                    entry.map = compute(solids, bounds, gameTime);
                    entry.dirty = false;
                    return entry.map;
                }
                Entry target = entry;
                target.pendingBounds = bounds;
                target.pending = EXECUTOR.submit(() -> {
                    HullInteriorMap result = null;
                    try { result = compute(solids, bounds, gameTime); } catch (Throwable ignored) {}
                    synchronized (CACHE) {
                        if (CACHE.get(key) == target && target.generation == generation) {
                            if (result != null) {
                                target.map = result;
                                target.dirty = false;
                            }
                            target.pending = null;
                            target.pendingBounds = null;
                        }
                    }
                });
                return entry.map;
            }
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** Coalesces plot edits until the next level tick. */
    public static void plotChanged(Object plot) {
        synchronized (CACHE) {
            for (Entry entry : CACHE.values()) {
                if (entry.plot != plot) continue;
                entry.dirty = true;
                entry.generation++;
                if (entry.pending != null) entry.pending.cancel(true);
                entry.pending = null;
                entry.pendingBounds = null;
            }
        }
    }

    /** Removes maps whose sublevels have been removed from the given level. */
    public static void cleanup(Level level) {
        try {
            synchronized (CACHE) {
                for (Map.Entry<Key, Entry> item : CACHE.entrySet()) {
                    Entry entry = item.getValue();
                    if (entry.level == level && SableSubLevelHandler.isRemoved(entry.subLevel)) remove(item.getKey(), entry);
                }
            }
        } catch (Throwable ignored) {}
    }

    /** Cancels queued/running work and drops strong references to an unloaded level. */
    public static void unload(Level level) {
        try {
            synchronized (CACHE) {
                for (Map.Entry<Key, Entry> item : CACHE.entrySet()) {
                    if (item.getValue().level == level) remove(item.getKey(), item.getValue());
                }
            }
        } catch (Throwable ignored) {}
    }

    private static int coord(Object bounds, String name) throws ReflectiveOperationException {
        return ((Number) bounds.getClass().getMethod(name).invoke(bounds)).intValue();
    }

    private static boolean valid(Bounds b) {
        return b.minX >= -25_000_000 && b.maxX <= 25_000_000
                && b.minY >= -25_000_000 && b.maxY <= 25_000_000
                && b.minZ >= -25_000_000 && b.maxZ <= 25_000_000
                && b.minX <= b.maxX && b.minY <= b.maxY && b.minZ <= b.maxZ
                && (long) b.maxX - b.minX <= 500 && (long) b.maxY - b.minY <= 200
                && (long) b.maxZ - b.minZ <= 500;
    }

    private static boolean matches(HullInteriorMap map, Bounds b) {
        return map != null && map.minX() == b.minX && map.minY() == b.minY && map.minZ() == b.minZ
                && map.maxX() == b.maxX && map.maxY() == b.maxY && map.maxZ() == b.maxZ;
    }

    private static BitSet snapshot(Object plot, Bounds b) throws ReflectiveOperationException {
        Object holders = plot.getClass().getMethod("getLoadedChunks").invoke(plot);
        if (!(holders instanceof Iterable<?> iterable)) return null;
        Map<ChunkPos, LevelChunk> chunks = new HashMap<>();
        for (Object holder : iterable) {
            if (holder == null) continue;
            Object chunk = holder.getClass().getMethod("getChunk").invoke(holder);
            Object pos = holder.getClass().getMethod("getPos").invoke(holder);
            if (chunk instanceof LevelChunk c && pos instanceof ChunkPos p) chunks.put(p, c);
            else return null;
        }
        if (chunks.isEmpty()) return null;
        BitSet solids = new BitSet((int) b.cells());
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int sx = b.maxX - b.minX + 1, sz = b.maxZ - b.minZ + 1;
        for (Map.Entry<ChunkPos, LevelChunk> item : chunks.entrySet()) {
            LevelChunk chunk = item.getValue();
            ChunkPos cp = item.getKey();
            int minX = Math.max(b.minX, cp.getMinBlockX()), maxX = Math.min(b.maxX, cp.getMaxBlockX());
            int minZ = Math.max(b.minZ, cp.getMinBlockZ()), maxZ = Math.min(b.maxZ, cp.getMaxBlockZ());
            int minY = Math.max(b.minY, chunk.getMinBuildHeight()), maxY = Math.min(b.maxY, chunk.getMaxBuildHeight() - 1);
            for (int z = minZ; z <= maxZ; z++) for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y <= maxY; y++) {
                    if (chunk.getBlockState(pos.set(x, y, z)).blocksMotion()) {
                        solids.set(((y - b.minY) * sz + z - b.minZ) * sx + x - b.minX);
                    }
                }
            }
        }
        return solids;
    }

    private static HullInteriorMap compute(BitSet solids, Bounds b, long gameTime) {
        int sx = b.maxX - b.minX + 1, sz = b.maxZ - b.minZ + 1;
        return HullInteriorMap.compute((x, y, z) -> solids.get(((y - b.minY) * sz + z - b.minZ) * sx + x - b.minX),
                b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, 32, 6, gameTime);
    }

    private static void evictLeastRecent() {
        Map.Entry<Key, Entry> oldest = null;
        for (Map.Entry<Key, Entry> item : CACHE.entrySet()) {
            if (oldest == null || item.getValue().access < oldest.getValue().access) oldest = item;
        }
        if (oldest != null) remove(oldest.getKey(), oldest.getValue());
    }

    private static void remove(Key key, Entry entry) {
        CACHE.remove(key, entry);
        entry.generation++;
        if (entry.pending != null) entry.pending.cancel(true);
    }
}
