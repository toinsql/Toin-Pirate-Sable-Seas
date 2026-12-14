package com.toin.piratesableseas.client;

import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.OceanSamplingWorker;
import java.util.concurrent.CompletableFuture;

/** Last frame predicts which positions to evaluate, never their heights or water coverage. */
final class NearWavePrepass {
    private final boolean[] mask;
    private final float[] height, crest;
    private final double[] rest = new double[2];
    private final GerstnerOcean.MeshSample sample = new GerstnerOcean.MeshSample();
    private int x, z, width;
    private double time;
    private GerstnerOcean.MeshSpectrum spectrum;
    private CompletableFuture<Void> pending;

    NearWavePrepass(int capacity) {
        mask = new boolean[capacity];
        height = new float[capacity];
        crest = new float[capacity];
    }

    void start(int minX, int minZ, int count, double seconds, boolean[] water, float[] activity) {
        if (pending != null) {
            if (!pending.isDone()) return;
            pending.join();
        }
        x = minX;
        z = minZ;
        width = count;
        time = seconds;
        spectrum = new GerstnerOcean.MeshSpectrum();
        for (int i = 0; i < count * count; i++) mask[i] = water[i] && activity[i] > 0;
        pending = OceanSamplingWorker.prefetch(this::fill);
    }

    private void fill() {
        for (int row = 0; row < width; row++) {
            for (int col = 0; col < width; col++) {
                int i = row * width + col;
                if (!mask[i]) continue;
                spectrum.sample(x + row, z + col, time, rest, sample);
                height[i] = sample.height();
                crest[i] = sample.crestFoam();
            }
        }
    }

    boolean copyIfReady(int minX, int minZ, int count, double seconds, int octaves,
            boolean[] water, float[] factors, float[] shore, float[] heights, float[] crests) {
        if (pending == null || !pending.isDone() || seconds != time || minX != x || minZ != z
                || width != count || !spectrum.isCurrent(octaves)) return false;
        pending.join();
        for (int i = 0; i < count * count; i++) {
            if (!water[i] || Math.max(factors[i], shore[i]) <= 0) continue;
            if (!mask[i]) {
                // A newly active column was absent from the prediction.
                spectrum.sample(x + i / width, z + i % width, time, rest, sample);
                heights[i] = sample.height();
                crests[i] = sample.crestFoam();
            } else {
                heights[i] = height[i];
                crests[i] = crest[i];
            }
        }
        return spectrum.isCurrent(octaves);
    }
}
