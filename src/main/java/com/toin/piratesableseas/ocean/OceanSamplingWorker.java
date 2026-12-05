package com.toin.piratesableseas.ocean;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/** Runs independent partitions of one frame's ambient wave calculation. */
public final class OceanSamplingWorker {
    private static final Executor WORKER = Executors.newSingleThreadExecutor(Thread.ofPlatform()
            .daemon().name("Sable Seas ocean sampler").factory());

    private OceanSamplingWorker() {}

    public static void runPair(Runnable local, Runnable remote) {
        var remaining = CompletableFuture.runAsync(remote, WORKER);
        try {
            local.run();
        } finally {
            remaining.join();
        }
    }
}
