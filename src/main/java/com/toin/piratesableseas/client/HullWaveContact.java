package com.toin.piratesableseas.client;

import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.hull.HullTransformMath;
import com.toin.piratesableseas.hull.HullCrestMask.ContactSurface;
import com.toin.piratesableseas.hull.HullCrestMask.Rim;
import com.toin.piratesableseas.flood.WaveImpactMath;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.OceanSamplingWorker;
import com.toin.piratesableseas.hull.HullInteriorQuery.RenderHulls.WaterView;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Collections;
import java.util.Map;
import java.util.List;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientLevel;

/** Sparse contact mesh displacement in world space, shared by the three ocean LODs. */
final class HullWaveContact {
    static final double CLEARANCE = 0.2;
    static final int STEPS = 4;
    private static final double EDGE = Math.sqrt(2) / STEPS;
    private static final double REACH = 1.7;
    private static final double COVER_START = 0.02, COVER_END = 0.28;
    private static final int MAX_MOTION_SAMPLE_TICKS = 12;
    private static final double LEVEL_CONTACT_UP = Math.cos(Math.toRadians(5));
    private static final double TILTED_CONTACT_UP = Math.cos(Math.toRadians(15));
    private static final int TILE_BITS = 4;
    private static final int TILE_SIZE = 1 << TILE_BITS;
    private static final int TILE_MASK = TILE_SIZE - 1;
    private static final int MAX_TILES = 512;
    /** Covers what rounding to a float can move. */
    private static final double ALMOST = 1.000001;
    private static final long EMPTY_SAMPLE = packSample(Float.POSITIVE_INFINITY, 0.0f);
    private final Long2LongOpenHashMap overflowSamples = new Long2LongOpenHashMap();
    private final Long2ObjectOpenHashMap<long[]> tiles = new Long2ObjectOpenHashMap<>();
    private final long[][] tilePool = new long[MAX_TILES][];
    private int tileCount;
    private final LongOpenHashSet chunks = new LongOpenHashSet();
    private final LongOpenHashSet blocks = new LongOpenHashSet();
    private final double[] a = new double[3], b = new double[3], c = new double[3];
    private final Map<Object, Motion> motions = new IdentityHashMap<>();
    private final Map<Object, Map<Rim, Contact>> contacts = new IdentityHashMap<>();
    private final Set<Object> submerged = Collections.newSetFromMap(new IdentityHashMap<>());
    private ClientLevel lastLevel;

    HullWaveContact() {
        overflowSamples.defaultReturnValue(EMPTY_SAMPLE);
    }

    record Contact(double leftHead, double centerHead, double rightHead, double speed) {
        double head() { return Math.max(centerHead, Math.max(leftHead, rightHead)); }
    }
    private static final class Motion {
        HullInteriorQuery.RenderHulls.WaterView previous, current;
        double px, py, pz, x, y, z, elapsed;
        float partial;
        long tick = Long.MIN_VALUE;
    }

    void clear() {
        overflowSamples.clear();
        if (tileCount != 0) {
            tiles.clear();
            tileCount = 0;
        }
        chunks.clear();
        blocks.clear();
        contacts.clear();
        submerged.clear();
    }

    Map<Rim, Contact> contacts(Object ship) { return contacts.getOrDefault(ship, Map.of()); }
    Set<Object> submerged() { return submerged; }

    void prepare(RenderedOceanSurface ocean, HullInteriorQuery.RenderHulls hulls,
            double cx, double cy, double cz, double radius, double seaLevel) {
        prepare(ocean, hulls, cx, cy, cz, radius, null, 0, 0, seaLevel, null);
    }

    void prepare(RenderedOceanSurface ocean, HullInteriorQuery.RenderHulls hulls,
            double cx, double cy, double cz, double radius, ClientLevel level, long tick, float partial,
            Runnable finishMaterials) {
        prepare(ocean, hulls, cx, cy, cz, radius, level, tick, partial, GerstnerOcean.getRestSurfaceHeight(), finishMaterials);
    }

