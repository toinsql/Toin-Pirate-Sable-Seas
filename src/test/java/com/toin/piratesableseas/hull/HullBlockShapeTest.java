package com.toin.piratesableseas.hull;

import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HullBlockShapeTest {
    @BeforeAll static void bootstrap() {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test void slabStateSelectsBottomTopOrFullHeight() {
        var state = Blocks.OAK_SLAB.defaultBlockState();
        var bottom = HullInteriorManager.blockShape(state.setValue(SlabBlock.TYPE, SlabType.BOTTOM),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO).bounds();
        var top = HullInteriorManager.blockShape(state.setValue(SlabBlock.TYPE, SlabType.TOP),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO).bounds();
        var full = HullInteriorManager.blockShape(state.setValue(SlabBlock.TYPE, SlabType.DOUBLE),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO).bounds();
        assertEquals(0, bottom.minY);
        assertEquals(0.5, bottom.maxY);
        assertEquals(0.5, top.minY);
        assertEquals(1, top.maxY);
        assertEquals(1, full.getYsize());
    }

    @Test void openTrapdoorFollowsItsFacingWithoutABlockSpecificMask() {
        var state = Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, true);
        var north = HullInteriorManager.blockShape(state.setValue(TrapDoorBlock.FACING, Direction.NORTH),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO).bounds();
        var east = HullInteriorManager.blockShape(state.setValue(TrapDoorBlock.FACING, Direction.EAST),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO).bounds();
        assertEquals(1, north.getXsize());
        assertEquals(3.0 / 16, north.getZsize());
        assertEquals(3.0 / 16, east.getXsize());
        assertEquals(1, east.getZsize());
        assertEquals(1, north.getYsize());
        assertEquals(1, east.getYsize());
    }
}
