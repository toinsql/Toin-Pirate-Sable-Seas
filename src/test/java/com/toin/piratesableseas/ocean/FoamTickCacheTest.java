package com.toin.piratesableseas.ocean;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FoamTickCacheTest {
    @Test
    void prefetchedFoamUsesCurrentMaskAndRejectsStaleTimeAndWeather() {
        var cache = new FoamTickCache();
        int size = FoamField.GRID_SIZE;
        float[][] factors = new float[size][size];
        double weather = GerstnerOcean.getWeatherIntensity();
        try {
            GerstnerOcean.setWeatherIntensity(1.85);
            for (float[] row : factors) java.util.Arrays.fill(row, 1f);
            int visible = 0;
            for (int tick : new int[] {10, 11, 12, 30, 31, 32}) {
                if (tick == 31) GerstnerOcean.setWeatherIntensity(0);
                int x = tick - 40;
                var grid = cache.prepare(tick, x, -84, factors);
                assertSame(grid, cache.prepare(tick, x, -84, factors));
                for (int i = 0; i < size; i++) {
                    for (int k = 0; k < size; k++) {
                        float factor = (i + k + tick) % 4 * 0.25f;
                        factors[i][k] = factor;
                        double expected = GerstnerOcean.sampleFoamFactor(x + i, k - 84, tick, factor);
                        if (expected > 0) visible++;
                        assertEquals(expected, grid.sample(x + i, k - 84, factor));
                    }
                }
                OceanSamplingWorker.prefetch(() -> {}).join();
            }
            assertTrue(visible > 0);
        } finally {
            GerstnerOcean.setWeatherIntensity(weather);
        }
    }
}
