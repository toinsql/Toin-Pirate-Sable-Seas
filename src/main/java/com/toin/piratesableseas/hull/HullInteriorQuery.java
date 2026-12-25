package com.toin.piratesableseas.hull;

import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import com.toin.piratesableseas.flood.ClientFloodCache;
import com.toin.piratesableseas.flood.ShipFloodManager;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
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
        final double[] transform = new double[10];
    }

    private record Candidate(Object sublevel, HullInteriorMap map, String shipId,
            double ox, double oy, double oz,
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
        RenderHulls renderHulls;
        float renderPartialTick = Float.NaN;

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
                String id = null;
                try { Object value = sublevel instanceof dev.ryanhcode.sable.sublevel.SubLevel body ? body.getUniqueId()
                        : sublevel.getClass().getMethod("getUniqueId").invoke(sublevel);
                    if (value != null) id = value.toString(); } catch (Throwable ignored) {}
                Candidate candidate = candidate(sublevel, map, id, pose);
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

    /** Render-thread only: prepare displayed poses once per tick snapshot and partial tick. */
    public static RenderHulls renderHulls(Level level, float partialTick) {
        Snapshot snapshot = SNAPSHOTS.get(level);
        if (snapshot == null || snapshot.candidates.length == 0) return RenderHulls.EMPTY;
        if (snapshot.renderHulls != null && snapshot.renderPartialTick == partialTick) return snapshot.renderHulls;
        List<Candidate> poses = new ArrayList<>(snapshot.candidates.length);
        double[] transform = new double[10];
        for (Candidate current : snapshot.candidates) {
            if (!com.toin.piratesableseas.client.DrawnHulls.ready(current.sublevel, current.map)) continue;
            Candidate render = SableSubLevelHandler.getInteriorTransform(current.sublevel, partialTick, transform)
                    ? candidate(current.sublevel, current.map, current.shipId, transform) : null;
            poses.add(render != null ? render : current);
        }
        snapshot.renderPartialTick = partialTick;
        snapshot.renderHulls = new RenderHulls(poses.toArray(Candidate[]::new));
        return snapshot.renderHulls;
    }

    public static final class RenderHulls {
        private static final RenderHulls EMPTY = new RenderHulls(new Candidate[0]);
        private final Candidate[] candidates;
        private final double[][] local = new double[4][3];
        private final double[][] shadows;
        private RenderHulls(Candidate[] candidates) {
            this.candidates = candidates;
            shadows = new double[candidates.length][];
            for (int i = 0; i < candidates.length; i++) shadows[i] = shadow(candidates[i]);
        }

        /** The rectangle that a hull covers seen from above: first along the world, then along the hull itself. */
        private double[] shadow(Candidate c) {
            var grid = c.map.boxGrid();
            if (grid.isEmpty()) return null;
            double[] point = local[0], out = new double[10];
            double ux = 1 - 2 * (c.qy * c.qy + c.qz * c.qz), uz = 2 * (c.qx * c.qz - c.qw * c.qy), length = Math.hypot(ux, uz);
            if (length < 1e-3) { ux = 1; uz = 0; length = 1; }
            out[0] = ux /= length;
            out[1] = uz /= length;
            for (int i = 2; i < 10; i += 2) { out[i] = Double.POSITIVE_INFINITY; out[i + 1] = Double.NEGATIVE_INFINITY; }
            for (int k = 0; k < 8; k++) {
                HullTransformMath.localToWorld(((k & 1) == 0 ? grid.minX : grid.maxX) * c.sx, ((k & 2) == 0 ? grid.minY : grid.maxY) * c.sy,
                        ((k & 4) == 0 ? grid.minZ : grid.maxZ) * c.sz, c.ox, c.oy, c.oz, c.qx, c.qy, c.qz, c.qw, point);
                double x = point[0], z = point[2], along = x * ux + z * uz, across = z * ux - x * uz;
                out[2] = Math.min(out[2], x); out[3] = Math.max(out[3], x);
                out[4] = Math.min(out[4], z); out[5] = Math.max(out[5], z);
                out[6] = Math.min(out[6], along); out[7] = Math.max(out[7], along);
                out[8] = Math.min(out[8], across); out[9] = Math.max(out[9], across);
            }
            return out;
        }
        private static final double MARGIN = 0.05;

        public boolean isEmpty() { return candidates.length == 0; }

        public record WaterView(HullInteriorMap map, Object sublevel, double x, double y, double z,
                double qx, double qy, double qz, double qw, double sx, double sy, double sz) {}

        /** Nearby displayed hulls, including cameras above/outside their interior mask. */
        public List<WaterView> windowViews(double x, double y, double z, double range) {
            List<WaterView> views = new ArrayList<>();
            double[] point = local[0];
            for (Candidate c : candidates) {
                double radius = Math.sqrt(c.radiusSquared) + range;
                double dx = x - c.cx, dy = y - c.cy, dz = z - c.cz;
                if (dx * dx + dy * dy + dz * dz > radius * radius) continue;
                HullTransformMath.worldToLocal(x, y, z, c.ox, c.oy, c.oz, c.qx, c.qy, c.qz, c.qw, point);
                views.add(new WaterView(c.map, c.sublevel, point[0] / c.sx - c.map.minX(),
                        point[1] / c.sy - c.map.minY(), point[2] / c.sz - c.map.minZ(),
                        c.qx, c.qy, c.qz, c.qw, c.sx, c.sy, c.sz));
            }
            return views;
        }

        /** Render-pose camera coordinates, relative to the plot bounds to retain float precision. */
        public WaterView waterView(double x, double y, double z) {
            double[] point = local[0];
            for (Candidate c : candidates) {
                HullTransformMath.worldToLocal(x, y, z, c.ox, c.oy, c.oz, c.qx, c.qy, c.qz, c.qw, point);
                double lx = point[0] / c.sx, ly = point[1] / c.sy, lz = point[2] / c.sz;
                if (c.map.excludesWater(lx, ly, lz)) {
                    return new WaterView(c.map, c.sublevel, lx - c.map.minX(), ly - c.map.minY(), lz - c.map.minZ(),
                            c.qx, c.qy, c.qz, c.qw, c.sx, c.sy, c.sz);
                }
            }
            return null;
        }

        // Raised foam shares the water quad's XZ footprint. A rejection covers every layer.
        public boolean mayClip(double minX, double maxX, double minZ, double maxZ) {
            for (double[] shadow : shadows)
                if (overlaps(shadow, minX, maxX, minZ, maxZ)) return true;
            return false;
        }

        private static boolean overlaps(double[] s, double minX, double maxX, double minZ, double maxZ) {
            if (s == null || maxX < s[2] - MARGIN || minX > s[3] + MARGIN || maxZ < s[4] - MARGIN || minZ > s[5] + MARGIN) return false;
            double x = (minX + maxX) * 0.5, z = (minZ + maxZ) * 0.5, hx = (maxX - minX) * 0.5, hz = (maxZ - minZ) * 0.5;
            double along = x * s[0] + z * s[1], reach = Math.abs(s[0]) * hx + Math.abs(s[1]) * hz + MARGIN;
            if (along + reach < s[6] || along - reach > s[7]) return false;
            double across = z * s[0] - x * s[1];
            reach = Math.abs(s[0]) * hz + Math.abs(s[1]) * hx + MARGIN;
            return across + reach >= s[8] && across - reach <= s[9];
        }

        /**
         * Finds an opening under a point at the edge of the cut sea. Writes the vector from the surface
         * to the bottom of that opening, along the hull's own vertical.
         */
        public boolean opening(double x, double y, double z, double reach, double[] down) {
            double[] point = local[0], base = local[1];
            for (int hull = 0; hull < candidates.length; hull++) {
                if (!overlaps(shadows[hull], x, x, z, z)) continue;
                Candidate c = candidates[hull];
                HullTransformMath.worldToLocal(x, y, z, c.ox, c.oy, c.oz, c.qx, c.qy, c.qz, c.qw, point);
                // The point must be where the sea was cut, not water of the next quad.
                if (!c.map.excludesWater(point[0] / c.sx, point[1] / c.sy, point[2] / c.sz)) continue;
                double depth = c.map.openingDepth(point[0] / c.sx, point[1] / c.sy, point[2] / c.sz, reach);
                if (depth <= 0) continue;
                depth += .25; // Tuck the lower edge behind the planks.
                HullTransformMath.localToWorld(point[0], point[1] - depth * c.sy, point[2],
                        c.ox, c.oy, c.oz, c.qx, c.qy, c.qz, c.qw, base);
                down[0] = base[0] - x; down[1] = base[1] - y; down[2] = base[2] - z;
                return true;
            }
            return false;
        }

        /** Cheap world rejection, then exact clipping against cached plot-space boxes. */
        public void clip(HullQuadClip clip, double[][] corners,
                double minX, double maxX, double minY, double maxY, double minZ, double maxZ) {
            for (int hull = 0; hull < candidates.length; hull++) {
                if (!overlaps(shadows[hull], minX, maxX, minZ, maxZ)) continue;
                Candidate c = candidates[hull];
                var grid = c.map.boxGrid();
                double lx0 = Double.POSITIVE_INFINITY, ly0 = lx0, lz0 = lx0;
                double lx1 = Double.NEGATIVE_INFINITY, ly1 = lx1, lz1 = lx1;
                for (int i = 0; i < 4; i++) {
                    double[] point = local[i];
                    HullTransformMath.worldToLocal(corners[i][0], corners[i][1], corners[i][2],
                            c.ox, c.oy, c.oz, c.qx, c.qy, c.qz, c.qw, point);
                    point[0] /= c.sx;
                    point[1] /= c.sy;
                    point[2] /= c.sz;
                    lx0 = Math.min(lx0, point[0]);
                    ly0 = Math.min(ly0, point[1]);
                    lz0 = Math.min(lz0, point[2]);
                    lx1 = Math.max(lx1, point[0]);
                    ly1 = Math.max(ly1, point[1]);
                    lz1 = Math.max(lz1, point[2]);
                }
                if (lx1 < grid.minX || lx0 >= grid.maxX || ly1 < grid.minY || ly0 >= grid.maxY || lz1 < grid.minZ || lz0 >= grid.maxZ) continue;
                int column0 = grid.column(lx0), column1 = grid.column(lx1), row0 = grid.row(lz0), row1 = grid.row(lz1);
                for (int column = column0; column <= column1; column++) for (int row = row0; row <= row1; row++) {
                    HullInteriorMap.Box[] boxes = grid.at(column, row);
                    if (boxes == null) continue;
                    for (HullInteriorMap.Box box : boxes) {
                        if (lx1 < box.minX() || lx0 >= box.maxX() || ly1 < box.minY() || ly0 >= box.maxY()
                                || lz1 < box.minZ() || lz0 >= box.maxZ()) continue;
                        // A box that spans several squares is cut out in the first one.
                        if (Math.max(column0, grid.column(box.minX())) != column || Math.max(row0, grid.row(box.minZ())) != row) continue;
                        clip.subtract(local, box);
                        if (clip.isEmpty()) return;
                    }
                }
            }
        }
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

    public record FloodShip(Object sublevel, String shipId) {}

    /** Identifies the dry hull and its active flood grid for an infrequent server interaction. */
    public static FloodShip findFloodShip(ServerLevel level, double x, double y, double z) {
        Snapshot snapshot = SNAPSHOTS.get(level);
        if (snapshot == null) return null;
        double[] local = SCRATCH.get().local;
        for (Candidate c : snapshot.candidates) {
            if (c.shipId == null || !ShipFloodManager.hasShip(level, c.shipId)) continue;
            double dx = x - c.cx, dy = y - c.cy, dz = z - c.cz;
            if (dx * dx + dy * dy + dz * dz > c.radiusSquared) continue;
            HullTransformMath.worldToLocal(x, y, z, c.ox, c.oy, c.oz, c.qx, c.qy, c.qz, c.qw, local);
            if (c.map.excludesWater(local[0] / c.sx, local[1] / c.sy, local[2] / c.sz)
                    || c.map.isInterior(Mth.floor(local[0] / c.sx), Mth.floor(local[1] / c.sy), Mth.floor(local[2] / c.sz)))
                return new FloodShip(c.sublevel, c.shipId);
        }
        return null;
    }

    /** Flood height in the plot cell containing the world point, without per-query allocation. */
    public static float lavaDepth(Level level,double x,double y,double z) {
        return floodAt(level,x,y,z,-1,false);
    }

    public static float floodLevelAt(Level level, double x, double y, double z) {
        return floodAt(level, x, y, z, 0, false);
    }

    /** Flood in the cell directly above in ship-local coordinates. */
    public static float floodLevelAboveAt(Level level, double x, double y, double z) {
        return floodAt(level, x, y, z, 1, false);
    }

    /** Tests compartment occupancy using interior cells, excluding the hull's render mask. */
    public static boolean isFloodInterior(Level level, double x, double y, double z) {
        return floodAt(level, x, y, z, 0, true) > 0;
    }

    private static float floodAt(Level level, double x, double y, double z, int above, boolean membership) {
        if (level == null || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return 0;
        Snapshot snapshot = SNAPSHOTS.get(level);
        if (snapshot == null || !snapshot.hasSublevels) return 0;
        long key = key(cell(x), cell(z));
        int mask = snapshot.keys.length - 1, slot = slot(key, mask);
        while (snapshot.buckets[slot] != null && snapshot.keys[slot] != key) slot = (slot + 1) & mask;
        double[] local = SCRATCH.get().local;
        float found = floodIn(snapshot.buckets[slot], level, x, y, z, above, membership, local);
        return found > 0 ? found : floodIn(snapshot.large, level, x, y, z, above, membership, local);
    }

    private static float floodIn(Candidate[] candidates, Level level, double x, double y, double z,
            int above, boolean membership, double[] local) {
        if (candidates == null) return 0;
        float result = 0;
        for (Candidate c : candidates) {
            if (c.shipId == null) continue;
            if (level instanceof ServerLevel server ? !ShipFloodManager.hasShip(server, c.shipId)
                    : ClientFloodCache.get(c.shipId) == null) continue;
            double dx = x - c.cx, dy = y - c.cy, dz = z - c.cz;
            if (dx * dx + dy * dy + dz * dz > c.radiusSquared) continue;
            HullTransformMath.worldToLocal(x, y, z, c.ox, c.oy, c.oz, c.qx, c.qy, c.qz, c.qw, local);
            int lx = Mth.floor(local[0] / c.sx), ly = Mth.floor(local[1] / c.sy), lz = Mth.floor(local[2] / c.sz);
            if (!c.map.isInterior(lx, ly, lz)) continue;
            if (membership) return 1;
            boolean molten=level instanceof ServerLevel server ? ShipFloodManager.molten(server,c.shipId) : ClientFloodCache.lava(c.shipId);
            if(molten!=(above<0)) continue;
            int offset=Math.max(0,above);
            float value = level instanceof ServerLevel server
                    ? ShipFloodManager.levelAt(server, c.shipId, lx, ly + offset, lz)
                    : ClientFloodCache.levelAt(c.shipId, lx, ly + offset, lz);
            if(molten) value-= (float)(local[1]/c.sy-ly);
            result = Math.max(result, value);
        }
        return result;
    }

    /** Level-thread sound/particle transitions can occur before the end-of-tick pose snapshot. */
    public static boolean isDryForWaterTransition(Entity entity, boolean includeEyes) {
        Level level = entity.level();
        Snapshot snapshot = SNAPSHOTS.get(level);
        if (snapshot == null || snapshot.candidates.length == 0) return false;
        double x = entity.getX(), feet = entity.getY() + 0.1, z = entity.getZ();
        if (isDryInterior(snapshot, x, feet, z)
                || (includeEyes && isDryInterior(snapshot, x, entity.getEyeY(), z))
                || SableSubLevelHandler.isDryOnTrackedHull(entity, includeEyes)) return true;
        // Entry effects may fire before Sable starts tracking the landing entity.
        // Only the rare transition path reads live poses, on the level thread.
        Scratch scratch = SCRATCH.get();
        for (Candidate candidate : snapshot.candidates) {
            double[] p = scratch.transform;
            if (!SableSubLevelHandler.getInteriorTransform(candidate.sublevel, p)) continue;
            HullTransformMath.worldToLocal(x, feet, z, p[0], p[1], p[2], p[3], p[4], p[5], p[6], scratch.local);
            if (candidate.map.occludesSplash(scratch.local[0] / p[7], scratch.local[1] / p[8],
                    scratch.local[2] / p[9])) return true;
        }
        return false;
    }

    /** Publishes the current client tick's already-built snapshot to chunk workers. */
    public static void publishClientSnapshot(Level level) {
        clientSnapshot = level == null ? null : new ClientSnapshot(level, SNAPSHOTS.get(level));
    }

    /** World bounds of every displayed hull, keyed by its sublevel. */
    public static Map<Object, net.minecraft.world.phys.AABB> clientHullBounds() {
        Map<Object, net.minecraft.world.phys.AABB> bounds = new java.util.IdentityHashMap<>();
        ClientSnapshot published = clientSnapshot;
        if (published == null) return bounds;
        double[] world = new double[3];
        for (Candidate c : published.snapshot.candidates) {
            double ax = Double.POSITIVE_INFINITY, ay = ax, az = ax;
            double bx = Double.NEGATIVE_INFINITY, by = bx, bz = bx;
            for (int i = 0; i < 8; i++) {
                HullTransformMath.localToWorld((i & 1) == 0 ? c.map.minX() * c.sx : (c.map.maxX() + 1) * c.sx,
                        (i & 2) == 0 ? c.map.minY() * c.sy : (c.map.maxY() + 1) * c.sy,
                        (i & 4) == 0 ? c.map.minZ() * c.sz : (c.map.maxZ() + 1) * c.sz,
                        c.ox, c.oy, c.oz, c.qx, c.qy, c.qz, c.qw, world);
                ax = Math.min(ax, world[0]); ay = Math.min(ay, world[1]); az = Math.min(az, world[2]);
                bx = Math.max(bx, world[0]); by = Math.max(by, world[1]); bz = Math.max(bz, world[2]);
            }
            bounds.put(c.sublevel, new net.minecraft.world.phys.AABB(ax, ay, az, bx, by, bz));
        }
        return bounds;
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

    /** Chunk workers cull whole fluid faces only when the complete block is in full dry cells. */
    public static boolean isDryBlockClientSnapshot(Level level, int x, int y, int z) {
        ClientSnapshot published = clientSnapshot;
        if (published == null || published.level != level
                || !isDryInterior(published.snapshot, x + 0.5, y + 0.5, z + 0.5)) return false;
        double[] local = SCRATCH.get().local;
        for (Candidate c : published.snapshot.candidates) {
            double dx = x + 0.5 - c.cx, dy = y + 0.5 - c.cy, dz = z + 0.5 - c.cz;
            if (dx * dx + dy * dy + dz * dz > c.radiusSquared) continue;
            double ax = Double.POSITIVE_INFINITY, ay = ax, az = ax;
            double bx = Double.NEGATIVE_INFINITY, by = bx, bz = bx;
            for (int corner = 0; corner < 8; corner++) {
                HullTransformMath.worldToLocal(x + ((corner & 1) == 0 ? 0 : 1),
                        y + ((corner & 2) == 0 ? 0 : 1), z + ((corner & 4) == 0 ? 0 : 1),
                        c.ox, c.oy, c.oz, c.qx, c.qy, c.qz, c.qw, local);
                double lx = local[0] / c.sx, ly = local[1] / c.sy, lz = local[2] / c.sz;
                ax = Math.min(ax, lx); ay = Math.min(ay, ly); az = Math.min(az, lz);
                bx = Math.max(bx, lx); by = Math.max(by, ly); bz = Math.max(bz, lz);
            }
            if (c.map.coversFullBox(ax, ay, az, bx, by, bz)) return true;
        }
        return false;
    }

    /** Lava is opaque, so machines that only partly fill a hold cell must displace its whole block too. */
    public static boolean isLavaDisplacedClientSnapshot(Level level, int x, int y, int z) {
        if (isDryBlockClientSnapshot(level, x, y, z)) return true;
        ClientSnapshot published = clientSnapshot;
        if (published == null || published.level != level) return false;
        double[] local = SCRATCH.get().local;
        for (Candidate c : published.snapshot.candidates) {
            double dx = x + 0.5 - c.cx, dy = y + 0.5 - c.cy, dz = z + 0.5 - c.cz;
            if (dx * dx + dy * dy + dz * dz > c.radiusSquared) continue;
            HullTransformMath.worldToLocal(x + 0.5, y + 0.5, z + 0.5, c.ox, c.oy, c.oz,
                    c.qx, c.qy, c.qz, c.qw, local);
            int lx = Mth.floor(local[0] / c.sx), ly = Mth.floor(local[1] / c.sy), lz = Mth.floor(local[2] / c.sz);
            if (c.map.isInterior(lx, ly, lz)) return true;
            int open = 0;
            for (var side : net.minecraft.core.Direction.values())
                if (c.map.isInterior(lx + side.getStepX(), ly + side.getStepY(), lz + side.getStepZ())) open++;
            // The outer skin touches the hold on one or two sides. A machine standing in it touches more.
            if (open >= 3) return true;
        }
        return false;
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
            if (c.map.excludesWater(local[0] / c.sx, local[1] / c.sy, local[2] / c.sz)
                    || c.map.crestMask().protects(local[0] / c.sx, local[1] / c.sy, local[2] / c.sz)) return true;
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

    private static Candidate candidate(Object sublevel, HullInteriorMap map, String shipId, double[] p) {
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
        double radiusSquared = Math.pow(Math.sqrt(hx * hx + hy * hy + hz * hz) + 4, 2);
        if (!Double.isFinite(radiusSquared)) return null;
        map.crestMask(); // Prepare immutable columns before any ocean vertex loop or worker lookup.
        return new Candidate(sublevel, map, shipId, p[0], p[1], p[2], qx, qy, qz, qw, p[7], p[8], p[9], cx, cy, cz, radiusSquared);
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
