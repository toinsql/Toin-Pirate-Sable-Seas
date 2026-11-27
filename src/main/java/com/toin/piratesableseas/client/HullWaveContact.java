package com.toin.piratesableseas.client;

import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.hull.HullTransformMath;
import com.toin.piratesableseas.hull.HullCrestMask.Rim;
import com.toin.piratesableseas.flood.WaveImpactMath;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientLevel;

/** Sparse contact mesh displacement in world space, shared by the three ocean LODs. */
final class HullWaveContact {
    static final double CLEARANCE = 0.2;
    static final int STEPS = 4;
    static final double SOLID_INSET = 0.07;
    private static final double REACH = 2.35;
    private final Long2FloatOpenHashMap offsets = new Long2FloatOpenHashMap();
    private final LongOpenHashSet chunks = new LongOpenHashSet();
    private final LongOpenHashSet blocks = new LongOpenHashSet();
    private final double[] a = new double[3], b = new double[3], c = new double[3];
    private final Map<Object, Motion> motions = new IdentityHashMap<>();
    private final Map<Object, Map<Rim, Contact>> contacts = new IdentityHashMap<>();
    private final Set<Object> submerged = Collections.newSetFromMap(new IdentityHashMap<>());
    private ClientLevel lastLevel;

    record Contact(double leftHead, double centerHead, double rightHead, double speed, WaveImpactMath.Overflow overflow) {
        double head() { return Math.max(centerHead, Math.max(leftHead, rightHead)); }
        double headAt(double along) {
            return along < 0.5 ? leftHead + (centerHead - leftHead) * along * 2
                    : centerHead + (rightHead - centerHead) * (along * 2 - 1);
        }
    }
    private static final class Motion {
        HullInteriorQuery.RenderHulls.WaterView previous, current;
        double px, py, pz, x, y, z, elapsed;
        float partial;
        long tick = Long.MIN_VALUE;
        boolean submerged;
    }

    void clear() {
        offsets.clear();
        chunks.clear();
        blocks.clear();
        contacts.clear();
        submerged.clear();
    }

    Map<Rim, Contact> contacts(Object ship) { return contacts.getOrDefault(ship, Map.of()); }
    Set<Object> submerged() { return submerged; }

    void prepare(RenderedOceanSurface ocean, HullInteriorQuery.RenderHulls hulls,
            double cx, double cy, double cz, double radius, double rest) {
        prepare(ocean, hulls, cx, cy, cz, radius, rest, null, 0, 0);
    }

