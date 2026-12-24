package com.toin.piratesableseas.hull;

import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import java.util.BitSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Caches interior maps independently for each level and sublevel. */
public final class HullInteriorManager {
    private static final int MAX_MAPS = 512;
    private static final int ASYNC_THRESHOLD = 8_000;
    // Edits mark the map dirty at once. The periodic check only covers late chunks, and backs off while nothing changes.
    private static final long REFRESH_TICKS = 40, MAX_REFRESH_TICKS = 1200;
    private static final long EDIT_DELAY = 10;
    // The logical sides never wait for each other's work in singleplayer.
    private static final LinkedHashMap<Key, Entry> SERVER = new LinkedHashMap<>(16, 0.75f, true);
    private static final LinkedHashMap<Key, Entry> CLIENT = new LinkedHashMap<>(16, 0.75f, true);
    private static LinkedHashMap<Key, Entry> cache(Level level) { return level.isClientSide ? CLIENT : SERVER; }
    private static final ScheduledThreadPoolExecutor EXECUTOR = new ScheduledThreadPoolExecutor(1, task -> {
        Thread thread = new Thread(task, "sableseas-hull-interior");
        thread.setDaemon(true);
        return thread;
    });

    static { EXECUTOR.setRemoveOnCancelPolicy(true); }

    private HullInteriorManager() {}

    private record Key(Level level, Object id) {}
    private record Identity(Object value) {
        @Override public boolean equals(Object other) { return other instanceof Identity i && i.value == value; }
        @Override public int hashCode() { return System.identityHashCode(value); }
    }
    record Bounds(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        long cells() { return ((long) maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1); }
    }
    static final class Entry {
        final Level level;
        final Object subLevel;
        final Object plot;
        HullInteriorMap map;
        boolean dirty;
        private BlockSnapshot geometry;
        private long checkedAt;
        private long interval = REFRESH_TICKS, startedAt = Long.MIN_VALUE / 2;
        Bounds pendingBounds;
        Future<?> pending;
        long generation;
        Entry(Level level, Object subLevel, Object plot) {
            this.level = level;
            this.subLevel = subLevel;
            this.plot = plot;
        }

        boolean fresh(Bounds bounds, long tick) {
            return !dirty && matches(map, bounds) && tick >= checkedAt && tick - checkedAt < interval;
        }

        boolean unchanged(BlockSnapshot snapshot, Bounds bounds) {
            return matches(map, bounds) && snapshot.equals(geometry);
        }

        HullInteriorMap refreshSmall(BlockSnapshot snapshot, Bounds bounds, long tick) {
            // An unchanged structural map also keeps its crest mask and the server's flood grid.
            if (!unchanged(snapshot, bounds)) {
                map = compute(snapshot, bounds, tick, map);
                geometry = snapshot;
                interval = REFRESH_TICKS;
            } else interval = Math.min(MAX_REFRESH_TICKS, interval * 2);
            checkedAt = tick;
            dirty = false;
            return map;
        }
    }

    /** The flood grid uses the interior cells of the same structural map as the occlusion mask. */
    public static HullInteriorMap getOrComputeFloodInterior(Level level, Object subLevel, long gameTime) {
        return getOrCompute(level, subLevel, gameTime);
    }

