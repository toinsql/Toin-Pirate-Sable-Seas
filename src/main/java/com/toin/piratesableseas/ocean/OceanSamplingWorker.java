package com.toin.piratesableseas.ocean;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/** Runs independent partitions of one frame's ambient wave calculation. */
public final class OceanSamplingWorker {
    private static final Executor WORKER = Executors.newSingleThreadExecutor(Thread.ofPlatform()
            .daemon().name("Sable Seas ocean sampler").factory());
    // Keep speculative work out of the queue that the render thread waits for.
    private static final Executor PREFETCH = Executors.newSingleThreadExecutor(Thread.ofPlatform()
            .daemon().name("Sable Seas ocean prefetch").factory());

    private OceanSamplingWorker() {}

    public static CompletableFuture<Void> prefetch(Runnable work) {
        return CompletableFuture.runAsync(work, PREFETCH);
    }

    public static CompletableFuture<Void> submit(Runnable work) {
        return CompletableFuture.runAsync(work, WORKER);
    }

    public static void runPair(Runnable local, Runnable remote) {
        var remaining = submit(remote);
        try {
            local.run();
        } finally {
            remaining.join();
        }
    }
}