    void prepare(RenderedOceanSurface ocean, HullInteriorQuery.RenderHulls hulls,
            double cx, double cy, double cz, double radius, double rest, ClientLevel level, long tick, float partial) {
        if (level != lastLevel) { motions.clear(); lastLevel = level; }
        motions.values().removeIf(motion -> tick - motion.tick > 40 || tick < motion.tick);
        if (hulls.isEmpty()) return;
        for (var view : hulls.windowViews(cx, cy, cz, radius)) {
            var crest = view.map().crestMask();
            Motion motion = level == null ? null : motions.computeIfAbsent(view.sublevel(), ignored -> new Motion());
            double margin = motion != null && motion.submerged ? 0.015 : 0.10;
            boolean fullySubmerged = fullySubmerged(ocean, view, cx, cy, cz, margin);
            if (fullySubmerged) submerged.add(view.sublevel());
            if (!fullySubmerged) for (var support : crest.contactSurfaces()) {
                project(view, cx, cy, cz, support.minX(), support.y(), support.minZ(), a);
                project(view, cx, cy, cz, support.maxX(), support.y(), support.minZ(), b);
                project(view, cx, cy, cz, support.minX(), support.y(), support.maxZ(), c);
                stamp(ocean, a, b, c, rest);
            }
            if (motion == null) continue;
            motion.submerged = fullySubmerged;
            if (motion.tick != tick) {
                motion.previous = motion.current;
                motion.px = motion.x; motion.py = motion.y; motion.pz = motion.z;
                long ticks = tick - motion.tick;
                motion.elapsed = ticks >= 1 && ticks <= 3 ? Math.max(0.025, (ticks + partial - motion.partial) / 20.0) : 0;
                motion.current = view;
                motion.x = cx; motion.y = cy; motion.z = cz;
                motion.tick = tick;
                motion.partial = partial;
            }
            Map<Rim, Contact> wet = new HashMap<>();
            for (var rim : crest.rims()) {
                project(view, cx, cy, cz, rim.x(), rim.y(), rim.z(), a);
                double left = incidentHead(ocean, view, cx, cy, cz, rim, -0.5);
                double center = incidentHead(ocean, view, cx, cy, cz, rim, 0);
                double right = incidentHead(ocean, view, cx, cy, cz, rim, 0.5);
                if (Math.max(center, Math.max(left, right)) <= 0.01) continue;
                project(view, cx, cy, cz, rim.x() + rim.dx(), rim.y(), rim.z() + rim.dz(), b);
                double vx = 0, vz = 0;
                if (motion.elapsed > 0 && motion.previous != null) {
                    project(motion.current, motion.x, motion.y, motion.z, rim.x(), rim.y(), rim.z(), c);
                    vx = c[0]; vz = c[2];
                    project(motion.previous, motion.px, motion.py, motion.pz, rim.x(), rim.y(), rim.z(), c);
                    vx = (vx - c[0]) / motion.elapsed; vz = (vz - c[2]) / motion.elapsed;
                }
                var water = GerstnerOcean.getWaterFlowVelocity(level, a[0], a[2], tick, partial);
                double speed = WaveImpactMath.impactSpeed(vx - water.x(), vz - water.z(), b[0] - a[0], b[2] - a[2]);
                var spill = WaveImpactMath.overflow(view.map(), rim);
                wet.put(rim, new Contact(left, center, right, speed, spill));
            }
            if (!wet.isEmpty()) contacts.put(view.sublevel(), wet);
        }
    }

    private boolean fullySubmerged(RenderedOceanSurface ocean, HullInteriorQuery.RenderHulls.WaterView view,
            double cx, double cy, double cz, double margin) {
        var crest = view.map().crestMask();
        if (crest.rims().isEmpty()) return false;
        // A wave at one end must not release the cut over the dry end. Check
        // the roof/walls as well as the open footprint against the uncut water.
        for (var rim : crest.rims()) {
            if (!covered(ocean, view, cx, cy, cz, rim.x(), rim.y(), rim.z(), margin)) return false;
        }
        for (var strip : crest.contactStrips())
            for (int x = strip.x0(); x < strip.x1(); x++)
                if (!coveredCell(ocean, view, cx, cy, cz, x, strip.y(), strip.z(), margin)) return false;
        for (var box : crest.boxes())
            for (int x = (int) box.minX(); x < box.maxX(); x++)
                if (!coveredCell(ocean, view, cx, cy, cz, x, box.minY(), box.minZ(), margin)) return false;
        return true;
    }

    private boolean coveredCell(RenderedOceanSurface ocean, HullInteriorQuery.RenderHulls.WaterView view,
            double cx, double cy, double cz, double x, double y, double z, double margin) {
        return covered(ocean, view, cx, cy, cz, x + 0.5, y, z + 0.5, margin)
                && covered(ocean, view, cx, cy, cz, x, y, z, margin)
                && covered(ocean, view, cx, cy, cz, x + 1, y, z, margin)
                && covered(ocean, view, cx, cy, cz, x, y, z + 1, margin)
                && covered(ocean, view, cx, cy, cz, x + 1, y, z + 1, margin);
    }

    private boolean covered(RenderedOceanSurface ocean, HullInteriorQuery.RenderHulls.WaterView view,
            double cx, double cy, double cz, double x, double y, double z, double margin) {
        project(view, cx, cy, cz, x, y, z, b);
        return ocean.rawHeightAt(b[0], b[2]) > b[1] + margin;
    }

