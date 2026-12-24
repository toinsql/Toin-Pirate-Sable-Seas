package com.toin.piratesableseas.surf;

import java.util.Arrays;

/**
 * Turns terrain into surf: marches crests outwards from a rounded shoreline at the speed the depth allows,
 * then walks back in to find where each one has room to grow and where it has to break. Generated coasts drop off
 * a few blocks from the beach, where no wave would have the space to fall, so beaches get a sandbar on top of
 * their seabed that only the surf feels. Walls keep the depth they have.
 * Owns its scratch memory, so keep one per thread.
 */
public final class SurfSolver {
    /** Blocks read around a tile. Nothing farther can change it. */
    public static final int MARGIN = 48;
    public static final int W = SurfTile.SIZE + 2 * MARGIN;
    private static final double SEA_LIMIT = MARGIN - 2;
    private static final double LAND_LIMIT = 13;
    private static final double LAND_SPEED = 1.5;
    /** The sheet of the swash starts this far out, and the still water lies a ninth of a block under the sea plane. */
    private static final double SHALLOWS = 4;
    private static final float STILL = -1 / 9f;
    private static final float FAR = Float.POSITIVE_INFINITY;

    private final float[] wet = new float[W * W], bed = new float[W * W], swap = new float[W * W];
    private final float[] time = new float[W * W], along = new float[W * W];
    private final float[] reach = new float[W * W], shoaling = new float[W * W], open = new float[W * W];
    private final float[] energy = new float[W * W], climb = new float[W * W], bar = new float[W * W];
    private final int[] parent = new int[W * W], second = new int[W * W];
    private final float[] share = new float[W * W];
    private final boolean[] done = new boolean[W * W];
    private final int[] order = new int[W * W];
    private final int[] rank = new int[W * W];
    private final float[] fell = new float[W * W * SurfTile.LEVELS], kept = new float[W * W * SurfTile.LEVELS];
    private final Heap heap = new Heap(W * W * 2);
    private int tileX, tileZ;

    /** Reads a window of {@link #W} columns that starts {@link #MARGIN} blocks before the tile. */
    public SurfTile solve(SurfTerrain in, int tileX, int tileZ) {
        var tile = new SurfTile(tileX, tileZ);
        Arrays.fill(tile.time, Float.NaN);
        if (!mixed(in)) {
            tile.finish();
            return tile;
        }
        shoreline(in);
        beaches(in);
        Arrays.fill(time, FAR);
        Arrays.fill(done, false);
        this.tileX = tileX;
        this.tileZ = tileZ;
        int sea = march(true, 0);
        int all = march(false, sea);
        approach(in, sea);
        inland(sea, all);
        walls(in, sea);
        round();
        breaking(sea);
        corners(tile);
        swash(in, tile, sea, all);
        cliffs(in, tile);
        tile.finish();
        return tile;
    }

    private static boolean mixed(SurfTerrain in) {
        boolean dry = false, water = false;
        for (byte d : in.depth) {
            dry |= d == 0;
            water |= d > 0;
        }
        return dry && water;
    }

    /** Blurs the block edges, so lone posts and single notches do not bend the waves. */
    private void shoreline(SurfTerrain in) {
        for (int i = 0; i < W * W; i++) {
            boolean water = in.depth[i] != 0;
            wet[i] = water ? 1 : 0;
            bed[i] = in.depth[i] < 0 ? 8 : in.depth[i];
        }
        for (int pass = 0; pass < 2; pass++) {
            blur(wet);
            blur(bed);
        }
        for (int i = 0; i < W * W; i++) bed[i] = wet[i] > 0.05f ? Math.max(0.6f, bed[i] / wet[i]) : 0.6f;
        blur(bed);
    }

    /** How much of a beach the nearest shore is: 1 on ground the swash can climb, 0 in front of a wall. */
    private void beaches(SurfTerrain in) {
        for (int i = 0; i < W * W; i++) bar[i] = wall(in, i) ? 1 : 0;
        for (int pass = 0; pass < 5; pass++) blur(bar);
        for (int i = 0; i < W * W; i++) bar[i] = (float) (1 - SurfMath.smooth(0.12, 0.34, bar[i]));
    }

