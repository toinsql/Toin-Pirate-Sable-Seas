package com.toin.piratesableseas.anchor;

import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AnchorSectionBlockCounterTest {
    @BeforeAll static void bootstrap() {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test void countsWaterloggedBlocksWithoutCountingWater() {
        var palette = new PalettedContainer<>(Block.BLOCK_STATE_REGISTRY, Blocks.AIR.defaultBlockState(),
                PalettedContainer.Strategy.SECTION_STATES);
        var section = new LevelChunkSection(palette, null);
        for (int i = 0; i < 599; i++) {
            section.setBlockState(i & 15, (i >> 8) & 15, (i >> 4) & 15, Blocks.STONE.defaultBlockState());
        }
        section.setBlockState(7, 2, 6, Blocks.WATER.defaultBlockState());
        assertEquals(599, AnchorSectionBlockCounter.countUpTo(section, 600));
        section.setBlockState(7, 2, 6, Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.WATERLOGGED, true));
        assertEquals(600, AnchorSectionBlockCounter.countUpTo(section, 600));
        assertEquals(100, AnchorSectionBlockCounter.countUpTo(section, 100));
    }
}
