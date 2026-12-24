package com.toin.piratesableseas.surf;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

/**
 * The beaches the server knows. Nothing is solved ahead: a ship, a boat or a creature that asks about the water
 * somewhere is what gets that square solved, and it is forgotten a minute after the last question.
 * Reads loaded chunks in small slices of a tick and never loads one.
 */
public final class SurfServer {
    private static final long READ_BUDGET = 200_000;
    private static final int CHECK = 16, KEEP = 1200, MOST = 192, SPAN = SurfSolver.W / 16;

    private static final class Square {
        final int x, z, turn;
        SurfTile tile;
        /** Version of the ground it was solved for. */
        int solved = -1;
        boolean busy, read;

        Square(int x, int z) {
            this.x = x;
            this.z = z;
            turn = (x * 31 + z >> 6) & CHECK - 1;
        }
    }

    private record Solved(Square square, SurfTile tile, SurfTerrain window, int version, int generation) {}

    private static final SurfField FIELD = new SurfField();
    private static final Long2ObjectOpenHashMap<Square> SQUARES = new Long2ObjectOpenHashMap<>();
    private static final Long2ObjectOpenHashMap<SurfColumns> CHUNKS = new Long2ObjectOpenHashMap<>();
    private static final LongOpenHashSet WANTED = new LongOpenHashSet();
    private static final ConcurrentLinkedQueue<Solved> DONE = new ConcurrentLinkedQueue<>();
    private static SurfTerrain window;
    private static ServerLevel level;
    private static int version, generation;
    private static boolean solving;
    static volatile int clock;
    /** Time spent on the server thread, for the performance log. */
    public static long nanos;
    public static int chunksRead, squaresSolved;

    private SurfServer() {}

    static void want(int x, int z) {
        WANTED.add(SurfField.key(x >> 6, z >> 6));
    }

    public static void clear() {
        SurfWater.SERVER.field = null;
        generation++;
        level = null;
        solving = false;
        FIELD.clear();
        SQUARES.clear();
        CHUNKS.clear();
        WANTED.clear();
    }

    /** Called for every block change of the server. */
    public static void edited(ServerLevel where, BlockPos pos) {
        if (where != level || !SurfColumns.matters(pos.getY(), where.getSeaLevel())) return;
        var columns = CHUNKS.get(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4));
        if (columns != null) columns.stale = true;
    }

    static void tick(ServerLevel now) {
        if (now.dimension() != Level.OVERWORLD) return;
        if (!SurfConfig.physics()) {
            if (level != null) clear();
            return;
        }
        if (now != level) {
            clear();
            level = now;
            SurfWater.SERVER.owner = Thread.currentThread();
            SurfWater.SERVER.field = FIELD;
        }
        clock++;
        long start = System.nanoTime();
        collect();
        for (var it = WANTED.iterator(); it.hasNext(); ) {
            long key = it.nextLong();
            if (SQUARES.size() < MOST && !SQUARES.containsKey(key)) {
                var square = new Square((int) (key >> 32) * SurfTile.SIZE, (int) key * SurfTile.SIZE);
                SQUARES.put(key, square);
                square.tile = SurfTile.still(square.x, square.z);
                square.tile.used = clock;
                FIELD.put(square.tile);
            }
        }
        WANTED.clear();
        for (var it = SQUARES.values().iterator(); it.hasNext(); ) {
            var square = it.next();
            if (square.busy) continue;
            if (clock - square.tile.used > KEEP) {
                FIELD.remove(square.tile);
                it.remove();
                continue;
            }
            if (square.read && (clock & CHECK - 1) != square.turn) continue;
            int newest = read(square, start);
            if (newest < 0) break;
            square.read = true;
            if (newest > square.solved && !solving) solve(square, newest);
        }
        if ((clock & 511) == 0) CHUNKS.keySet().removeIf((long key) -> {
            int x = ChunkPos.getX(key) * 16, z = ChunkPos.getZ(key) * 16;
            for (var square : SQUARES.values()) if (x > square.x - SurfSolver.MARGIN - 16 && x < square.x + SurfTile.SIZE + SurfSolver.MARGIN
                    && z > square.z - SurfSolver.MARGIN - 16 && z < square.z + SurfTile.SIZE + SurfSolver.MARGIN) return false;
            return true;
        });
        nanos += System.nanoTime() - start;
    }

    /** Newest version of the ground the square depends on, or -1 if this tick has no time left to read all of it. */
    private static int read(Square square, long start) {
        int newest = 0, x0 = square.x - SurfSolver.MARGIN >> 4, z0 = square.z - SurfSolver.MARGIN >> 4, sea = level.getSeaLevel();
        for (int x = x0; x < x0 + SPAN; x++) for (int z = z0; z < z0 + SPAN; z++) {
            long key = ChunkPos.asLong(x, z);
            var known = CHUNKS.get(key);
            var chunk = level.getChunkSource().getChunkNow(x, z);
            // The ground does not change while its chunk is away.
            if (chunk != null && (known == null || known.stale || known.chunk != chunk)) {
                if (System.nanoTime() - start > READ_BUDGET) return -1;
                var next = SurfColumns.read(chunk, sea);
                next.version = next.same(known) ? known.version : ++version;
                CHUNKS.put(key, known = next);
                chunksRead++;
            }
            if (known != null) newest = Math.max(newest, known.version);
        }
        return newest;
    }

    private static void solve(Square square, int newest) {
        solving = square.busy = true;
        var ground = window == null ? new SurfTerrain(SurfSolver.W) : window;
        window = null;
        SurfColumns.window(CHUNKS, square.x, square.z, ground);
        int when = generation;
        SurfWorker.solve(ground, square.x, square.z, tile -> DONE.add(new Solved(square, tile, ground, newest, when)));
    }

    private static void collect() {
        for (Solved done; (done = DONE.poll()) != null; ) {
            window = done.window;
            if (done.generation != generation) continue;
            solving = false;
            var square = done.square;
            square.busy = false;
            square.solved = done.version;
            squaresSolved++;
            int used = square.tile.used;
            square.tile = done.tile != null && done.tile.hasWaves ? done.tile : SurfTile.still(square.x, square.z);
            square.tile.used = used;
            FIELD.put(square.tile);
        }
    }
}
