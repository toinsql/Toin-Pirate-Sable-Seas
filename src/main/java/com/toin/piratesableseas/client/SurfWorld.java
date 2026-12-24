package com.toin.piratesableseas.client;

import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.OceanEnvironment;
import com.toin.piratesableseas.surf.*;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Keeps the surf around the camera solved. Loaded chunks are read once in small slices of a tick and again only
 * where a block changed. The solving happens on a thread of its own, at the lowest priority.
 */
public final class SurfWorld {
    /** Highest ground above the sea plane the water could ever climb. */
    private static final int RISE = 4;
    private static final long READ_BUDGET = 350_000;
    private static final int NEAR_CHUNKS = 49, CHUNKS_PER_TICK = 160, REACH = 16;
    private static final int SETTLE = 5, LATEST = 40, SOLVING = 2;

    /** The part of a chunk the surf depends on. */
    private static final class Columns {
        final byte[] depth = new byte[256], top = new byte[256];
        /** One bit per biome cell of four by four columns. */
        int ocean;
        LevelChunk chunk;
        boolean stale;

        boolean same(Columns o) {
            return o != null && ocean == o.ocean && Arrays.equals(depth, o.depth) && Arrays.equals(top, o.top);
        }
    }

    /** One tile on screen or on its way. */
    static final class Slot {
        final int x, z;
        SurfTile tile;
        SurfShoreMesh shore;
        /** Clock when the terrain last moved, and when it first did since the last solve. */
        private int changed, since;
        private boolean dirty = true, busy;
        private int repaint = Integer.MAX_VALUE;

        private Slot(int x, int z, int now) {
            this.x = x;
            this.z = z;
            changed = since = now;
        }

        private void touch(int now) {
            if (!dirty) since = now;
            dirty = true;
            changed = now;
        }
    }

    private record Solved(Slot slot, SurfTile tile, SurfTerrain window, int generation) {}

    static final SurfField FIELD = new SurfField();
    static final Long2ObjectOpenHashMap<Slot> SLOTS = new Long2ObjectOpenHashMap<>();
    private static final Long2ObjectOpenHashMap<Columns> CHUNKS = new Long2ObjectOpenHashMap<>();
    private static final ConcurrentLinkedQueue<Solved> DONE = new ConcurrentLinkedQueue<>();
    private static final ArrayDeque<SurfTerrain> WINDOWS = new ArrayDeque<>();
    private static final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    /** Chunk offsets from the camera, nearest first. */
    private static final int[] SPIRAL = spiral();
    private static Executor worker;
    private static SurfSolver solver;
    private static ClientLevel level;
    private static int clock, cursor, solving, generation, sea = 63;
    /** Time spent, for the performance log. */
    static long readNanos;
    static volatile long solveNanos;
    static int chunksRead, tilesSolved;

    private SurfWorld() {}

    private static int[] spiral() {
        return java.util.stream.IntStream.range(0, (2 * REACH + 1) * (2 * REACH + 1)).boxed()
                .sorted(java.util.Comparator.comparingInt(i -> {
                    int dx = i / (2 * REACH + 1) - REACH, dz = i % (2 * REACH + 1) - REACH;
                    return dx * dx + dz * dz;
                })).mapToInt(Integer::intValue).toArray();
    }

    static ClientLevel level() { return level; }
    static int sea() { return sea; }

    public static void clear() {
        level = null;
        generation++;
        solving = 0;
        CHUNKS.clear();
        FIELD.clear();
        SurfPresence.show(null);
        for (var slot : SLOTS.values()) if (slot.shore != null) slot.shore.close();
        SLOTS.clear();
    }

    /** Looks depend on tags and resource packs. */
    static void repaint() {
        SurfLooks.forget();
        for (var slot : SLOTS.values()) slot.repaint = clock;
    }

    /** Called for every block change the client sees. */
    public static void edited(BlockPos at) {
        if (level == null || at.getY() < sea - SurfTerrain.MAX_DEPTH - 1 || at.getY() > sea + RISE + 2) return;
        var columns = CHUNKS.get(ChunkPos.asLong(at.getX() >> 4, at.getZ() >> 4));
        if (columns == null) return;
        columns.stale = true;
        if (at.getY() >= sea - 1) {
            var slot = SLOTS.get(SurfField.key(at.getX() >> 6, at.getZ() >> 6));
            if (slot != null) slot.repaint = clock + 6;
        }
    }

    static void tick(Minecraft mc) {
        var now = mc.level;
        boolean on = now != null && now.dimension() == Level.OVERWORLD && SurfConfig.on() && mc.player != null;
        if (!on || now != level) {
            if (level != null) clear();
            if (!on) return;
            level = now;
            SurfPresence.show(FIELD);
        }
        clock++;
        sea = (int) GerstnerOcean.getSeaLevel();
        var eye = mc.gameRenderer.getMainCamera().getPosition();
        if (Math.abs(eye.y - sea) > 130) return;
        read((int) Math.floor(eye.x) >> 4, (int) Math.floor(eye.z) >> 4);
        schedule(eye.x, eye.z);
        collect();
    }

