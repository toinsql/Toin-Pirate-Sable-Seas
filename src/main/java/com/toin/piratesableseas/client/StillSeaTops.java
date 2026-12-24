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
 * The mesh of a section decides once which water tops belong to the ocean renderer, and the waves change later: chunks
 * load, a pier goes up, a ship is assembled. Two things go wrong then. A flat top left in the mesh shows inside heeled
 * hulls and in wave troughs. A top left out where the sea became still is drawn by nobody, a hole down to the dark
 * seabed. Remember both kinds, and rebuild the section once the mesh and the sea disagree. Until then the ocean
 * renderer closes the holes with flat tops of its own.
 */
public final class StillSeaTops {
    private static final int SECTIONS_PER_TICK = 4, FIRST_WAIT = 20, LONGEST_WAIT = 1200;
    /** Section to a 16 x 16 bitmap of the tops its mesh still draws. Written by meshing workers. */
    private static final Map<Long, long[]> KEPT = new ConcurrentHashMap<>();
    /** Tops that the mesh leaves to the waves. */
    static final SectionTops SWEPT = new SectionTops();
    private record Rebuild(long next, int pause) {}
    private static final Map<Long, Rebuild> REBUILDS = new java.util.HashMap<>();
    private static Iterator<Map.Entry<Long, long[]>> keptCursor, sweptCursor;
    private static int rebuilt;
    private StillSeaTops() {}

    /** Called by the chunk meshers for a water top that they leave visible. */
    public static void kept(int x, int y, int z) {
        if (y != surfaceBlock()) return;
        SWEPT.mark(x, z, false);
        SectionTops.mark(KEPT, SectionTops.key(x, z), x, z, true);
    }

    /** Called by the chunk meshers for a water top that the waves replace. */
    public static void swept(int x, int y, int z) {
        if (y == surfaceBlock()) SWEPT.mark(x, z, true);
    }

    /** Whether the mesh of a section may still draw flat tops at sea level. */
    static boolean keeps(long key) { return KEPT.containsKey(key); }

    static void clear() { KEPT.clear(); SWEPT.clear(); REBUILDS.clear(); keptCursor = sweptCursor = null; rebuilt = 0; }
    static int rebuilt() { return rebuilt; }

    static void tick(Minecraft mc) {
        if (mc.level == null) { clear(); return; }
        keptCursor = sweep(mc, KEPT, keptCursor, true);
        sweptCursor = sweep(mc, SWEPT.shown, sweptCursor, false);
    }

    private static Iterator<Map.Entry<Long, long[]>> sweep(Minecraft mc, Map<Long, long[]> tops,
            Iterator<Map.Entry<Long, long[]>> cursor, boolean kept) {
        if (tops.isEmpty()) return null;
        if (cursor == null || !cursor.hasNext()) {
            java.util.function.LongPredicate gone = key -> !mc.level.hasChunk(SectionPos.x(key), SectionPos.z(key));
            if (kept) { KEPT.keySet().removeIf(gone::test); REBUILDS.keySet().removeIf(gone::test); }
            else SWEPT.forgetIf(gone);
            cursor = tops.entrySet().iterator();
        }
        long now = mc.level.getGameTime();
        for (int n = 0; n < SECTIONS_PER_TICK && cursor.hasNext(); n++) {
            var entry = cursor.next();
            long key = entry.getKey();
            int cx = SectionPos.x(key), cz = SectionPos.z(key);
            if (!mc.level.hasChunk(cx, cz)) continue;
            var last = REBUILDS.get(key);
            if (last != null && now < last.next || !disagrees(mc, entry.getValue(), cx << 4, cz << 4, kept)) continue;
            if (kept) KEPT.remove(key);
            // A mesher that keeps disagreeing gets to rebuild the same section less and less often.
            int pause = last == null || now - last.next > LONGEST_WAIT ? FIRST_WAIT : Math.min(LONGEST_WAIT, last.pause * 2);
            REBUILDS.put(key, new Rebuild(now + pause, pause));
            rebuilt++;
            mc.levelRenderer.setSectionDirty(cx, SectionPos.y(key), cz);
        }
        return cursor;
    }

    /** Kept tops must lie in still water and swept ones in the waves. The holes are already closed, so a sample does. */
    private static boolean disagrees(Minecraft mc, long[] bits, int x, int z, boolean kept) {
        int y = surfaceBlock();
        for (int word = 0; word < 4; word++)
            for (long left = kept ? bits[word] : bits[word] & 0x1111_0000_1111_0000L; left != 0; left &= left - 1) {
                int bit = word << 6 | Long.numberOfTrailingZeros(left), bx = x + (bit & 15), bz = z + (bit >> 4);
                if (OceanEnvironment.isOpenOceanWaterSurface(mc.level, bx, y, bz) == kept
                        && (kept || mc.level.getFluidState(new BlockPos(bx, y, bz)).is(net.minecraft.tags.FluidTags.WATER))) return true;
            }
        return false;
    }

    static int surfaceBlock() { return (int) Math.round(GerstnerOcean.getSeaLevel()) - 1; }
}
