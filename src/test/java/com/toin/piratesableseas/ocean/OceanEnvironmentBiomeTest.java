package com.toin.piratesableseas.ocean;

import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OceanEnvironmentBiomeTest {

    @Test
    void nonSodiumReaderUsesItsOwnBiomeLookupOnce() {
        AtomicInteger calls = new AtomicInteger();
        @SuppressWarnings("unchecked")
        Holder<Biome> biome = (Holder<Biome>) Proxy.newProxyInstance(Holder.class.getClassLoader(),
                new Class<?>[]{Holder.class}, (proxy, method, args) -> {
                    throw new AssertionError("Biome holder must be returned without inspecting it");
                });
        LevelReader reader = (LevelReader) Proxy.newProxyInstance(LevelReader.class.getClassLoader(),
                new Class<?>[]{LevelReader.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getBiome")) {
                        calls.incrementAndGet();
                        assertEquals(new BlockPos(-17, 62, 31), args[0]);
                        return biome;
                    }
                    throw new AssertionError("Unexpected terrain query: " + method.getName());
                });

        assertSame(biome, OceanEnvironment.getBiomeSafely(reader, new BlockPos(-17, 62, 31)));
        assertEquals(1, calls.get());
    }

    @Test
    void missingInputStaysNeutral() {
        assertNull(OceanEnvironment.getBiomeSafely(null, BlockPos.ZERO));
        LevelReader reader = (LevelReader) Proxy.newProxyInstance(LevelReader.class.getClassLoader(),
                new Class<?>[]{LevelReader.class}, (proxy, method, args) -> {
                    throw new AssertionError("Null position must not query terrain");
                });
        assertNull(OceanEnvironment.getBiomeSafely(reader, null));
    }
}
