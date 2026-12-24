package com.toin.piratesableseas.surf;

import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.HashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** The one thread that solves beaches, for the client and the server alike, at the lowest priority. */
public final class SurfWorker {
    private static Executor thread;
    /** Used on that thread only, like the tiles still in use by the terrain they came from. */
    private static SurfSolver solver;
    private static final HashMap<Ground, WeakReference<SurfTile>> SOLVED = new HashMap<>();
    /** Time spent, for the performance log. */
    public static volatile long nanos;

    private record Ground(int x, int z, int depth, int top, int ocean) {}

    private SurfWorker() {}

    /** In single player the client and the server ask for the same beach, and one answer serves both. */
    private static SurfTile solve(SurfTerrain window, int x, int z) {
        var ground = new Ground(x, z, Arrays.hashCode(window.depth), Arrays.hashCode(window.top), Arrays.hashCode(window.ocean));
        var known = SOLVED.get(ground);
        var tile = known == null ? null : known.get();
        if (tile != null) return tile;
        if (solver == null) solver = new SurfSolver();
        tile = solver.solve(window, x, z);
        SOLVED.values().removeIf(old -> old.get() == null);
        if (tile != null) SOLVED.put(ground, new WeakReference<>(tile));
        return tile;
    }

    /** Hands the tile over on the worker, or null if it could not be solved. The window belongs to it until then. */
    public static synchronized void solve(SurfTerrain window, int x, int z, Consumer<SurfTile> done) {
        if (thread == null) thread = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon()
                .priority(Thread.MIN_PRIORITY).name("Sable Seas surf").factory());
        thread.execute(() -> {
            long start = System.nanoTime();
            SurfTile tile = null;
            try {
                tile = solve(window, x, z);
            } catch (RuntimeException broken) {
                com.mojang.logging.LogUtils.getLogger().error("Surf at {} {} could not be solved", x, z, broken);
            }
            nanos += System.nanoTime() - start;
            done.accept(tile);
        });
    }
}