    private double incidentHead(RenderedOceanSurface ocean, HullInteriorQuery.RenderHulls.WaterView view,
            double cx, double cy, double cz, Rim rim, double side) {
        project(view, cx, cy, cz, rim.x() + 0.04 * rim.dx() + side * rim.dz(), rim.y(),
                rim.z() + 0.04 * rim.dz() - side * rim.dx(), b);
        double surface = ocean.rawHeightAt(b[0], b[2]);
        return Double.isFinite(surface) ? Math.max(0, surface - b[1]) : 0;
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
        int minX = (int) Math.ceil((origin[0] + Math.min(0, ux) + Math.min(0, vx) - REACH) * STEPS);
        int maxX = (int) Math.floor((origin[0] + Math.max(0, ux) + Math.max(0, vx) + REACH) * STEPS);
        int minZ = (int) Math.ceil((origin[2] + Math.min(0, uz) + Math.min(0, vz) - REACH) * STEPS);
        int maxZ = (int) Math.floor((origin[2] + Math.max(0, uz) + Math.max(0, vz) + REACH) * STEPS);
        maxX = Math.min(maxX, ocean.maxX * STEPS);
        maxZ = Math.min(maxZ, ocean.maxZ * STEPS);
        for (int x = Math.max(minX, ocean.minX * STEPS); x <= maxX; x++)
            for (int z = Math.max(minZ, ocean.minZ * STEPS); z <= maxZ; z++) {
            double wx = x / (double) STEPS, wz = z / (double) STEPS;
            double dx = wx - origin[0], dz = wz - origin[2];
            double s = (dx * vz - dz * vx) / det, t = (ux * dz - uz * dx) / det;
            double ds = s - Math.clamp(s, 0, 1), dt = t - Math.clamp(t, 0, 1);
            double distance = Math.hypot(ds * ux + dt * vx, ds * uz + dt * vz);
            if (distance >= REACH) continue;
            double rimY = origin[1] + s * uy + t * vy;
            double raw = ocean.rawHeightAt(wx, wz);
            if (!Double.isFinite(raw) || raw <= rimY - SOLID_INSET) continue;
            // Each fine triangle crossing the solid edge is already under its
            // top face. The unmodified outer wave and the rim share this mesh.
            double influence = (1 - OceanMeshMath.smoothstep(Math.sqrt(2) / STEPS, REACH, distance))
                    * OceanMeshMath.smoothstep(rest - CLEARANCE, rest, rimY);
            float delta = (float) ((rimY - SOLID_INSET - raw) * influence);
            long key = key(x, z);
            if (delta >= offsets.get(key)) continue;
            offsets.put(key, delta);
            // A sample on a cell boundary belongs to both cells. This forces
            // matching vertices on the adjoining tessellated edges.
            for (int bx = Math.floorDiv(x - 1, STEPS); bx <= Math.floorDiv(x, STEPS); bx++)
                for (int bz = Math.floorDiv(z - 1, STEPS); bz <= Math.floorDiv(z, STEPS); bz++) {
                    blocks.add(key(bx, bz));
                    chunks.add(key(bx >> 4, bz >> 4));
                }
        }
    }

    boolean affects(int x, int z, int size) {
        if (chunks.isEmpty()) return false;
        if (size == 1) return blocks.contains(key(x, z));
        for (int cx = x >> 4; cx <= (x + size - 1) >> 4; cx++)
            for (int cz = z >> 4; cz <= (z + size - 1) >> 4; cz++)
                if (chunks.contains(key(cx, cz))) return true;
        return false;
    }

    float at(double x, double z) {
        if (!affects((int) Math.floor(x), (int) Math.floor(z), 1)) return 0;
        double gx = x * STEPS, gz = z * STEPS;
        int i = (int) Math.floor(gx), j = (int) Math.floor(gz);
        return HullSurfaceMask.interpolate(offsets.get(key(i, j)), offsets.get(key(i, j + 1)),
                offsets.get(key(i + 1, j + 1)), offsets.get(key(i + 1, j)), (float) (gx - i), (float) (gz - j));
    }

    private static long key(int x, int z) { return (long) x << 32 | (z & 0xffffffffL); }
}
