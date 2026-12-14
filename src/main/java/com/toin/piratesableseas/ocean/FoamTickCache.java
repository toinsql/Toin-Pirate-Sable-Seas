package com.toin.piratesableseas.ocean;

import java.util.concurrent.CompletableFuture;

/** Only the ambient term is predictable. Apply the current shoreline and transport every frame. */
final class FoamTickCache {
    private static final int SIZE = FoamField.GRID_SIZE;
    private final float[][] mask = new float[SIZE][SIZE];
    private GerstnerOcean.FoamGridSource current = new GerstnerOcean.FoamGridSource();
    private GerstnerOcean.FoamGridSource next = new GerstnerOcean.FoamGridSource();
    private CompletableFuture<Void> pending;
    private long predictedTick;

    GerstnerOcean.FoamGridSource prepare(long tick, int x, int z, float[][] factors) {
        if (!current.prepare(tick)) return current;
        if (pending != null && pending.isDone()) {
            pending.join();
            pending = null;
            // prepare invalidates on jumps or changed weather, settings, sea level or spectrum.
            // Individual entries also check their absolute position, including after a teleport.
            if (tick == predictedTick && !next.prepare(tick)) {
                var old = current;
                current = next;
                next = old;
            } else if (factors != null) {
                current.fillCurrentTick(x, z, factors);
            }
        } else if (factors != null) {
            current.fillCurrentTick(x, z, factors);
        }
        if (factors != null && pending == null) {
            int wet = 0;
            for (int i = 0; i < SIZE; i++) {
                System.arraycopy(factors[i], 0, mask[i], 0, SIZE);
                for (float factor : mask[i]) if (factor > 0) wet++;
            }
            if (wet >= 1024) {
                predictedTick = tick + 1;
                next.prepare(predictedTick);
                pending = OceanSamplingWorker.prefetch(() -> next.fillRows(x, z, mask, 0, SIZE));
            }
        }
        return current;
    }
}
