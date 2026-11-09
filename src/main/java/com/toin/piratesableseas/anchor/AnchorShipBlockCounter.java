package com.toin.piratesableseas.anchor;

import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/** Counts occupied blocks in the loaded chunks of a Sable sublevel. */
final class AnchorShipBlockCounter {
    private AnchorShipBlockCounter() {}

    /** Returns at most {@code limit}, or -1 when a loaded chunk is unavailable. */
    static int countUpTo(SubLevel ship, int limit) {
        if (ship == null || limit <= 0) return -1;
        int count = 0;
        var holders = ship.getPlot().getLoadedChunks();
        if (holders.isEmpty()) return -1;
        for (var holder : holders) {
            LevelChunk chunk = holder.getChunk();
            if (chunk == null) return -1;
            for (LevelChunkSection section : chunk.getSections()) {
                count += AnchorSectionBlockCounter.countUpTo(section, limit - count);
                if (count >= limit) return limit;
            }
        }
        return count;
    }

}
