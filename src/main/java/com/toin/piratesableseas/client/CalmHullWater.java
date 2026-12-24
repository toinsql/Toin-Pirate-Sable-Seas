package com.toin.piratesableseas.client;

import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Chunk meshes own the water where the sea is calm, and they cannot be cut to the shape of a hull.
 * Around each nearby hull the mesher gives its water tops up and the ocean renderer draws them, clipped.
 * The bitmaps say which tops the meshes on screen left out, so nothing is drawn twice or left open. A worker
 * finishes a mesh some frames before it is uploaded, and the hand-over waits for that upload: drawn from the start of
 * the build, the water around a hull blinks each time the hull moves.
 */
public final class CalmHullWater {
    static final int MARGIN = 5, TRIGGER = 1, RANGE = 72, RELEASE = 96, RETRY_TICKS = 40;

    record Area(int x0, int z0, int x1, int z1) {
        boolean has(int x, int z) { return x >= x0 && x < x1 && z >= z0 && z < z1; }
        boolean holds(AABB b, int margin) {
            return b.minX - margin >= x0 && b.maxX + margin <= x1 && b.minZ - margin >= z0 && b.maxZ + margin <= z1;
        }
        static Area around(AABB b, int margin) {
            return new Area((int) Math.floor(b.minX) - margin, (int) Math.floor(b.minZ) - margin,
                    (int) Math.ceil(b.maxX) + margin, (int) Math.ceil(b.maxZ) + margin);
        }
    }

    /** Section to the 16 x 16 tops that its newest mesh leaves out, uploaded or not. Written by meshing workers. */
    private static final Map<Long, long[]> BUILT = new ConcurrentHashMap<>();
    /** The same for the mesh on screen. */
    private static final Map<Long, long[]> HIDDEN = new ConcurrentHashMap<>();
    /** Set by the first upload that a chunk renderer reports. Without it a top counts from its build. */
    private static volatile boolean uploads;
    private static final Map<Object, Area> AREAS = new IdentityHashMap<>();
    private static final Map<Long, Long> RELEASING = new java.util.HashMap<>();
    private static volatile Area[] published = new Area[0];
    private static volatile Level owner;
    private CalmHullWater() {}

    /** Called by the chunk meshers for each water top. True when the ocean renderer draws it instead. */
    public static boolean takes(Level level, int x, int y, int z, boolean source) {
        if (level == null || level != owner || y != StillSeaTops.surfaceBlock()) return false;
        boolean take = source && within(published, x, z);
        long key = SectionPos.asLong(x >> 4, y >> 4, z >> 4);
        if (take || BUILT.containsKey(key)) mark(BUILT, key, x, z, take);
        if (!uploads && (take || HIDDEN.containsKey(key))) mark(HIDDEN, key, x, z, take);
        return take;
    }

    /** Called by the chunk renderers when the mesh of a section goes on screen. */
    public static void uploaded(int x, int y, int z) {
        uploads = true;
        if (y == StillSeaTops.surfaceBlock() >> 4 && !(BUILT.isEmpty() && HIDDEN.isEmpty())) show(BUILT, HIDDEN, SectionPos.asLong(x, y, z));
    }

    static void show(Map<Long, long[]> built, Map<Long, long[]> shown, long key) {
        long[] bits = built.get(key);
        if (bits == null) shown.remove(key); else shown.put(key, bits);
    }

    static boolean within(Area[] areas, int x, int z) {
        for (Area a : areas) if (a.has(x, z)) return true;
        return false;
    }

    static void mark(Map<Long, long[]> map, long key, int x, int z, boolean on) {
        int bit = (z & 15) << 4 | x & 15;
        map.compute(key, (k, old) -> {
            long[] bits = old == null ? new long[4] : old.clone();
            if (on) bits[bit >> 6] |= 1L << bit; else bits[bit >> 6] &= ~(1L << bit);
            return (bits[0] | bits[1] | bits[2] | bits[3]) == 0 ? null : bits;
        });
    }

    static boolean isEmpty() { return HIDDEN.isEmpty(); }

    static boolean hidden(int x, int z) {
        if (HIDDEN.isEmpty()) return false;
        long[] bits = HIDDEN.get(SectionPos.asLong(x >> 4, StillSeaTops.surfaceBlock() >> 4, z >> 4));
        int bit = (z & 15) << 4 | x & 15;
        return bits != null && (bits[bit >> 6] >>> bit & 1) != 0;
    }

    interface Column { void at(int x, int z); }