    void prepare(RenderedOceanSurface ocean, HullInteriorQuery.RenderHulls hulls,
            double cx, double cy, double cz, double radius, ClientLevel level, long tick, float partial,
            double seaLevel, Runnable finishMaterials) {
        if (level != lastLevel) { motions.clear(); lastLevel = level; }
        motions.values().removeIf(motion -> tick - motion.tick > 40 || tick < motion.tick);
        List<WaterView> views = hulls.isEmpty() ? List.of() : hulls.windowViews(cx, cy, cz, radius);
        // Only the immutable poses and sealed height/water grids cross threads.
        // runPair joins even if lighting fails, before any scratch buffers can be reused.
        if (finishMaterials == null) stampViews(ocean, views, cx, cy, cz, seaLevel);
        else if (views.isEmpty()) finishMaterials.run();
        else OceanSamplingWorker.runPair(finishMaterials, () -> stampViews(ocean, views, cx, cy, cz, seaLevel));
        if (level != null) prepareRims(ocean, views, cx, cy, cz, level, tick, partial);
    }

    private void stampViews(RenderedOceanSurface ocean, List<WaterView> views,
            double cx, double cy, double cz, double seaLevel) {
        for (var view : views) {
            var crest = view.map().crestMask();
            double waterAboveHull = leastCover(ocean, view, cx, cy, cz, seaLevel);
            sparse = false;
            double upY = 1 - 2 * (view.qx() * view.qx() + view.qz() * view.qz());
            double tiltStrength = OceanMeshMath.smoothstep(TILTED_CONTACT_UP, LEVEL_CONTACT_UP, upY);
            double strength = 1 - OceanMeshMath.smoothstep(COVER_START, COVER_END, waterAboveHull);
            double reach = lerp(EDGE * 2, REACH, tiltStrength);
            if (waterAboveHull > 0) submerged.add(view.sublevel());
            if (strength > 0 && reachable(ocean, view, cx, cy, cz, seaLevel, reach)) for (var support : crest.contactSurfaces()) {
                project(view, cx, cy, cz, support.minX(), support.y(), support.minZ(), a);
                project(view, cx, cy, cz, support.maxX(), support.y(), support.minZ(), b);
                project(view, cx, cy, cz, support.minX(), support.y(), support.maxZ(), c);
                stamp(ocean, a, b, c, Math.min(CLEARANCE, support.depth() * 0.5) * view.sy(), strength,
                        Math.min(reach,Math.min(support.maxX()-support.minX(),support.maxZ()-support.minZ())*REACH),seaLevel);
            }
        }
    }

    /** Tiles where some sample of this ship can differ from zero. */
    private final LongOpenHashSet hot = new LongOpenHashSet();
    private boolean sparse;
    /** For the test that compares this with working out everything. */
    boolean whole;

    /**
     * Only a wave higher than the edge of a deck bends to that deck, and most of the time none is. Finds the tiles where it
     * can happen. Outside of them every sample would be zero.
     */
    private boolean reachable(RenderedOceanSurface ocean, WaterView view, double cx, double cy, double cz, double seaLevel, double reach) {
        if (whole) return true;
        hot.clear();
        sparse = true;
        for (var support : view.map().crestMask().contactSurfaces()) {
            bounds(view, cx, cy, cz, support);
            double x0 = box[0] - reach, z0 = box[1] - reach, x1 = box[2] + reach, z1 = box[3] + reach;
            double edge = Math.max(box[4], seaLevel);
            int tx0 = (int) Math.floor(Math.max(x0, ocean.minX) * STEPS) >> TILE_BITS, tx1 = (int) Math.ceil(Math.min(x1, ocean.maxX) * STEPS) >> TILE_BITS;
            int tz0 = (int) Math.floor(Math.max(z0, ocean.minZ) * STEPS) >> TILE_BITS, tz1 = (int) Math.ceil(Math.min(z1, ocean.maxZ) * STEPS) >> TILE_BITS;
            double wide = TILE_SIZE / (double) STEPS;
            for (int tx = tx0; tx <= tx1; tx++) for (int tz = tz0; tz <= tz1; tz++) {
                long tile = key(tx, tz);
                if (hot.contains(tile)) continue;
                if (ocean.highest(Math.max(x0, tx * wide), Math.max(z0, tz * wide), Math.min(x1, (tx + 1) * wide), Math.min(z1, (tz + 1) * wide)) > edge) hot.add(tile);
            }
        }
        return !hot.isEmpty();
    }
    /** Rectangle and lowest corner of a deck, in the world. */
    private final double[] box = new double[5];
    private void bounds(WaterView view, double cx, double cy, double cz, ContactSurface support) {
        project(view, cx, cy, cz, support.minX(), support.y(), support.minZ(), a);
        project(view, cx, cy, cz, support.maxX(), support.y(), support.minZ(), b);
        project(view, cx, cy, cz, support.minX(), support.y(), support.maxZ(), c);
        double ux = b[0] - a[0], uz = b[2] - a[2], uy = b[1] - a[1], vx = c[0] - a[0], vz = c[2] - a[2], vy = c[1] - a[1];
        box[0] = a[0] + Math.min(0, ux) + Math.min(0, vx); box[1] = a[2] + Math.min(0, uz) + Math.min(0, vz);
        box[2] = a[0] + Math.max(0, ux) + Math.max(0, vx); box[3] = a[2] + Math.max(0, uz) + Math.max(0, vz);
        box[4] = a[1] + Math.min(0, uy) + Math.min(0, vy);
    }

