package com.toin.piratesableseas.client;

import java.util.Arrays;
import java.util.Locale;

/** Standalone CPU rasterization measurement, excluding hull queries and rendering. */
final class TrailBench {
    public static void main(String[] args) {
        var field = new TrailField();
        for (int n : new int[]{1, 8, 32}) {
            long[] ns = new long[600];
            var ships = new TrailField.Track[n];
            for (int i = 0; i < n; i++) ships[i] = new TrailField.Track();
            float check = 0;
            for (int t = 0; t < 1000; t++) {
                long start = System.nanoTime();
                field.begin(0, (int)(t * .1));
                for (int i = 0; i < n; i++) {
                    ships[i].move(t, -60 + (i % 8) * 15, t * .1 - (i / 8) * 20, 4.5, 1);
                    ships[i].draw(field, t);
                }
                if (t >= 400) ns[t - 400] = System.nanoTime() - start;
                check += field.foam(-56, (int)(t * .1));
            }
            Arrays.sort(ns);
            System.out.printf(Locale.ROOT, "%d ships median %.3f ms p95 %.3f ms mean %.3f ms check %.1f%n",
                    n, ns[300] * 1e-6, ns[570] * 1e-6, Arrays.stream(ns).average().orElseThrow() * 1e-6, check);
        }
    }
}