    static void forEach(Column column) {
        for (var e : HIDDEN.entrySet()) {
            int x = SectionPos.x(e.getKey()) << 4, z = SectionPos.z(e.getKey()) << 4;
            for (int word = 0; word < 4; word++)
                for (long left = e.getValue()[word]; left != 0; left &= left - 1) {
                    int bit = word << 6 | Long.numberOfTrailingZeros(left);
                    column.at(x + (bit & 15), z + (bit >> 4));
                }
        }
    }

    static void clear() {
        BUILT.clear(); HIDDEN.clear(); AREAS.clear(); RELEASING.clear();
        published = new Area[0];
        owner = null;
    }

    static void tick(Minecraft mc) {
        if (mc.level == null) { clear(); return; }
        if (owner != mc.level) { clear(); owner = mc.level; }
        if (mc.level.getGameTime() % 2 != 0 || mc.player == null) return;
        boolean drawn = mc.level.dimension() == Level.OVERWORLD;
        var eye = mc.gameRenderer.getMainCamera().getPosition();
        double sea = GerstnerOcean.getRestSurfaceHeight();
        // The ocean renderer stops 100 blocks above the sea. Give the tops back before that.
        drawn &= eye.y > sea - 24 && eye.y < sea + 90;
        Map<Object, AABB> hulls = drawn ? HullInteriorQuery.clientHullBounds() : Map.of();
        List<Area> dirty = new ArrayList<>();
        AREAS.entrySet().removeIf(e -> {
            AABB b = hulls.get(e.getKey());
            if (b != null && afloat(b, sea) && distance(b, eye.x, eye.z) < RELEASE) return false;
            dirty.add(e.getValue());
            return true;
        });
        hulls.forEach((ship, b) -> {
            Area last = AREAS.get(ship);
            if (last == null ? !afloat(b, sea) || distance(b, eye.x, eye.z) > RANGE : last.holds(b, TRIGGER)) return;
            Area next = Area.around(b, MARGIN);
            AREAS.put(ship, next);
            if (last != null) dirty.add(last);
            dirty.add(next);
        });
        if (!dirty.isEmpty()) {
            published = AREAS.values().toArray(Area[]::new);
            var sections = new java.util.HashSet<Long>();
            int y = StillSeaTops.surfaceBlock() >> 4;
            for (Area a : dirty)
                for (int x = a.x0 >> 4; x <= a.x1 - 1 >> 4; x++)
                    for (int z = a.z0 >> 4; z <= a.z1 - 1 >> 4; z++) sections.add(SectionPos.asLong(x, y, z));
            // In the open sea the mesh draws no tops, so a ship under way has nothing to ask of it.
            for (long key : sections) if ((StillSeaTops.keeps(key) || BUILT.containsKey(key))
                    && mc.level.hasChunk(SectionPos.x(key), SectionPos.z(key))) dirty(mc, key);
        }
        release(mc);
    }

    /** Drops tops whose mesh was rebuilt without them, or whose chunk is gone. */
    private static void release(Minecraft mc) {
        long now = mc.level.getGameTime();
        Area[] areas = published;
        RELEASING.keySet().removeIf(key -> !HIDDEN.containsKey(key));
        for (var e : HIDDEN.entrySet()) {
            long key = e.getKey();
            int cx = SectionPos.x(key), cz = SectionPos.z(key);
            if (!mc.level.hasChunk(cx, cz)) { BUILT.remove(key); HIDDEN.remove(key); continue; }
            boolean stale = false;
            for (int i = 0; i < 256 && !stale; i++)
                stale = (e.getValue()[i >> 6] >>> i & 1) != 0 && !within(areas, (cx << 4) + (i & 15), (cz << 4) + (i >> 4));
            if (!stale) { RELEASING.remove(key); continue; }
            Long since = RELEASING.putIfAbsent(key, now);
            if (since == null) dirty(mc, key);
            else if (now - since > RETRY_TICKS) {
                for (int i = 0; i < 256; i++) {
                    int x = (cx << 4) + (i & 15), z = (cz << 4) + (i >> 4);
                    if ((e.getValue()[i >> 6] >>> i & 1) != 0 && !within(areas, x, z)) { mark(BUILT, key, x, z, false); mark(HIDDEN, key, x, z, false); }
                }
                RELEASING.remove(key);
            }
        }
    }

    private static boolean afloat(AABB b, double sea) { return b.minY < sea + 1 && b.maxY > sea - 1; }
    private static double distance(AABB b, double x, double z) {
        return Math.max(Math.max(b.minX - x, x - b.maxX), Math.max(b.minZ - z, z - b.maxZ));
    }
    private static void dirty(Minecraft mc, long key) {
        mc.levelRenderer.setSectionDirty(SectionPos.x(key), SectionPos.y(key), SectionPos.z(key));
    }
}