    /** Returns the latest completed map, scheduling larger computations on a daemon thread. */
    public static HullInteriorMap getOrCompute(Level level, Object subLevel, long gameTime) {
        try {
            if (level == null || subLevel == null || SableSubLevelHandler.isRemoved(subLevel)) return null;
            if (!(subLevel instanceof dev.ryanhcode.sable.sublevel.SubLevel body)) return null;
            var plot = body.getPlot();
            if (plot == null) return null;
            var box = plot.getBoundingBox();
            if (box == null) return null;
            Bounds bounds = new Bounds(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
            if (!valid(bounds)) return null;
            Object id = body.getUniqueId();
            var CACHE = cache(level);
            Key key = new Key(level, id != null ? id : new Identity(subLevel));
            synchronized (CACHE) {
                Entry entry = CACHE.get(key);
                if (entry != null && (entry.subLevel != subLevel || entry.plot != plot)) {
                    CACHE.remove(key);
                    invalidateEntry(entry);
                    entry = null;
                }
                if (entry == null) {
                    if (CACHE.size() >= MAX_MAPS) invalidateEntry(CACHE.pollFirstEntry().getValue());
                    entry = new Entry(level, subLevel, plot);
                    CACHE.put(key, entry);
                }
                if (entry.pending == null && entry.fresh(bounds, gameTime)) return entry.map;
                if (entry.pending != null && bounds.equals(entry.pendingBounds)) return entry.map;
                // A machine that keeps moving blocks must not rescan a large hull on every tick.
                if (entry.map != null && bounds.cells() > 2_000 && gameTime >= entry.startedAt
                        && gameTime - entry.startedAt < EDIT_DELAY) return entry.map;
                entry.startedAt = gameTime;
                if (entry.pending != null) entry.pending.cancel(true);
                entry.pending = null;
                entry.pendingBounds = null;
                long generation = ++entry.generation;
                BlockSnapshot solids = snapshot(plot, bounds);
                if (solids == null) return null;
                if (bounds.cells() <= ASYNC_THRESHOLD) {
                    return entry.refreshSmall(solids, bounds, gameTime);
                }
                if (entry.unchanged(solids, bounds)) {
                    entry.checkedAt = gameTime;
                    entry.interval = Math.min(MAX_REFRESH_TICKS, entry.interval * 2);
                    entry.dirty = false;
                    return entry.map;
                }
                HullInteriorMap previous = entry.map;
                Entry target = entry;
                target.pendingBounds = bounds;
                target.pending = EXECUTOR.submit(() -> {
                    HullInteriorMap result = null;
                    try { result = compute(solids, bounds, gameTime, previous); } catch (Throwable ignored) {}
                    synchronized (CACHE) {
                        // Eviction, edits, and replacement all invalidate the generation.
                        if (target.generation == generation) {
                            if (result != null) {
                                target.map = result;
                                target.geometry = solids;
                                target.checkedAt = gameTime;
                                target.interval = REFRESH_TICKS;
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

    /** Coalesces plot edits until the next level tick. Edits that keep the shape leave the map alone. */
    public static void plotChanged(Object plot, BlockPos pos, BlockState state) {
        for (var side : List.of(SERVER, CLIENT)) synchronized (side) {
            for (Entry entry : side.values()) {
                if (entry.plot != plot) continue;
                if (entry.pending == null && !entry.dirty && sameShape(entry, pos, state)) {
                    if (!entry.level.isClientSide) HullShape.touch(entry.map);
                } else invalidateEntry(entry);
            }
        }
    }

    private static boolean sameShape(Entry entry, BlockPos pos, BlockState state) {
        var map = entry.map;
        if (map == null || entry.geometry == null || pos.getX() < map.minX() || pos.getX() > map.maxX()
                || pos.getY() < map.minY() || pos.getY() > map.maxY() || pos.getZ() < map.minZ() || pos.getZ() > map.maxZ()) return false;
        int sx = map.maxX() - map.minX() + 1, sz = map.maxZ() - map.minZ() + 1;
        int index = ((pos.getY() - map.minY()) * sz + pos.getZ() - map.minZ()) * sx + pos.getX() - map.minX();
        if (entry.geometry.solids.get(index) != state.blocksMotion()) return false;
        if (!state.blocksMotion()) return true;
        VoxelShape shape = blockShape(state, entry.level, pos);
        var known = entry.geometry.partialShapes.get(index);
        return Block.isShapeFullBlock(shape) ? known == null
                : known != null && known.equals(boxes(shape.toAabbs(), pos.getX(), pos.getY(), pos.getZ()));
    }

    /** Invalidates the structural map and cancels obsolete work. */
    public static void invalidate(Level level, Object subLevel) {
        if (level == null || subLevel == null) return;
        var CACHE = cache(level);
        synchronized (CACHE) {
            for (Entry entry : CACHE.values()) {
                if (entry.level == level && entry.subLevel == subLevel) invalidateEntry(entry);
            }
        }
    }

    private static void invalidateEntry(Entry entry) {
        if(entry.map!=null && entry.level instanceof net.minecraft.server.level.ServerLevel)
            HullShape.invalidate(entry.map);
        entry.dirty = true;
        entry.generation++;
        if (entry.pending != null) entry.pending.cancel(true);
        entry.pending = null;
        entry.pendingBounds = null;
    }

    /** Removes maps whose sublevels have been removed from the given level. */
    public static void cleanup(Level level) {
        try {
            var CACHE = cache(level);
            synchronized (CACHE) {
                for (var it = CACHE.values().iterator(); it.hasNext();) {
                    Entry entry = it.next();
                    if (entry.level == level && SableSubLevelHandler.isRemoved(entry.subLevel)) {
                        it.remove();
                        invalidateEntry(entry);
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    /** Cancels queued/running work and drops strong references to an unloaded level. */
    public static void unload(Level level) {
        try {
            var CACHE = cache(level);
            synchronized (CACHE) {
                for (var it = CACHE.values().iterator(); it.hasNext();) {
                    Entry entry = it.next();
                    if (entry.level == level) {
                        it.remove();
                        invalidateEntry(entry);
                    }
                }
            }
        } catch (Throwable ignored) {}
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

    record BlockSnapshot(BitSet solids, Map<Integer, List<HullInteriorMap.Box>> partialShapes) {}

    private static BlockSnapshot snapshot(Object plot, Bounds b) throws ReflectiveOperationException {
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
        Map<Integer, List<HullInteriorMap.Box>> partial = new HashMap<>();
        // Cache decompositions by actual shape identity, including neighbour-dependent shapes.
        Map<VoxelShape, List<net.minecraft.world.phys.AABB>> decomposed = new IdentityHashMap<>();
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
                    if (chunk.getSection(chunk.getSectionIndex(y)).hasOnlyAir()) { y |= 15; continue; }
                    var state = chunk.getBlockState(pos.set(x, y, z));
                    if (state.blocksMotion()) {
                        int index = ((y - b.minY) * sz + z - b.minZ) * sx + x - b.minX;
                        solids.set(index);
                        // Read all Minecraft geometry on the level thread; workers receive only numbers.
                        VoxelShape shape = blockShape(state, chunk.getLevel(), pos);
                        if (Block.isShapeFullBlock(shape)) continue;
                        var parts = decomposed.computeIfAbsent(shape, VoxelShape::toAabbs);
                        partial.put(index, boxes(parts, x, y, z));
                    }
                }
            }
        }
        return new BlockSnapshot(solids, Map.copyOf(partial));
    }

    // The cell index and broad phase cover this cell. Geometry projecting
    // into other cells is depth-tested normally instead of overcutting water.
    private static List<HullInteriorMap.Box> boxes(List<net.minecraft.world.phys.AABB> parts, int x, int y, int z) {
        List<HullInteriorMap.Box> boxes = new ArrayList<>(parts.size());
        for (var part : parts) {
            double ax = Math.max(0, part.minX), ay = Math.max(0, part.minY), az = Math.max(0, part.minZ);
            double bx = Math.min(1, part.maxX), by = Math.min(1, part.maxY), bz = Math.min(1, part.maxZ);
            if (ax < bx && ay < by && az < bz) boxes.add(new HullInteriorMap.Box(
                    x + ax, y + ay, z + az, x + bx, y + by, z + bz));
        }
        return List.copyOf(boxes);
    }

    public static VoxelShape blockShape(BlockState state, BlockGetter blocks, BlockPos pos) {
        VoxelShape shape = state.getCollisionShape(blocks, pos);
        if (shape.isEmpty() || Block.isShapeFullBlock(shape)) {
            // Some machines expose a full collision cube but a precise static outline.
            VoxelShape outline = state.getShape(blocks, pos);
            if (!outline.isEmpty()) shape = outline;
        }
        return shape;
    }

    private static HullInteriorMap compute(BlockSnapshot snapshot, Bounds b, long gameTime, HullInteriorMap previous) {
        int sx = b.maxX - b.minX + 1, sz = b.maxZ - b.minZ + 1;
        return HullInteriorMap.computeStructural((x, y, z) -> snapshot.solids.get(((y - b.minY) * sz + z - b.minZ) * sx + x - b.minX),
                b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, gameTime, snapshot.partialShapes, previous);
    }
}
