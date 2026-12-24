package com.toin.piratesableseas.surf;

import net.minecraft.world.level.Level;

/**
 * The surf under one hull for one tick, on a grid of its own next to the one of the open sea: a breaker is a few
 * blocks wide, so it needs closer points than the swell. Only the points the hull asks about are worked out, and
 * away from the beach there are none.
 */
public final class SurfGrid {
    private static final int SPANS = 20, CHANNELS = 7;
    private double[] nodes = new double[0];
    /** The tick each point was worked out in, counted by {@link #mark}. */
    private int[] known = new int[0];
    private int mark;
    private final SurfMotion.Sample point = new SurfMotion.Sample();
    private Level level;
    private long tick;
    private double ox, oz, step;
    private int nx, nz;
    private boolean any;
    /** Points worked out so far, for the performance log. */
    public static long points;
    /** Result of the last {@link #at}, as in {@link SurfMotion.Sample}. */
    public double height, rise, slopeX, slopeZ, flowX, flowZ, boreX, boreZ;

    /** @return whether waves of a beach can reach the box at all */
    public boolean solve(Level level, double x0, double z0, double x1, double z1, long tick) {
        any = SurfWater.near(level, x0, z0, x1, z1);
        if (!any) return false;
        this.level = level;
        this.tick = tick;
        step = Math.max(1, Math.max(x1 - x0, z1 - z0) / SPANS);
        ox = x0;
        oz = z0;
        nx = (int) Math.ceil((x1 - x0) / step) + 1;
        nz = (int) Math.ceil((z1 - z0) / step) + 1;
        mark++;
        if (known.length < nx * nz) {
            known = new int[nx * nz];
            nodes = new double[nx * nz * CHANNELS];
            mark = 1;
        }
        return true;
    }

    /** False where there is nothing to add to the sea. */
    public boolean at(double x, double z) {
        if (!any) return false;
        double a = Math.clamp((x - ox) / step, 0, Math.max(0, nx - 1.000001)), b = Math.clamp((z - oz) / step, 0, Math.max(0, nz - 1.000001));
        int i = (int) a, k = (int) b, right = nx > 1 ? 1 : 0, below = nz > 1 ? 1 : 0;
        int p = node(i, k), r = node(i + right, k), q = node(i, k + below), s = node(i + right, k + below);
        if (nodes[p + 6] + nodes[r + 6] + nodes[q + 6] + nodes[s + 6] == 0) return false;
        a -= i;
        b -= k;
        height = mix(p, r, q, s, a, b);
        rise = mix(p + 1, r + 1, q + 1, s + 1, a, b);
        flowX = mix(p + 2, r + 2, q + 2, s + 2, a, b);
        flowZ = mix(p + 3, r + 3, q + 3, s + 3, a, b);
        boreX = mix(p + 4, r + 4, q + 4, s + 4, a, b);
        boreZ = mix(p + 5, r + 5, q + 5, s + 5, a, b);
        slopeX = ((nodes[r] - nodes[p]) * (1 - b) + (nodes[s] - nodes[q]) * b) / step;
        slopeZ = ((nodes[q] - nodes[p]) * (1 - a) + (nodes[s] - nodes[r]) * a) / step;
        return true;
    }

    private int node(int i, int k) {
        int n = k * nx + i, at = n * CHANNELS;
        if (known[n] == mark) return at;
        known[n] = mark;
        points++;
        nodes[at + 6] = SurfWater.sample(level, ox + i * step, oz + k * step, tick, 0, point) ? 1 : 0;
        nodes[at] = point.height;
        nodes[at + 1] = point.rise;
        nodes[at + 2] = point.flowX;
        nodes[at + 3] = point.flowZ;
        nodes[at + 4] = point.boreX;
        nodes[at + 5] = point.boreZ;
        return at;
    }

    private double mix(int p, int r, int q, int s, double a, double b) {
        return (nodes[p] * (1 - a) + nodes[r] * a) * (1 - b) + (nodes[q] * (1 - a) + nodes[s] * a) * b;
    }
}