    private static void read(int cx, int cz) {
        long start = System.nanoTime();
        int reach = (SurfConfig.distance() + SurfTile.SIZE + SurfSolver.MARGIN >> 4) + 1;
        for (int k = 0; k < NEAR_CHUNKS + CHUNKS_PER_TICK; k++) {
            boolean near = k < NEAR_CHUNKS;
            if (!near && cursor >= SPIRAL.length) cursor = NEAR_CHUNKS;
            int offset = SPIRAL[near ? k : cursor];
            int dx = offset / (2 * REACH + 1) - REACH, dz = offset % (2 * REACH + 1) - REACH;
            if (!near && dx * dx + dz * dz > reach * reach) {
                cursor = NEAR_CHUNKS;
                break;
            }
            if (!read(cx + dx, cz + dz, start)) break;
            if (!near) cursor++;
        }
        if ((clock & 63) == 0) CHUNKS.long2ObjectEntrySet().removeIf(e -> {
            int dx = ChunkPos.getX(e.getLongKey()) - cx, dz = ChunkPos.getZ(e.getLongKey()) - cz;
            return dx * dx + dz * dz > (reach + 4) * (reach + 4);
        });
        readNanos += System.nanoTime() - start;
    }

    /** False when this tick has no time left for another chunk. */
    private static boolean read(int cx, int cz, long start) {
        long key = ChunkPos.asLong(cx, cz);
        var known = CHUNKS.get(key);
        var chunk = level.getChunkSource().getChunkNow(cx, cz);
        if (chunk == null) {
            if (known != null) {
                CHUNKS.remove(key);
                touch(cx, cz);
            }
            return true;
        }
        if (known != null && known.chunk == chunk && !known.stale) return true;
        if (System.nanoTime() - start > READ_BUDGET) return false;
        var next = columns(chunk);
        if (!next.same(known)) touch(cx, cz);
        CHUNKS.put(key, next);
        chunksRead++;
        return true;
    }

