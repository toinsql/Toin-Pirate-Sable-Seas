package com.toin.piratesableseas.hull;

import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3d;

/** World-space lookup over immutable snapshots prepared on the level tick thread. */
public final class HullInteriorQuery {
    private static final double CELL_SIZE = 64.0;
    private static final Map<Level, Snapshot> SNAPSHOTS = Collections.synchronizedMap(new WeakHashMap<>());
    private static volatile ClientSnapshot clientSnapshot;
    private static final ThreadLocal<Scratch> SCRATCH = ThreadLocal.withInitial(Scratch::new);

    private HullInteriorQuery() {}

    private static final class Scratch {
        final Vector3d point = new Vector3d();
        final double[] local = new double[3];
    }

    private record Candidate(HullInteriorMap map, double ox, double oy, double oz,
            double qx, double qy, double qz, double qw, double sx, double sy, double sz,
            double cx, double cy, double cz, double radiusSquared) {}

    private record ClientSnapshot(Level level, Snapshot snapshot) {}

    private static final class Snapshot {
        final long[] keys;
        final Candidate[][] buckets;
        final Candidate[] large;
        final Candidate[] candidates;
        final boolean hasSublevels;
        double lastX = Double.NaN, lastZ, lastRadius;
        boolean lastNearby;

        Snapshot(long[] keys, Candidate[][] buckets, Candidate[] large, Candidate[] candidates, boolean hasSublevels) {
            this.keys = keys;
            this.buckets = buckets;
            this.large = large;
            this.candidates = candidates;
            this.hasSublevels = hasSublevels;
        }
    }