    /** Depth the surf feels this far from the shore. The bar has gaps, where the waves break later and the water runs back out. */
    private float felt(int i, float along, float beach) {
        if (beach <= 0) return bed[i];
        int x = tileX - MARGIN + i / W, z = tileZ - MARGIN + i % W;
        double gaps = Math.sin(x * 0.052 + z * 0.031 + 2) + Math.sin(z * 0.047 - x * 0.036);
        float sand = (float) (0.75 + along * (0.15 + 0.022 * gaps));
        return sand >= bed[i] ? bed[i] : bed[i] + beach * (sand - bed[i]);
    }

    /** Five-tap binomial in both directions. */
    private void blur(float[] v) {
        for (int x = 0; x < W; x++) for (int z = 0; z < W; z++) {
            int row = x * W;
            swap[row + z] = (v[row + Math.max(z - 2, 0)] + v[row + Math.min(z + 2, W - 1)]
                    + 4 * (v[row + Math.max(z - 1, 0)] + v[row + Math.min(z + 1, W - 1)]) + 6 * v[row + z]) / 16;
        }
        for (int x = 0; x < W; x++) {
            int a = Math.max(x - 2, 0) * W, b = Math.max(x - 1, 0) * W, c = x * W;
            int d = Math.min(x + 1, W - 1) * W, e = Math.min(x + 2, W - 1) * W;
            for (int z = 0; z < W; z++)
                v[c + z] = (swap[a + z] + swap[e + z] + 4 * (swap[b + z] + swap[d + z]) + 6 * swap[c + z]) / 16;
        }
    }

    private boolean side(int i, boolean sea) {
        return wet[i] > 0.5f == sea;
    }

    /** Fast marching away from the half-wet contour. Returns the end of the accepted cells in {@link #order}. */
    private int march(boolean sea, int count) {
        heap.clear();
        for (int x = 1; x < W - 1; x++) for (int z = 1; z < W - 1; z++) {
            int i = x * W + z;
            if (!side(i, sea)) continue;
            double inverse = 0;
            for (int axis = 0; axis < 2; axis++) {
                int step = axis == 0 ? W : 1;
                double near = Double.POSITIVE_INFINITY;
                for (int n = i - step; n <= i + step; n += 2 * step)
                    if (!side(n, sea)) near = Math.min(near, (wet[i] - 0.5) / (wet[i] - wet[n]));
                if (near < 2) inverse += 1 / Math.max(1e-4, near * near);
            }
            if (inverse == 0) continue;
            along[i] = (float) (1 / Math.sqrt(inverse));
            time[i] = (float) (along[i] / (sea ? SurfMath.speed(felt(i, along[i], bar[i])) : LAND_SPEED));
            parent[i] = second[i] = -1;
            heap.push(time[i], i);
        }
        double limit = sea ? SEA_LIMIT : LAND_LIMIT;
        while (!heap.isEmpty()) {
            float key = heap.key();
            int i = heap.pop();
            if (done[i] || key > time[i]) continue;
            done[i] = true;
            order[count++] = i;
            if (along[i] > limit) continue;
            int x = i / W, z = i % W;
            if (x > 0) relax(i - W, sea);
            if (x < W - 1) relax(i + W, sea);
            if (z > 0) relax(i - 1, sea);
            if (z < W - 1) relax(i + 1, sea);
        }
        return count;
    }