    private void prepareRims(RenderedOceanSurface ocean, List<WaterView> views,
            double cx, double cy, double cz, ClientLevel level, long tick, float partial) {
        for (var view : views) {
            var crest = view.map().crestMask();
            Motion motion = motions.computeIfAbsent(view.sublevel(), ignored -> new Motion());
            if (motion.tick != tick) {
                motion.previous = motion.current;
                motion.px = motion.x; motion.py = motion.y; motion.pz = motion.z;
                long ticks = tick - motion.tick;
                motion.elapsed = motionInterval(ticks, partial, motion.partial);
                motion.current = view;
                motion.x = cx; motion.y = cy; motion.z = cz;
                motion.tick = tick;
                motion.partial = partial;
            }
            Map<Rim, Contact> wet = new HashMap<>();
            double top = Double.NaN;
            for (var rim : crest.rims()) {
                project(view, cx, cy, cz, rim.x(), rim.y(), rim.z(), a);
                // The three points of an edge are at most half a block from its middle.
                if (top != top) top = shipTop(ocean, view, cx, cy, cz);
                if (a[1] - 0.6 * view.sy() >= top) continue;
                double left = incidentHead(ocean, view, cx, cy, cz, rim, -0.5);
                double center = incidentHead(ocean, view, cx, cy, cz, rim, 0);
                double right = incidentHead(ocean, view, cx, cy, cz, rim, 0.5);
                if (Math.max(center, Math.max(left, right)) <= 0) continue;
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
                wet.put(rim, new Contact(left, center, right, speed));
            }
            if (!wet.isEmpty()) contacts.put(view.sublevel(), wet);
        }
    }

    private double shipTop(RenderedOceanSurface ocean, WaterView view, double cx, double cy, double cz) {
        var map = view.map();
        project(view, cx, cy, cz, (map.minX() + map.maxX() + 1) * .5, (map.minY() + map.maxY() + 1) * .5, (map.minZ() + map.maxZ() + 1) * .5, b);
        double x = map.maxX() - map.minX() + 1, y = map.maxY() - map.minY() + 1, z = map.maxZ() - map.minZ() + 1;
        double r = Math.sqrt(x * x + y * y + z * z) * .5 * Math.max(view.sx(), Math.max(view.sy(), view.sz())) + 2;
        return ocean.highest(b[0] - r, b[2] - r, b[0] + r, b[2] + r);
    }

    static double motionInterval(long ticks, float partial, float previousPartial) {
        // Keep the average hull velocity when several game ticks pass between frames.
        return ticks >= 1 && ticks <= MAX_MOTION_SAMPLE_TICKS
                ? Math.max(0.025, (ticks + (double) partial - previousPartial) / 20) : 0;
    }

    private double leastCover(RenderedOceanSurface ocean, HullInteriorQuery.RenderHulls.WaterView view,
            double cx, double cy, double cz, double seaLevel) {
        var surfaces = view.map().crestMask().contactSurfaces();
        if (surfaces.isEmpty()) return 0;
        double least = Double.POSITIVE_INFINITY;
        for (ContactSurface surface : surfaces) {
            int steps = Math.max(1, (int) Math.ceil(2 * (surface.maxX() - surface.minX())));
            for (int i = 0; i <= steps; i++) for (int j = 0; j <= 2; j++) {
                project(view, cx, cy, cz, lerp(surface.minX(), surface.maxX(), i / (double) steps), surface.y(),
                        lerp(surface.minZ(), surface.maxZ(), j * 0.5), b);
                // A passing crest can span a floating boat. Release the mask only
                // once both the undisturbed sea and the wave cover the entire rim.
                double cover = Math.min(seaLevel, ocean.rawHeightAt(b[0], b[2])) - b[1];
                if (!Double.isFinite(cover) || cover <= 0) return 0;
                least = Math.min(least, cover);
            }
        }
        return least;
    }