    private static Columns columns(LevelChunk chunk) {
        var out = new Columns();
        out.chunk = chunk;
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        for (int i = 0; i < 16; i++) {
            var biome = chunk.getNoiseBiome((x0 >> 2) + (i >> 2), sea - 1 >> 2, (z0 >> 2) + (i & 3));
            if (OceanEnvironment.isStrictOceanBiome(biome)) out.ocean |= 1 << i;
        }
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            int i = x * 16 + z;
            pos.set(x0 + x, sea - 1, z0 + z);
            if (water(chunk)) {
                int least = 1, most = SurfTerrain.MAX_DEPTH;
                while (least < most) {
                    int middle = least + most + 1 >> 1;
                    pos.setY(sea - middle);
                    if (water(chunk)) least = middle; else most = middle - 1;
                }
                out.depth[i] = (byte) least;
            } else {
                out.top[i] = top(chunk);
            }
        }
        return out;
    }

    private static boolean water(LevelChunk chunk) {
        return chunk.getFluidState(pos).is(FluidTags.WATER);
    }

    private static byte top(LevelChunk chunk) {
        int top = SurfTerrain.BLOCKED;
        for (int up = 0; up <= RISE; up++) {
            pos.setY(sea - 1 + up);
            int height = height(chunk, chunk.getBlockState(pos));
            if (height < 0) return (byte) top;
            top = (up - 1) * SurfTerrain.UNITS + height;
            if (height < SurfTerrain.UNITS) return (byte) top;
        }
        return SurfTerrain.BLOCKED;
    }

    /** Height of the block's top in sixteenths if it covers its whole cell, -1 for plants, posts and air. */
    private static int height(LevelChunk chunk, BlockState state) {
        if (state.isAir()) return -1;
        if (state.isCollisionShapeFullBlock(chunk, pos)) return SurfTerrain.UNITS;
        var shape = state.getCollisionShape(chunk, pos);
        if (shape.isEmpty()) return -1;
        var box = shape.bounds();
        if (box.minX > 0.13 || box.maxX < 0.87 || box.minZ > 0.13 || box.maxZ < 0.87) return -1;
        return Math.clamp(Math.round(box.maxY * SurfTerrain.UNITS), 1, SurfTerrain.UNITS);
    }

    /** The tiles that read this chunk have to be solved again. */
    private static void touch(int cx, int cz) {
        int x = cx * 16, z = cz * 16, span = SurfTile.SIZE + SurfSolver.MARGIN;
        for (int tx = Math.floorDiv(x - span, 64) + 1; tx * 64 < x + 16 + SurfSolver.MARGIN; tx++)
            for (int tz = Math.floorDiv(z - span, 64) + 1; tz * 64 < z + 16 + SurfSolver.MARGIN; tz++) {
                var slot = SLOTS.get(SurfField.key(tx, tz));
                if (slot != null) slot.touch(clock);
            }
    }

    private static double gap(int x, int z, double eyeX, double eyeZ) {
        double dx = Math.max(0, Math.max(x - eyeX, eyeX - x - SurfTile.SIZE));
        double dz = Math.max(0, Math.max(z - eyeZ, eyeZ - z - SurfTile.SIZE));
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static void schedule(double eyeX, double eyeZ) {
        double distance = SurfConfig.distance();
        for (int tx = (int) Math.floor((eyeX - distance) / 64); tx * 64 <= eyeX + distance; tx++)
            for (int tz = (int) Math.floor((eyeZ - distance) / 64); tz * 64 <= eyeZ + distance; tz++) {
                long key = SurfField.key(tx, tz);
                if (gap(tx * 64, tz * 64, eyeX, eyeZ) <= distance && !SLOTS.containsKey(key))
                    SLOTS.put(key, new Slot(tx * 64, tz * 64, clock));
            }
        Slot next = null;
        double nearest = Double.POSITIVE_INFINITY;
        for (var it = SLOTS.values().iterator(); it.hasNext(); ) {
            var slot = it.next();
            double gap = gap(slot.x, slot.z, eyeX, eyeZ);
            if (gap > distance + 80) {
                if (slot.shore != null) slot.shore.close();
                if (slot.tile != null) FIELD.remove(slot.tile);
                it.remove();
                continue;
            }
            if (!slot.dirty || slot.busy || gap >= nearest) continue;
            if (clock - slot.changed < SETTLE && clock - slot.since < LATEST) continue;
            next = slot;
            nearest = gap;
        }
        if (next == null || solving >= SOLVING) return;
        next.dirty = false;
        next.busy = true;
        solving++;
        submit(next);
    }

    private static void submit(Slot slot) {
        var window = WINDOWS.isEmpty() ? new SurfTerrain(SurfSolver.W) : WINDOWS.pop();
        int chunks = SurfSolver.W / 16, x0 = slot.x - SurfSolver.MARGIN >> 4, z0 = slot.z - SurfSolver.MARGIN >> 4;
        for (int cx = 0; cx < chunks; cx++) for (int cz = 0; cz < chunks; cz++) {
            var columns = CHUNKS.get(ChunkPos.asLong(x0 + cx, z0 + cz));
            for (int x = 0; x < 16; x++) {
                int to = window.index(cx * 16 + x, cz * 16);
                if (columns == null) {
                    Arrays.fill(window.depth, to, to + 16, SurfTerrain.UNLOADED);
                    Arrays.fill(window.ocean, to, to + 16, false);
                    continue;
                }
                System.arraycopy(columns.depth, x * 16, window.depth, to, 16);
                System.arraycopy(columns.top, x * 16, window.top, to, 16);
                for (int z = 0; z < 16; z++) window.ocean[to + z] = (columns.ocean >> (x >> 2) * 4 + (z >> 2) & 1) != 0;
            }
        }
        if (worker == null) worker = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon()
                .priority(Thread.MIN_PRIORITY).name("Sable Seas surf").factory());
        int when = generation;
        worker.execute(() -> {
            long start = System.nanoTime();
            SurfTile tile = null;
            try {
                if (solver == null) solver = new SurfSolver();
                tile = solver.solve(window, slot.x, slot.z);
            } catch (RuntimeException broken) {
                com.mojang.logging.LogUtils.getLogger().error("Surf at {} {} could not be solved", slot.x, slot.z, broken);
            }
            solveNanos += System.nanoTime() - start;
            DONE.add(new Solved(slot, tile, window, when));
        });
    }

    /** Takes over what the worker finished and builds at most one beach per tick. */
    private static void collect() {
        for (Solved done; (done = DONE.poll()) != null; ) {
            if (WINDOWS.size() < SOLVING) WINDOWS.push(done.window);
            if (done.generation != generation) continue;
            solving--;
            var slot = done.slot;
            slot.busy = false;
            if (done.tile == null || SLOTS.get(SurfField.key(slot.x >> 6, slot.z >> 6)) != slot) continue;
            slot.tile = done.tile;
            slot.repaint = Math.min(slot.repaint, clock);
            FIELD.put(done.tile);
            tilesSolved++;
        }
        Slot due = null;
        for (var slot : SLOTS.values())
            if (slot.repaint <= clock && slot.tile != null && (due == null || slot.repaint < due.repaint)) due = slot;
        if (due == null) return;
        due.repaint = Integer.MAX_VALUE;
        if (due.shore != null) due.shore.close();
        due.shore = SurfShoreMesh.build(level, due.tile, sea);
    }
}
