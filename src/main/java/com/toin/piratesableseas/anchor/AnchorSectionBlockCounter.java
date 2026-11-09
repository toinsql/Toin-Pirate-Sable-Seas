package com.toin.piratesableseas.anchor;

import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.chunk.LevelChunkSection;

/** Counts solid or waterlogged blocks, excluding standalone fluids and air. */
final class AnchorSectionBlockCounter {
    private AnchorSectionBlockCounter() {}

    static int countUpTo(LevelChunkSection section, int limit) {
        if (section == null || section.hasOnlyAir() || limit <= 0) return 0;
        int count = 0;
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    var state = section.getBlockState(x, y, z);
                    if (!state.isAir() && !(state.getBlock() instanceof LiquidBlock) && ++count >= limit) return limit;
                }
            }
        }
        return count;
    }
}
