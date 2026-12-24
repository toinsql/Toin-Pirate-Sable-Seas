package com.toin.piratesableseas.ocean;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.material.FluidState;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class PortShelterTest {
    @BeforeAll static void start() throws Exception {
        net.neoforged.fml.loading.LoadingModList.of(java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        // Tags arrive with a data pack. This test only needs water to be water.
        var bind = net.minecraft.core.Holder.Reference.class.getDeclaredMethod("bindTags", java.util.Collection.class);
        bind.setAccessible(true);
        var water = net.minecraft.core.registries.BuiltInRegistries.FLUID.getHolderOrThrow(
                net.minecraft.core.registries.BuiltInRegistries.FLUID.getResourceKey(net.minecraft.world.level.material.Fluids.WATER).orElseThrow());
        previous = water.tags().toList();
        bound = water;
        bind.invoke(water, java.util.List.of(net.minecraft.tags.FluidTags.WATER));
    }
    private static java.util.List<net.minecraft.tags.TagKey<net.minecraft.world.level.material.Fluid>> previous;
    private static net.minecraft.core.Holder.Reference<net.minecraft.world.level.material.Fluid> bound;
    @AfterAll static void restore() throws Exception {
        var bind = net.minecraft.core.Holder.Reference.class.getDeclaredMethod("bindTags", java.util.Collection.class);
        bind.setAccessible(true);
        bind.invoke(bound, previous);
    }
    @AfterEach void clear() { OceanEnvironment.clearCache(); }

    /** Open sea with a pier three blocks wide along Z. */
    private static BlockGetter sea(int height, BlockState pier) {
        int surface = (int) Math.round(GerstnerOcean.getSeaLevel());
        return new BlockGetter() {
            @Override public BlockEntity getBlockEntity(BlockPos pos) { return null; }
            @Override public BlockState getBlockState(BlockPos pos) {
                if (pos.getY() < surface) return Blocks.WATER.defaultBlockState();
                return pier != null && pos.getY() == surface + height && Math.abs(pos.getX() - 8) <= 1 ? pier : Blocks.AIR.defaultBlockState();
            }
            @Override public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
            @Override public int getHeight() { return 384; }
            @Override public int getMinBuildHeight() { return -64; }
        };
    }
    private static float factor(BlockGetter sea, double x) {
        OceanEnvironment.clearCache();
        return OceanEnvironment.getWaveFactor(sea, x, 8.5);
    }

    @Test void wavesStayBelowAPier() {
        assertEquals(1, factor(sea(0, null), 8.5), 1e-3);
        var planks = Blocks.OAK_PLANKS.defaultBlockState();
        float last = 0;
        for (int height = 1; height <= 7; height++) {
            float under = factor(sea(height, planks), 8.5);
            assertTrue(under > last && under <= height / 8f + .01, height + " " + under);
            last = under;
        }
        assertEquals(1, factor(sea(9, planks), 8.5), 1e-3);
    }
    @Test void shelterFadesOutAroundThePier() {
        var sea = sea(1, Blocks.OAK_PLANKS.defaultBlockState());
        float last = 0;
        for (int x = 9; x <= 24; x++) {
            float now = factor(sea, x + .5);
            assertTrue(now >= last && now - last < .15, x + " " + now);
            last = now;
        }
        assertEquals(1, last, 1e-3);
    }
    @Test void slabPiersCountFromTheirOwnUnderside() {
        var slab = Blocks.OAK_SLAB.defaultBlockState();
        float bottom = factor(sea(1, slab), 8.5);
        float top = factor(sea(1, slab.setValue(net.minecraft.world.level.block.SlabBlock.TYPE, SlabType.TOP)), 8.5);
        assertTrue(bottom > 0 && top > bottom);
    }
}
