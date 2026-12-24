package com.toin.piratesableseas.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.SectionPos;

/**
 * Water tops at sea level that the chunk meshes leave out, as 16 x 16 bitmaps per section. A worker finishes a mesh some
 * frames before it is uploaded, so the newest mesh and the one on screen are kept apart. Whoever draws in place of the
 * mesh must follow the one on screen: from the start of the build, the water blinks at every rebuild.
 */
final class SectionTops {
    /** Set by the first upload that a chunk renderer reports. Without one, a top counts from its build. */
    static volatile boolean uploads;
    private final Map<Long, long[]> built = new ConcurrentHashMap<>();
    final Map<Long, long[]> shown = new ConcurrentHashMap<>();

    static long key(int x, int z) { return SectionPos.asLong(x >> 4, StillSeaTops.surfaceBlock() >> 4, z >> 4); }

    /** Called by the meshers for one top. */
    void mark(int x, int z, boolean out) {
        long key = key(x, z);
        mark(built, key, x, z, out);
        if (!uploads) mark(shown, key, x, z, out);
    }

    /** The mesh of the section went on screen. */
    void uploaded(long key) {
        long[] bits = built.get(key);
        if (bits == null) shown.remove(key); else shown.put(key, bits);
    }

    /** Whether the mesh on screen leaves out this top. */
    boolean out(int x, int z) {
        long[] bits = bits(x, z);
        return bits != null && has(bits, x, z);
    }

    /** The tops that the mesh on screen leaves out in the section of a column, or null when it draws them all. */
    long[] bits(int x, int z) { return shown.isEmpty() ? null : shown.get(key(x, z)); }

    boolean known(long key) { return built.containsKey(key) || shown.containsKey(key); }
    boolean isEmpty() { return shown.isEmpty(); }
    void forget(long key) { built.remove(key); shown.remove(key); }
    void forget(long key, int x, int z) { mark(built, key, x, z, false); mark(shown, key, x, z, false); }
    void forgetIf(java.util.function.LongPredicate gone) {
        built.keySet().removeIf(gone::test);
        shown.keySet().removeIf(gone::test);
    }
    void clear() { built.clear(); shown.clear(); }

    static boolean has(long[] bits, int x, int z) {
        int bit = (z & 15) << 4 | x & 15;
        return (bits[bit >> 6] >>> bit & 1) != 0;
    }

    static void mark(Map<Long, long[]> map, long key, int x, int z, boolean on) {
        long[] now = map.get(key);
        if (now == null ? !on : has(now, x, z) == on) return;
        int bit = (z & 15) << 4 | x & 15;
        map.compute(key, (k, old) -> {
            long[] bits = old == null ? new long[4] : old.clone();
            if (on) bits[bit >> 6] |= 1L << bit; else bits[bit >> 6] &= ~(1L << bit);
            return (bits[0] | bits[1] | bits[2] | bits[3]) == 0 ? null : bits;
        });
    }
}