    private static double lerp(double min, double max, double t) { return min + (max - min) * t; }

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

    void stamp(RenderedOceanSurface ocean, double[] origin, double[] endX, double[] endZ, double inset, double strength) {
        stamp(ocean, origin, endX, endZ, inset, strength, REACH, Double.NEGATIVE_INFINITY);
    }

    void stamp(RenderedOceanSurface ocean, double[] origin, double[] endX, double[] endZ,
            double inset, double strength, double reach, double seaLevel) {
        double ux = endX[0] - origin[0], uz = endX[2] - origin[2], uy = endX[1] - origin[1];
        double vx = endZ[0] - origin[0], vz = endZ[2] - origin[2], vy = endZ[1] - origin[1];
        double det = ux * vz - uz * vx;
        if (det < 1e-6) return;
        int minX = (int) Math.ceil((origin[0] + Math.min(0, ux) + Math.min(0, vx) - reach) * STEPS);
        int maxX = (int) Math.floor((origin[0] + Math.max(0, ux) + Math.max(0, vx) + reach) * STEPS);
        int minZ = (int) Math.ceil((origin[2] + Math.min(0, uz) + Math.min(0, vz) - reach) * STEPS);
        int maxZ = (int) Math.floor((origin[2] + Math.max(0, uz) + Math.max(0, vz) + reach) * STEPS);
        maxX = Math.min(maxX, ocean.maxX * STEPS);
        maxZ = Math.min(maxZ, ocean.maxZ * STEPS);
        double nx = uy * vz - vy * uz, nz = ux * vy - vx * uy;
        double normalY = det / Math.sqrt(det * det + nx * nx + nz * nz);
        double lowered = inset / Math.max(0.25, normalY), far = reach * reach * ALMOST;
        for (int x = Math.max(minX, ocean.minX * STEPS); x <= maxX; x++) {
            long tilePrefix = key(x >> TILE_BITS, 0);
            int tileRow = (x & TILE_MASK) << TILE_BITS;
            long activeTileKey = Long.MIN_VALUE;
            long[] tile = null;
            boolean open = !sparse;
            for (int z = Math.max(minZ, ocean.minZ * STEPS); z <= maxZ; z++) {
                long tileKey = tilePrefix | ((z >> TILE_BITS) & 0xffffffffL);
                if (tileKey != activeTileKey) {
                    activeTileKey = tileKey;
                    open = !sparse || hot.contains(tileKey);
                    tile = open ? tiles.get(tileKey) : null;
                }
                if (!open) { z |= TILE_MASK; continue; }
            double wx = x / (double) STEPS, wz = z / (double) STEPS;
            double dx = wx - origin[0], dz = wz - origin[2];
            double s = (dx * vz - dz * vx) / det, t = (ux * dz - uz * dx) / det;
            double supportX = Math.clamp(s, 0, 1), supportZ = Math.clamp(t, 0, 1);
            double ds = s - supportX, dt = t - supportZ;
            double ex = ds * ux + dt * vx, ez = ds * uz + dt * vz, square = ex * ex + ez * ez;
            // The exact root only for those that come close to counting.
            if (square > far) continue;
                int tileIndex = tileRow | (z & TILE_MASK);
                long previous = tile != null ? tile[tileIndex] ^ EMPTY_SAMPLE : overflowSample(x, z);
            float previousDistance = Float.intBitsToFloat((int) (previous >>> 32));
            if (square > (double) previousDistance * previousDistance * ALMOST) continue;
            float distance = contactDistance(ex, ez);
            if (distance >= reach || distance > previousDistance) continue;
            // Outside the actual block use its edge height. Extending the tilted
            // plane across open sea would make the water lift or sink with the hull.
            double rimY = origin[1] + supportX * uy + supportZ * vy;
            double raw = ocean.rawHeightAt(wx, wz);
            if (!Double.isFinite(raw)) continue;
            // A submerged ledge can sit several blocks below calm water on an
            // otherwise floating ship. It must not carve the sea down to that ledge.
            double overtopping = Math.max(0, raw - Math.max(rimY, seaLevel));
            float delta = 0.0f;
            if (overtopping != 0 || !Double.isFinite(lowered) || !Double.isFinite(strength)) {
                double exposure = OceanMeshMath.smoothstep(-lowered, 0, rimY - seaLevel);
                // The finite hull mask already handles ordinary waves below the crest.
                double clearance = lowered * OceanMeshMath.smoothstep(0, lowered, overtopping);
                double crestWeight = OceanMeshMath.smoothstep(lowered, lowered + 0.5, overtopping);
                double edge=Math.min(EDGE,reach*.5);
                double blendEdge = edge * crestWeight;
                double blendReach = lerp(edge, reach, crestWeight);
                double influence = (1 - OceanMeshMath.smoothstep(blendEdge, blendReach, distance)) * strength;
                delta = (float) (-(overtopping + clearance) * influence * exposure);
            }
            // A low deck behind a tall wall must not lower the exterior sea
            // through that wall. On a shared edge keep the higher contact.
            float previousDelta = offset(previous);
            if (distance == previousDistance && delta <= previousDelta) continue;
                long packed = packSample(distance, delta == 0.0f ? 0.0f : delta);
                if (tile == null && tileCount < MAX_TILES) tile = newTile(activeTileKey);
                // Encode the empty sample as zero so a reused tile can be cleared in bulk.
                if (tile != null) tile[tileIndex] = packed ^ EMPTY_SAMPLE;
                else overflowSamples.put(key(x, z), packed);
            if (delta == 0 || previousDelta != 0) continue;
            // A sample on a cell boundary belongs to both cells. This forces
            // matching vertices on the adjoining tessellated edges.
            for (int bx = Math.floorDiv(x - 1, STEPS); bx <= Math.floorDiv(x, STEPS); bx++)
                for (int bz = Math.floorDiv(z - 1, STEPS); bz <= Math.floorDiv(z, STEPS); bz++) {
                    blocks.add(key(bx, bz));
                    chunks.add(key(bx >> 4, bz >> 4));
                }
        }
        }
    }