    private void relax(int i, boolean sea) {
        if (done[i] || !side(i, sea)) return;
        int x = i / W, z = i % W;
        int nx = nearest(x > 0 ? i - W : -1, x < W - 1 ? i + W : -1, sea);
        int nz = nearest(z > 0 ? i - 1 : -1, z < W - 1 ? i + 1 : -1, sea);
        double slow = 1 / LAND_SPEED;
        if (sea) {
            int from = nz < 0 || nx >= 0 && time[nx] <= time[nz] ? nx : nz;
            bar[i] = bar[from];
            slow = 1 / SurfMath.speed(felt(i, along[from] + 1, bar[i]));
        }
        double tx = nx < 0 ? FAR : time[nx], tz = nz < 0 ? FAR : time[nz];
        double t = Math.abs(tx - tz) < slow
                ? (tx + tz + Math.sqrt(2 * slow * slow - (tx - tz) * (tx - tz))) / 2 : Math.min(tx, tz) + slow;
        if (t >= time[i]) return;
        double wx = nx < 0 ? 0 : Math.max(0, t - tx) / slow, wz = nz < 0 ? 0 : Math.max(0, t - tz) / slow;
        double sum = wx + wz;
        time[i] = (float) t;
        along[i] = (float) (((wx > 0 ? wx * along[nx] : 0) + (wz > 0 ? wz * along[nz] : 0) + 1) / sum);
        boolean first = wx >= wz;
        parent[i] = first ? nx : nz;
        second[i] = Math.min(wx, wz) > 0 ? first ? nz : nx : -1;
        share[i] = (float) (Math.max(wx, wz) / sum);
        heap.push((float) t, i);
    }

    private int nearest(int a, int b, boolean sea) {
        boolean useA = a >= 0 && done[a] && side(a, sea), useB = b >= 0 && done[b] && side(b, sea);
        return useA && (!useB || time[a] <= time[b]) ? a : useB ? b : -1;
    }

    /** From the far end of every path back to the beach: room to grow, shallowest water met, open sea or not. */
    private void approach(SurfTerrain in, int sea) {
        for (int k = 0; k < sea; k++) {
            int i = order[k];
            if (second[i] >= 0) bar[i] = share[i] * bar[parent[i]] + (1 - share[i]) * bar[second[i]];
            bed[i] = felt(i, along[i], bar[i]);
            reach[i] = along[i];
            shoaling[i] = (float) SurfMath.shoaling(bed[i]);
            open[i] = in.ocean[i] ? 1 : 0;
        }
        for (int k = sea - 1; k >= 0; k--) {
            int i = order[k];
            for (int n = 0; n < 2; n++) {
                int p = n == 0 ? parent[i] : second[i];
                if (p < 0 || n == 1 && share[i] > 0.7f) continue;
                reach[p] = Math.max(reach[p], reach[i]);
                // Past a reef the wave slowly gathers itself again.
                shoaling[p] = Math.max(shoaling[p], shoaling[i] * 0.975f);
                open[p] = Math.max(open[p], open[i]);
            }
        }
        for (int k = 0; k < sea; k++) {
            int i = order[k];
            energy[i] = (float) SurfMath.smooth(11, 30, reach[i]) * open[i];
        }
    }

