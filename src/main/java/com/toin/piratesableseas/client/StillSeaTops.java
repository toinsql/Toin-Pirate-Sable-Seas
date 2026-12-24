package com.toin.piratesableseas.client;

import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.OceanEnvironment;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;

/**
 * A section meshed before its surroundings load keeps the flat top of its water, and nothing rebuilds it later.
 * That flat sheet then shows inside heeled hulls and in wave troughs. Remember those tops and rebuild the section
 * once the ocean mesh takes over.
 */
public final class StillSeaTops {
    private static final int SECTIONS_PER_TICK = 4, MAX_REBUILDS = 4;
    /** Section to a 16 x 16 bitmap of the tops its mesh still draws. Written by meshing workers. */
    private static final Map<Long, long[]> KEPT = new ConcurrentHashMap<>();
    private static final Map<Long, Integer> REBUILDS = new ConcurrentHashMap<>();
    private static Iterator<Map.Entry<Long, long[]>> cursor;
    private static int rebuilt;
    private StillSeaTops() {}

    /** Called by the chunk meshers for a water top that they leave visible. */
    public static void kept(int x, int y, int z) {
        if (y != surfaceBlock()) return;
        long key = SectionPos.asLong(x >> 4, y >> 4, z >> 4);
        int bit = (z & 15) << 4 | x & 15;
        KEPT.compute(key, (k, old) -> {
            long[] bits = old == null ? new long[4] : old.clone();
            bits[bit >> 6] |= 1L << bit;
            return bits;
        });
    }

    /** Whether the mesh of a section may still draw flat tops at sea level. */
    static boolean keeps(long key) { return KEPT.containsKey(key); }

    static void clear() { KEPT.clear(); REBUILDS.clear(); cursor = null; rebuilt = 0; }
    static int rebuilt() { return rebuilt; }

    static void tick(Minecraft mc) {
        if (mc.level == null) { clear(); return; }
        if (KEPT.isEmpty()) return;
        if (cursor == null || !cursor.hasNext()) cursor = KEPT.entrySet().iterator();
        int y = surfaceBlock();
        for (int n = 0; n < SECTIONS_PER_TICK && cursor.hasNext(); n++) {
            var entry = cursor.next();
            long key = entry.getKey();
            int cx = SectionPos.x(key), cz = SectionPos.z(key);
            if (!mc.level.hasChunk(cx, cz)) { cursor.remove(); REBUILDS.remove(key); continue; }
            if (REBUILDS.getOrDefault(key, 0) >= MAX_REBUILDS || !waves(mc, entry.getValue(), cx << 4, y, cz << 4)) continue;
            cursor.remove();
            // A mesher that keeps disagreeing must not rebuild the same section forever.
            REBUILDS.merge(key, 1, Integer::sum);
            rebuilt++;
            mc.levelRenderer.setSectionDirty(cx, SectionPos.y(key), cz);
        }
    }

    private static boolean waves(Minecraft mc, long[] bits, int x, int y, int z) {
        for (int word = 0; word < 4; word++)
            for (long left = bits[word]; left != 0; left &= left - 1) {
                int bit = word << 6 | Long.numberOfTrailingZeros(left);
                if (OceanEnvironment.isOpenOceanWaterSurface(mc.level, x + (bit & 15), y, z + (bit >> 4))) return true;
            }
        return false;
    }

    static int surfaceBlock() { return (int) Math.round(GerstnerOcean.getSeaLevel()) - 1; }
}