    static float contactDistance(double x, double z) {
        if (x == 0.0 && z == 0.0) return 0.0f;
        double distance = Math.sqrt(x * x + z * z);
        if (distance >= Float.MIN_NORMAL && distance < Float.MAX_VALUE) {
            // A float discards 29 significand bits from a normal double. Use hypot
            // where the few double ulps between formulas could cross its float midpoint.
            long discarded = Double.doubleToRawLongBits(distance) & ((1L << 29) - 1);
            if (Math.abs(discarded - (1L << 28)) > 4) return (float) distance;
        }
        return (float) Math.hypot(x, z);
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
        if (gx == i && gz == j) return offset(sample(i, j));
        return HullSurfaceMask.interpolate(offset(sample(i, j)), offset(sample(i, j + 1)),
                offset(sample(i + 1, j + 1)), offset(sample(i + 1, j)),
                (float) (gx - i), (float) (gz - j));
    }

    private long sample(int x, int z) {
        long[] tile = tiles.get(key(x >> TILE_BITS, z >> TILE_BITS));
        int index = ((x & TILE_MASK) << TILE_BITS) | (z & TILE_MASK);
        return tile != null ? tile[index] ^ EMPTY_SAMPLE : overflowSample(x, z);
    }

    private long overflowSample(int x, int z) {
        return tileCount == MAX_TILES ? overflowSamples.get(key(x, z)) : EMPTY_SAMPLE;
    }

    private long[] newTile(long key) {
        int index = tileCount++;
        long[] tile = tilePool[index];
        if (tile == null) tilePool[index] = tile = new long[TILE_SIZE * TILE_SIZE];
        else Arrays.fill(tile, 0L);
        tiles.put(key, tile);
        return tile;
    }

    private static long packSample(float distance, float offset) {
        return (long) Float.floatToRawIntBits(distance) << 32 | (Float.floatToRawIntBits(offset) & 0xffffffffL);
    }

    private static float offset(long sample) { return Float.intBitsToFloat((int) sample); }

    private static long key(int x, int z) { return (long) x << 32 | (z & 0xffffffffL); }
}