    /** Rebuilds the spatial index and pose snapshots once per level tick. */
    public static void update(Level level, List<Object> sublevels, long gameTime) {
        if (level == null) return;
        try {
            Map<Long, List<Candidate>> cells = new HashMap<>();
            List<Candidate> large = new ArrayList<>();
            List<Candidate> candidates = new ArrayList<>();
            for (Object sublevel : sublevels) {
                HullInteriorMap map = HullInteriorManager.getOrCompute(level, sublevel, gameTime);
                if (map == null) continue;
                double[] pose = new double[10];
                if (!SableSubLevelHandler.getInteriorTransform(sublevel, pose)) continue;
                Candidate candidate = candidate(map, pose);
                if (candidate == null) continue;
                candidates.add(candidate);
                double radius = Math.sqrt(candidate.radiusSquared);
                int minX = cell(candidate.cx - radius), maxX = cell(candidate.cx + radius);
                int minZ = cell(candidate.cz - radius), maxZ = cell(candidate.cz + radius);
                long width = (long) maxX - minX + 1, depth = (long) maxZ - minZ + 1;
                if (width > 4096 || depth > 4096 || width * depth > 4096) {
                    large.add(candidate);
                    continue;
                }
                for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) {
                    cells.computeIfAbsent(key(x, z), ignored -> new ArrayList<>()).add(candidate);
                }
            }
            int capacity = 1;
            while (capacity < cells.size() * 2) capacity <<= 1;
            long[] keys = new long[capacity];
            Candidate[][] buckets = new Candidate[capacity][];
            for (Map.Entry<Long, List<Candidate>> item : cells.entrySet()) {
                long key = item.getKey();
                int slot = slot(key, capacity - 1);
                while (buckets[slot] != null) slot = (slot + 1) & (capacity - 1);
                keys[slot] = key;
                buckets[slot] = item.getValue().toArray(Candidate[]::new);
            }
            SNAPSHOTS.put(level, new Snapshot(keys, buckets, large.toArray(Candidate[]::new),
                    candidates.toArray(Candidate[]::new), !sublevels.isEmpty()));
        } catch (Throwable ignored) {
            SNAPSHOTS.remove(level);
        }
    }

    /** Uses the tick snapshot and caches the result for identical camera coordinates and radius. */
    public static boolean hasNearbySubLevels(Level level, double x, double z, double radius) {
        if (level == null || !Double.isFinite(x) || !Double.isFinite(z) || !Double.isFinite(radius) || radius < 0) return false;
        Snapshot snapshot = SNAPSHOTS.get(level);
        if (snapshot == null || !snapshot.hasSublevels || snapshot.candidates.length == 0) return false;
        synchronized (snapshot) {
            if (snapshot.lastX == x && snapshot.lastZ == z && snapshot.lastRadius == radius) {
                if (snapshot.lastNearby) SCRATCH.get();
                return snapshot.lastNearby;
            }
            boolean nearby = false;
            for (Candidate candidate : snapshot.candidates) {
                double dx = candidate.cx - x, dz = candidate.cz - z;
                double reach = radius + Math.sqrt(candidate.radiusSquared);
                if (dx * dx + dz * dz <= reach * reach) {
                    nearby = true;
                    break;
                }
            }
            snapshot.lastX = x;
            snapshot.lastZ = z;
            snapshot.lastRadius = radius;
            snapshot.lastNearby = nearby;
            if (nearby) SCRATCH.get();
            return nearby;
        }
    }

    /** Broad phase for render quads. Does not replace the cached camera proximity query. */
    public static boolean mayOverlap(Level level, double minX, double maxX, double minY, double maxY,
            double minZ, double maxZ) {
        Snapshot snapshot = SNAPSHOTS.get(level);
        if (snapshot == null) return false;
        for (Candidate candidate : snapshot.candidates) {
            double dx = Math.max(0, Math.max(minX - candidate.cx, candidate.cx - maxX));
            double dy = Math.max(0, Math.max(minY - candidate.cy, candidate.cy - maxY));
            double dz = Math.max(0, Math.max(minZ - candidate.cz, candidate.cz - maxZ));
            if (dx * dx + dy * dy + dz * dz <= candidate.radiusSquared) return true;
        }
        return false;
    }

    /**
     * The indexed broad phase visits only sublevels whose sphere overlaps the point's
     * horizontal cell, plus exceptionally large sublevels. After thread-local
     * initialization the lookup allocates nothing.
     */
    public static boolean isDryInterior(Level level, double x, double y, double z) {
        if (level == null || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return false;
        return isDryInterior(SNAPSHOTS.get(level), x, y, z);
    }

    /** Publishes the current client tick's already-built snapshot to chunk workers. */
    public static void publishClientSnapshot(Level level) {
        clientSnapshot = level == null ? null : new ClientSnapshot(level, SNAPSHOTS.get(level));
    }

    /** Releases snapshots on both logical sides when a level is unloaded. */
    public static void unload(Level level) {
        SNAPSHOTS.remove(level);
        ClientSnapshot published = clientSnapshot;
        if (published != null && published.level == level) clientSnapshot = null;
    }

    /** Reads only an immutable snapshot and thread-local scratch; safe on chunk workers. */
    public static boolean isDryInteriorClientSnapshot(Level level, double x, double y, double z) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return false;
        ClientSnapshot published = clientSnapshot;
        return published != null && published.level == level && isDryInterior(published.snapshot, x, y, z);
    }

    private static boolean isDryInterior(Snapshot snapshot, double x, double y, double z) {
        if (snapshot == null || !snapshot.hasSublevels) return false;
        long key = key(cell(x), cell(z));
        int mask = snapshot.keys.length - 1;
        int slot = slot(key, mask);
        while (snapshot.buckets[slot] != null && snapshot.keys[slot] != key) slot = (slot + 1) & mask;
        Candidate[] candidates = snapshot.buckets[slot];
        if (candidates == null && snapshot.large.length == 0) return false;
        Scratch scratch = SCRATCH.get();
        Vector3d point = scratch.point.set(x, y, z);
        return contains(candidates, point, scratch.local) || contains(snapshot.large, point, scratch.local);
    }

    private static boolean contains(Candidate[] candidates, Vector3d point, double[] local) {
        if (candidates == null) return false;
        for (int i = 0; i < candidates.length; i++) {
            Candidate c = candidates[i];
            double dx = point.x - c.cx, dy = point.y - c.cy, dz = point.z - c.cz;
            if (dx * dx + dy * dy + dz * dz > c.radiusSquared) continue;
            HullTransformMath.worldToLocal(point.x, point.y, point.z, c.ox, c.oy, c.oz,
                    c.qx, c.qy, c.qz, c.qw, local);
            if (c.map.isInterior(Mth.floor(local[0] / c.sx), Mth.floor(local[1] / c.sy), Mth.floor(local[2] / c.sz))) return true;
        }
        return false;
    }

    /** AABB alone has no eye height; use its top-center point just inside the box. */
    public static boolean isDryInteriorAabb(Level level, AABB box) {
        if (box == null) return false;
        double x = (box.minX + box.maxX) * 0.5, z = (box.minZ + box.maxZ) * 0.5;
        return isDryInterior(level, x, (box.minY + box.maxY) * 0.5, z)
                && isDryInterior(level, x, Math.nextDown(box.maxY), z);
    }

    private static Candidate candidate(HullInteriorMap map, double[] p) {
        for (double value : p) if (!Double.isFinite(value)) return null;
        double norm = Math.sqrt(p[3] * p[3] + p[4] * p[4] + p[5] * p[5] + p[6] * p[6]);
        if (!(norm > 0.0) || !Double.isFinite(norm) || p[7] == 0 || p[8] == 0 || p[9] == 0) return null;
        double qx = p[3] / norm, qy = p[4] / norm, qz = p[5] / norm, qw = p[6] / norm;
        double x = ((double) map.minX() + map.maxX() + 1.0) * 0.5 * p[7];
        double y = ((double) map.minY() + map.maxY() + 1.0) * 0.5 * p[8];
        double z = ((double) map.minZ() + map.maxZ() + 1.0) * 0.5 * p[9];
        double tx = 2 * (qy * z - qz * y), ty = 2 * (qz * x - qx * z), tz = 2 * (qx * y - qy * x);
        double cx = p[0] + x + qw * tx + qy * tz - qz * ty;
        double cy = p[1] + y + qw * ty + qz * tx - qx * tz;
        double cz = p[2] + z + qw * tz + qx * ty - qy * tx;
        double hx = ((double) map.maxX() - map.minX() + 1) * 0.5 * p[7];
        double hy = ((double) map.maxY() - map.minY() + 1) * 0.5 * p[8];
        double hz = ((double) map.maxZ() - map.minZ() + 1) * 0.5 * p[9];
        if (!Double.isFinite(cx) || !Double.isFinite(cy) || !Double.isFinite(cz)
                || Math.abs(cx) > 30_000_000 || Math.abs(cz) > 30_000_000) return null;
        double radiusSquared = hx * hx + hy * hy + hz * hz;
        if (!Double.isFinite(radiusSquared)) return null;
        return new Candidate(map, p[0], p[1], p[2], qx, qy, qz, qw, p[7], p[8], p[9], cx, cy, cz, radiusSquared);
    }

    private static int cell(double coordinate) { return (int) Math.floor(coordinate / CELL_SIZE); }
    private static long key(int x, int z) { return ((long) x << 32) | (z & 0xffffffffL); }
    private static int slot(long key, int mask) {
        key ^= key >>> 33;
        key *= 0xff51afd7ed558ccdL;
        key ^= key >>> 33;
        return (int) key & mask;
    }
}
