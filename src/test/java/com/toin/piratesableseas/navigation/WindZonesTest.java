package com.toin.piratesableseas.navigation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WindZonesTest {
    @Test void portAndBiome() {
        assertEquals(3,WindZones.parse("dimension minecraft:the_nether;biome #minecraft:is_ocean minecraft:overworld;box minecraft:overworld -5 0 2 5 6 7").rules().size());
        assertEquals(0,WindZones.parse(" ").rules().size());
        assertThrows(IllegalArgumentException.class,()->WindZones.parse("box minecraft:overworld 7 1 1 0 3 5"));
        assertThrows(IllegalArgumentException.class,()->WindZones.parse("unknown x"));
    }
}
