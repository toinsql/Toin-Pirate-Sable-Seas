package com.toin.piratesableseas.client;

import com.toin.piratesableseas.hull.HullInteriorMap;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The sea opens around a hull as soon as its shape is known, and the hull's own mesh arrives some frames later. Between
 * the two there would be a pit with the dark seabed at its bottom. The sea waits for the planks.
 */
public final class DrawnHulls {
    /** A renderer that never reports its sections must not keep the hold full of sea. */
    private static final long PATIENCE = 5_000_000_000L;
    /** Ship to the time it was first asked for, or 0 once all of it was seen on screen. */
    private static final Map<Object, Long> WAITING = new WeakHashMap<>();
    private DrawnHulls() {}

    /** Render thread only. */
    public static boolean ready(Object sublevel, HullInteriorMap map) {
        Long since = WAITING.get(sublevel);
        if (since != null && since == 0) return true;
        long now = System.nanoTime();
        if (since == null) WAITING.put(sublevel, since = now);
        if (now - since < PATIENCE && sublevel instanceof ClientSubLevel ship && !compiled(ship, map)) return false;
        WAITING.put(sublevel, 0L);
        return true;
    }

    private static boolean compiled(ClientSubLevel ship, HullInteriorMap map) {
        var data = ship.getRenderData();
        if (data == null || ship.getPlot() == null) return false;
        boolean any = false;
        for (var holder : ship.getPlot().getLoadedChunks()) {
            if (holder == null || holder.getPos() == null || holder.getChunk() == null) continue;
            var chunk = holder.getChunk();
            int x = holder.getPos().x, z = holder.getPos().z;
            if (x < map.minX() >> 4 || x > map.maxX() >> 4 || z < map.minZ() >> 4 || z > map.maxZ() >> 4) continue;
            for (int i = 0; i < chunk.getSectionsCount(); i++) {
                if (chunk.getSection(i).hasOnlyAir()) continue;
                if (!data.isSectionCompiled(x, chunk.getSectionYFromSectionIndex(i), z)) return false;
                any = true;
            }
        }
        return any;
    }
}