    /** Dry cells inherit the surf of the shore in front of them. */
    private void inland(int sea, int all) {
        for (int k = sea; k < all; k++) {
            int i = order[k];
            time[i] = -time[i];
            along[i] = -along[i];
        }
        for (int k = sea; k < all; k++) {
            int i = order[k];
            if (parent[i] < 0) {
                float best = 0;
                int x = i / W, z = i % W;
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                    int nx = x + dx, nz = z + dz;
                    if (nx < 0 || nz < 0 || nx >= W || nz >= W) continue;
                    int n = nx * W + nz;
                    if (done[n] && wet[n] > 0.5f) best = Math.max(best, energy[n]);
                }
                energy[i] = best;
            } else {
                energy[i] = second[i] < 0 ? energy[parent[i]]
                        : share[i] * energy[parent[i]] + (1 - share[i]) * energy[second[i]];
            }
        }
    }

    /** One light blur over the solved cells hides the grid without moving the shoreline. */
    private void round() {
        ease(time);
        ease(time);
        ease(along);
        for (int i = 0; i < 3; i++) ease(energy);
        for (int i = 0; i < 2; i++) ease(shoaling);
    }

    /** A broken wave calms down over water that would not break it, gone after a few blocks at this part of the strain. */
    private static final float CALM = 0.8f;
    private static final float NEVER = 9;

    /**
     * Follows every crest in from the open sea and notes when it breaks, for waves of a few heights. Each cell takes the
     * state from the cells the crest comes from, so a bump of the seabed cannot start a wave over between two frames.
     */
    private void breaking(int sea) {
        final int levels = SurfTile.LEVELS;
        for (int k = 0; k < sea; k++) rank[order[k]] = k;
        for (int k = sea - 1; k >= 0; k--) {
            int i = order[k], a = beside(i, W, k, true), b = beside(i, 1, k, true);
            float ga = a < 0 ? 0 : Math.max(0, time[a] - time[i]), gb = b < 0 ? 0 : Math.max(0, time[b] - time[i]), sum = ga + gb;
            float wa = sum > 0 ? ga / sum : 0, wb = sum > 0 ? gb / sum : 0, dt = sum > 0 ? (ga * ga + gb * gb) / sum : 0;
            float blocks = dt * (float) SurfMath.speed(bed[i]), from = sum > 0 ? (ga > 0 ? wa * shoaling[a] : 0) + (gb > 0 ? wb * shoaling[b] : 0) : 0;
            for (int l = 0; l < levels; l++) {
                float height = HEIGHTS[l], strain = height * shoaling[i], seconds = -NEVER, left = 1;
                if (sum == 0) {
                    if (strain >= 1) seconds = NEVER;
                } else {
                    float sa = ga > 0 ? fell[a * levels + l] : -NEVER, sb = gb > 0 ? fell[b * levels + l] : -NEVER;
                    left = (ga > 0 ? wa * kept[a * levels + l] : 0) + (gb > 0 ? wb * kept[b * levels + l] : 0);
                    if ((sa > 0 ? wa : 0) + (sb > 0 ? wb : 0) >= 0.5f) {
                        seconds = wa * Math.max(sa, 0) + wb * Math.max(sb, 0) + dt;
                        left += strain >= 1 ? 0.5f * blocks : -blocks * (0.02f + 0.3f * Math.min(1, (1 - strain) / (1 - CALM)));
                        if (left < 0.05f) {
                            seconds = -NEVER;
                            left = 0;
                        }
                    } else {
                        left += 0.34f * blocks;
                        if (strain >= 1) seconds = Math.max(1e-3f, dt * Math.min(1, (strain - 1) / Math.max(1e-4f, strain - height * from)));
                    }
                }
                fell[i * levels + l] = Math.min(seconds, NEVER);
                kept[i * levels + l] = Math.min(left, 1);
            }
        }
        // And back out, for the waves that have not broken yet: how long until they do.
        for (int k = 0; k < sea; k++) {
            int i = order[k], a = beside(i, W, k, false), b = beside(i, 1, k, false);
            float ga = a < 0 ? 0 : Math.max(0, time[i] - time[a]), gb = b < 0 ? 0 : Math.max(0, time[i] - time[b]), sum = ga + gb;
            if (sum == 0) continue;
            float dt = (ga * ga + gb * gb) / sum;
            for (int l = 0; l < levels; l++) {
                if (fell[i * levels + l] > 0) continue;
                float sa = ga > 0 ? Math.min(dt, fell[a * levels + l]) : 0, sb = gb > 0 ? Math.min(dt, fell[b * levels + l]) : 0;
                fell[i * levels + l] = Math.clamp((ga * sa + gb * sb) / sum - dt, -NEVER, 0);
            }
        }
    }

    private static final float[] HEIGHTS = new float[SurfTile.LEVELS];
    static {
        for (int l = 0; l < HEIGHTS.length; l++) HEIGHTS[l] = (float) SurfTile.height(l);
    }

    /** The neighbour on this axis that the crest reaches first on its way in, or last. */
    private int beside(int i, int step, int k, boolean before) {
        int a = i - step, b = i + step;
        boolean useA = a >= 0 && (step == W || i % W > 0) && done[a] && wet[a] > 0.5f && rank[a] > k == before;
        boolean useB = b < W * W && (step == W || i % W < W - 1) && done[b] && wet[b] > 0.5f && rank[b] > k == before;
        return useA && (!useB || rank[a] > rank[b] == before) ? a : useB ? b : -1;
    }

    private void ease(float[] v) {
        System.arraycopy(v, 0, swap, 0, v.length);
        for (int x = 1; x < W - 1; x++) for (int z = 1; z < W - 1; z++) {
            int i = x * W + z;
            if (!done[i]) continue;
            double sum = 4 * swap[i], weight = 4;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                int n = i + dx * W + dz;
                if (n == i || !done[n] || v == shoaling && wet[n] <= 0.5f) continue;
                double w = dx == 0 || dz == 0 ? 2 : 1;
                sum += w * swap[n];
                weight += w;
            }
            v[i] = (float) (sum / weight);
        }
    }

    /** Ground too high for the swash: the wave has to stop here. */
    private static boolean wall(SurfTerrain in, int i) {
        return in.depth[i] == 0 && in.top[i] > 1.2 * SurfTerrain.UNITS;
    }

    /** A wave that comes in over deep water meets a wall unbroken and falls against it. */
    private void walls(SurfTerrain in, int sea) {
        for (int k = 0; k < sea && along[order[k]] < 6; k++) {
            int i = order[k], x = i / W, z = i % W, count = 0;
            if (along[i] > 2.6f || x < 2 || z < 2 || x > W - 3 || z > W - 3) continue;
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) if (wall(in, i + dx * W + dz)) count++;
            // Fewer than that is a post, not a wall.
            if (count > 3) shoaling[i] = Math.max(shoaling[i], 3);
        }
    }

    private void cliffs(SurfTerrain in, SurfTile tile) {
        for (int pass = 0; pass < 2; pass++) {
            int count = 0;
            for (int x = 0; x < SurfTile.SIZE; x++) for (int z = 0; z < SurfTile.SIZE; z++) {
                int i = (x + MARGIN) * W + z + MARGIN;
                if (in.depth[i] <= 0 || !done[i] || energy[i] < 0.1f) continue;
                for (int side = 0; side < 4; side++) {
                    int dx = side == 0 ? -1 : side == 1 ? 1 : 0, dz = side == 2 ? -1 : side == 3 ? 1 : 0;
                    int across = dx == 0 ? W : 1, n = i + dx * W + dz;
                    if (!wall(in, n) || !wall(in, n - across) && !wall(in, n + across)) continue;
                    if (pass == 1) {
                        tile.cliffEdge[count * 4] = x + (dx > 0 ? 1 : 0);
                        tile.cliffEdge[count * 4 + 1] = z + (dz > 0 ? 1 : 0);
                        tile.cliffEdge[count * 4 + 2] = x + (dx < 0 ? 0 : 1);
                        tile.cliffEdge[count * 4 + 3] = z + (dz < 0 ? 0 : 1);
                        tile.cliffOut[count * 2] = -dx;
                        tile.cliffOut[count * 2 + 1] = -dz;
                        tile.cliffEnergy[count] = energy[i];
                    }
                    count++;
                }
            }
            if (pass == 1) break;
            tile.cliffCount = count;
            tile.cliffEdge = new float[count * 4];
            tile.cliffOut = new float[count * 2];
            tile.cliffEnergy = new float[count];
        }
    }

    private void corners(SurfTile tile) {
        tile.fell = new byte[SurfTile.N * SurfTile.N * SurfTile.LEVELS];
        tile.kept = new byte[tile.fell.length];
        for (int x = 0; x < SurfTile.N; x++) for (int z = 0; z < SurfTile.N; z++) {
            int c = SurfTile.corner(x, z);
            int i11 = (x + MARGIN) * W + z + MARGIN, i10 = i11 - 1, i01 = i11 - W, i00 = i01 - 1;
            if (!done[i00] || !done[i01] || !done[i10] || !done[i11]) continue;
            float t = (time[i00] + time[i01] + time[i10] + time[i11]) / 4;
            float gx = time[i10] + time[i11] - time[i00] - time[i01];
            float gz = time[i01] + time[i11] - time[i00] - time[i10];
            float length = (float) Math.sqrt(gx * gx + gz * gz);
            tile.time[c] = t;
            tile.distance[c] = (along[i00] + along[i01] + along[i10] + along[i11]) / 4;
            tile.toX[c] = length > 1e-5f ? -gx / length : 0;
            tile.toZ[c] = length > 1e-5f ? -gz / length : 0;
            float e = 0, h = 0, s = 0;
            int n = 0;
            for (int k = 0; k < 4; k++) {
                int i = k == 0 ? i00 : k == 1 ? i01 : k == 2 ? i10 : i11;
                e += energy[i];
                h += bed[i];
                if (wet[i] <= 0.5f) continue;
                s += shoaling[i];
                n++;
            }
            // Two shores meeting head on cancel here: their crests cross instead of breaking.
            float agree = Math.min(1, length * (float) SurfMath.speed(h / 4) / 1.5f);
            tile.energy[c] = e / 4 * agree;
            tile.depth[c] = h / 4;
            tile.shoaling[c] = n == 0 ? (float) SurfMath.shoaling(0.7) : s / n;
            for (int l = 0; l < SurfTile.LEVELS; l++) {
                float seconds = n == 0 ? NEVER : 0, left = n == 0 ? 1 : 0;
                for (int k = 0; k < 4 && n > 0; k++) {
                    int i = k == 0 ? i00 : k == 1 ? i01 : k == 2 ? i10 : i11;
                    if (wet[i] <= 0.5f) continue;
                    seconds += Math.clamp(fell[i * SurfTile.LEVELS + l], -1.2f, 2f) / n;
                    left += kept[i * SurfTile.LEVELS + l] / n;
                }
                tile.breaking(c, l, seconds, left);
            }
        }
    }

    /** Finds the dry cells the sea can climb to, one step at a time. */
    private void swash(SurfTerrain in, SurfTile tile, int sea, int all) {
        Arrays.fill(climb, FAR);
        heap.clear();
        for (int k = 0; k < all; k++) {
            int i = order[k];
            if (in.depth[i] != 0 || in.top[i] == SurfTerrain.BLOCKED || along[i] < -LAND_LIMIT) continue;
            int x = i / W, z = i % W;
            if (x == 0 || z == 0 || x == W - 1 || z == W - 1) continue;
            float up = Math.max(0, in.top[i]) / (float) SurfTerrain.UNITS;
            if (up > 1.2f || in.depth[i - W] == 0 && in.depth[i + W] == 0 && in.depth[i - 1] == 0 && in.depth[i + 1] == 0) continue;
            climb[i] = up;
            heap.push(up, i);
        }
        while (!heap.isEmpty()) {
            float key = heap.key();
            int i = heap.pop();
            if (key > climb[i]) continue;
            int x = i / W, z = i % W;
            for (int k = 0; k < 4; k++) {
                int n = k == 0 ? i - W : k == 1 ? i + W : k == 2 ? i - 1 : i + 1;
                if (k == 0 && x == 0 || k == 1 && x == W - 1 || k == 2 && z == 0 || k == 3 && z == W - 1) continue;
                if (!done[n] || in.depth[n] != 0 || in.top[n] == SurfTerrain.BLOCKED) continue;
                float rise = (in.top[n] - in.top[i]) / (float) SurfTerrain.UNITS;
                float total = climb[i] + Math.max(0, rise);
                if (rise > 1.2f || total > 3 || total >= climb[n]) continue;
                climb[n] = total;
                heap.push(total, n);
            }
        }
        int count = 0;
        for (int pass = 0; pass < 2; pass++) {
            if (pass == 1) {
                tile.shoreCount = count;
                tile.shoreCell = new int[count];
                tile.shoreTop = new float[count];
                tile.shoreWater = new boolean[count];
                tile.shoreWall = new float[count * 4];
                tile.shoreRun = new float[count * 4];
                tile.shoreEnergy = new float[count];
                tile.shoreToX = new float[count];
                tile.shoreToZ = new float[count];
                count = 0;
            }
            for (int x = 0; x < SurfTile.SIZE; x++) for (int z = 0; z < SurfTile.SIZE; z++) {
                int i = (x + MARGIN) * W + z + MARGIN;
                boolean water = in.depth[i] > 0;
                if (!done[i] || !water && climb[i] == FAR || energy[i] < 0.02f) continue;
                if (water ? along[i] > SHALLOWS : -along[i] + SurfMath.CLIMB * climb[i] > LAND_LIMIT) continue;
                if (pass == 1) {
                    tile.shoreCell[count] = SurfTile.corner(x, z);
                    tile.shoreTop[count] = water ? STILL : in.top[i] / (float) SurfTerrain.UNITS;
                    tile.shoreWater[count] = water;
                    tile.shoreEnergy[count] = energy[i];
                    for (int k = 0; k < 4; k++) {
                        int n = k == 0 ? i - W : k == 1 ? i + W : k == 2 ? i - 1 : i + 1;
                        float top = in.depth[n] != 0 ? STILL : in.top[n] == SurfTerrain.BLOCKED ? 4 : in.top[n] / (float) SurfTerrain.UNITS;
                        tile.shoreWall[count * 4 + k] = Math.clamp(top - tile.shoreTop[count], 0, 1.5f);
                    }
                    float up = water ? 0 : (float) SurfMath.CLIMB * climb[i];
                    tile.shoreRun[count * 4] = run(i, -W, -1) + up;
                    tile.shoreRun[count * 4 + 1] = run(i, -W, 1) + up;
                    tile.shoreRun[count * 4 + 2] = run(i, W, 1) + up;
                    tile.shoreRun[count * 4 + 3] = run(i, W, -1) + up;
                    float gx = slope(i, W), gz = slope(i, 1), length = (float) Math.hypot(gx, gz);
                    tile.shoreToX[count] = length > 1e-5f ? -gx / length : 0;
                    tile.shoreToZ[count] = length > 1e-5f ? -gz / length : 0;
                }
                count++;
            }
        }
    }

    private float run(int i, int dx, int dz) {
        float sum = 0;
        int n = 0;
        for (int k = 0; k < 4; k++) {
            int c = i + ((k & 1) == 0 ? 0 : dx) + ((k & 2) == 0 ? 0 : dz);
            if (!done[c]) continue;
            sum -= along[c];
            n++;
        }
        return sum / n;
    }

    private float slope(int i, int step) {
        float a = done[i - step] ? along[i - step] : along[i], b = done[i + step] ? along[i + step] : along[i];
        return b - a;
    }

    /** Binary heap of cells by key. Stale entries are skipped by the caller. */
    private static final class Heap {
        private float[] keys;
        private int[] cells;
        private int size;

        Heap(int capacity) {
            keys = new float[capacity];
            cells = new int[capacity];
        }

        void clear() { size = 0; }
        boolean isEmpty() { return size == 0; }
        float key() { return keys[0]; }

        void push(float key, int cell) {
            if (size == keys.length) {
                keys = Arrays.copyOf(keys, size * 2);
                cells = Arrays.copyOf(cells, size * 2);
            }
            int at = size++;
            while (at > 0) {
                int up = (at - 1) >> 1;
                if (keys[up] <= key) break;
                keys[at] = keys[up];
                cells[at] = cells[up];
                at = up;
            }
            keys[at] = key;
            cells[at] = cell;
        }

        int pop() {
            int cell = cells[0];
            float key = keys[--size];
            int moved = cells[size], at = 0;
            while (true) {
                int down = 2 * at + 1;
                if (down >= size) break;
                if (down + 1 < size && keys[down + 1] < keys[down]) down++;
                if (keys[down] >= key) break;
                keys[at] = keys[down];
                cells[at] = cells[down];
                at = down;
            }
            keys[at] = key;
            cells[at] = moved;
            return cell;
        }
    }
}
