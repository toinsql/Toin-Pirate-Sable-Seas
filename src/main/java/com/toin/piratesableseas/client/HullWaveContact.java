package com.toin.piratesableseas.client;

import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.hull.HullTransformMath;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

/** Sparse one-block mesh displacement in world space, shared by the three ocean LODs. */
final class HullWaveContact {
    static final double CLEARANCE = 0.2;
    private static final double CELL_DIAGONAL = Math.sqrt(2);
    private static final double REACH = CELL_DIAGONAL + 2.5;
    private final Long2FloatOpenHashMap offsets = new Long2FloatOpenHashMap();
    private final LongOpenHashSet chunks = new LongOpenHashSet();
    private final double[] a = new double[3], b = new double[3], c = new double[3];

    void clear() { offsets.clear(); chunks.clear(); }

    void prepare(RenderedOceanSurface ocean, HullInteriorQuery.RenderHulls hulls,
            double cx, double cy, double cz, double radius, double rest) {
        if (hulls.isEmpty()) return;
        for (var view : hulls.windowViews(cx, cy, cz, radius)) {
            for (var strip : view.map().crestMask().contactStrips()) {
                project(view, cx, cy, cz, strip.x0(), strip.y(), strip.z(), a);
                project(view, cx, cy, cz, strip.x1(), strip.y(), strip.z(), b);
                project(view, cx, cy, cz, strip.x0(), strip.y(), strip.z() + 1, c);
                stamp(ocean, a, b, c, rest);
            }
        }
    }

    private static void project(HullInteriorQuery.RenderHulls.WaterView view, double cx, double cy, double cz,
            double x, double y, double z, double[] out) {
        var map = view.map();
        HullTransformMath.localToWorld((x - map.minX() - view.x()) * view.sx(),
                (y - map.minY() - view.y()) * view.sy(), (z - map.minZ() - view.z()) * view.sz(),
                cx, cy, cz, view.qx(), view.qy(), view.qz(), view.qw(), out);
    }

    void stamp(RenderedOceanSurface ocean, double[] origin, double[] endX, double[] endZ, double rest) {
        double ux = endX[0] - origin[0], uz = endX[2] - origin[2], uy = endX[1] - origin[1];
        double vx = endZ[0] - origin[0], vz = endZ[2] - origin[2], vy = endZ[1] - origin[1];
        double det = ux * vz - uz * vx;
        if (det < 1e-6 || origin[1] + Math.max(0, uy) + Math.max(0, vy) <= rest - CLEARANCE) return;
        int minX = (int) Math.ceil(origin[0] + Math.min(0, ux) + Math.min(0, vx) - REACH);
        int maxX = (int) Math.floor(origin[0] + Math.max(0, ux) + Math.max(0, vx) + REACH);
        int minZ = (int) Math.ceil(origin[2] + Math.min(0, uz) + Math.min(0, vz) - REACH);
        int maxZ = (int) Math.floor(origin[2] + Math.max(0, uz) + Math.max(0, vz) + REACH);
        maxX = Math.min(maxX, ocean.maxX);
        maxZ = Math.min(maxZ, ocean.maxZ);
        for (int x = Math.max(minX, ocean.minX); x <= maxX; x++) for (int z = Math.max(minZ, ocean.minZ); z <= maxZ; z++) {
            double dx = x - origin[0], dz = z - origin[2];
            double s = (dx * vz - dz * vx) / det, t = (ux * dz - uz * dx) / det;
            double ds = s - Math.clamp(s, 0, 1), dt = t - Math.clamp(t, 0, 1);
            double distance = Math.hypot(ds * ux + dt * vx, ds * uz + dt * vz);
            if (distance >= REACH) continue;
            double rimY = origin[1] + s * uy + t * vy;
            double raw = ocean.rawHeightAt(x, z);
            if (!Double.isFinite(raw) || raw <= rimY - CLEARANCE) continue;
            // All vertices of a face touching the rim see the same cap plane. Blend back to
            // the incident crest outside that band. A submerged roof must not dent open sea.
            double influence = (1 - OceanMeshMath.smoothstep(CELL_DIAGONAL, REACH, distance))
                    * OceanMeshMath.smoothstep(rest - CLEARANCE, rest, rimY);
            float delta = (float) ((rimY - CLEARANCE - raw) * influence);
            long key = key(x, z);
            if (delta >= offsets.get(key)) continue;
            offsets.put(key, delta);
            chunks.add(key(x >> 4, z >> 4));
            if ((x & 15) == 0) chunks.add(key((x - 1) >> 4, z >> 4));
            if ((z & 15) == 0) chunks.add(key(x >> 4, (z - 1) >> 4));
            if (((x | z) & 15) == 0) chunks.add(key((x - 1) >> 4, (z - 1) >> 4));
        }
    }

    boolean affects(int x, int z, int size) {
        if (chunks.isEmpty() || !chunks.contains(key(x >> 4, z >> 4))) return false;
        return size > 1 || offsets.containsKey(key(x, z)) || offsets.containsKey(key(x + 1, z))
                || offsets.containsKey(key(x, z + 1)) || offsets.containsKey(key(x + 1, z + 1));
    }

    float at(int x, int z) { return offsets.get(key(x, z)); }

    float at(double x, double z) {
        int i = (int) Math.floor(x), j = (int) Math.floor(z);
        if (chunks.isEmpty() || !chunks.contains(key(i >> 4, j >> 4))) return 0;
        return HullSurfaceMask.interpolate(at(i, j), at(i, j + 1), at(i + 1, j + 1), at(i + 1, j),
                (float) (x - i), (float) (z - j));
    }

    private static long key(int x, int z) { return (long) x << 32 | (z & 0xffffffffL); }
}
