package com.toin.piratesableseas.surf;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** The one thread that solves beaches, for the client and the server alike, at the lowest priority. */
public final class SurfWorker {
    private static Executor thread;
    /** Used on that thread only. */
    private static SurfSolver solver;
    /** Time spent, for the performance log. */
    public static volatile long nanos;

    private SurfWorker() {}

    /** Hands the tile over on the worker, or null if it could not be solved. The window belongs to it until then. */
    public static synchronized void solve(SurfTerrain window, int x, int z, Consumer<SurfTile> done) {
        if (thread == null) thread = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon()
                .priority(Thread.MIN_PRIORITY).name("Sable Seas surf").factory());
        thread.execute(() -> {
            long start = System.nanoTime();
            SurfTile tile = null;
            try {
                if (solver == null) solver = new SurfSolver();
                tile = solver.solve(window, x, z);
            } catch (RuntimeException broken) {
                com.mojang.logging.LogUtils.getLogger().error("Surf at {} {} could not be solved", x, z, broken);
            }
            nanos += System.nanoTime() - start;
            done.accept(tile);
        });
    }
}
