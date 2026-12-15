package com.toin.piratesableseas.client;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OceanSourceWaterTest {
    private static java.lang.reflect.Method bindTags;
    private static List<net.minecraft.tags.TagKey<net.minecraft.world.level.material.Fluid>> previousTags;

    @BeforeAll static void bootstrap() throws Exception {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // Registry bootstrap does not load datapack tags in plain JUnit.
        var holder = Fluids.WATER.builtInRegistryHolder();
        previousTags = holder.tags().toList();
        bindTags = holder.getClass().getDeclaredMethod("bindTags", java.util.Collection.class);
        bindTags.setAccessible(true);
        bindTags.invoke(holder, List.of(FluidTags.WATER));
    }

    @AfterAll static void restoreTags() throws Exception {
        if (bindTags != null) bindTags.invoke(Fluids.WATER.builtInRegistryHolder(), previousTags);
    }

    private static LevelReader level(boolean loaded, FluidState stored, AtomicInteger chunkQueries) {
        BlockGetter chunk = (BlockGetter) Proxy.newProxyInstance(BlockGetter.class.getClassLoader(),
                new Class<?>[]{BlockGetter.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getFluidState")) return stored;
                    throw new AssertionError("Unexpected chunk query " + method.getName());
                });
        return (LevelReader) Proxy.newProxyInstance(LevelReader.class.getClassLoader(),
                new Class<?>[]{LevelReader.class}, (proxy, method, args) -> {
                    if (method.getName().equals("hasChunk")) {
                        assertEquals(-2, args[0]);
                        assertEquals(1, args[1]);
                        return loaded;
                    }
                    if (method.getName().equals("getChunkForCollisions")) {
                        assertTrue(loaded, "Unloaded columns must not request chunks");
                        chunkQueries.incrementAndGet();
                        return chunk;
                    }
                    if (method.getName().equals("getFluidState")) {
                        return Fluids.EMPTY.defaultFluidState();
                    }
                    throw new AssertionError("Unexpected world query " + method.getName());
                });
    }

    @Test void realOceanUnderADryHullStillSuppliesWaveAndFoamVertices() {
        var calls = new AtomicInteger();
        LevelReader level = level(true, Fluids.WATER.getSource(false), calls);
        BlockPos pos = new BlockPos(-17, 62, 31);
        assertFalse(level.getFluidState(pos).is(FluidTags.WATER), "Dry-interior gameplay view hides ocean water");
        assertTrue(OceanRenderer.hasSourceWaterColumn(level, pos), "Mesh must retain the stored ocean column");
        assertEquals(1, calls.get());
    }

    @Test void dryTerrainAndLavaDoNotBecomeOcean() {
        assertFalse(OceanRenderer.hasSourceWaterColumn(level(true, Fluids.EMPTY.defaultFluidState(),
                new AtomicInteger()), new BlockPos(-17, 62, 31)));
        assertFalse(OceanRenderer.hasSourceWaterColumn(level(true, Fluids.LAVA.getSource(false),
                new AtomicInteger()), new BlockPos(-17, 62, 31)));
    }

    @Test void unloadedColumnsDoNotForceChunkLoading() {
        var calls = new AtomicInteger();
        assertFalse(OceanRenderer.hasSourceWaterColumn(level(false, Fluids.WATER.getSource(false), calls),
                new BlockPos(-17, 62, 31)));
        assertEquals(0, calls.get());
    }

    @Test void rowReadsEveryPositionButResolvesItsChunkOnce() {
        var calls = new AtomicInteger();
        var wet = level(true, Fluids.WATER.getSource(false), calls);
        var row = new OceanRenderer.WaterColumns();
        for (int z = 16; z < 32; z++) assertTrue(row.read(wet, new BlockPos(-17, 62, z)));
        assertEquals(1, calls.get());
        var dry = level(false, Fluids.WATER.getSource(false), calls);
        assertFalse(new OceanRenderer.WaterColumns().read(dry, new BlockPos(-17, 62, 24)));
        assertEquals(1, calls.get());
    }
}
