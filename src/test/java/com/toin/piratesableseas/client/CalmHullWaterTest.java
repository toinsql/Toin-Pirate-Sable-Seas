package com.toin.piratesableseas.client;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

class CalmHullWaterTest {
    @Test void theAreaFollowsAHullOnlyWhenItGetsCloseToTheEdge() {
        var hull = new AABB(-10.5, 60, -3.2, 4.5, 66, 20.1);
        var area = CalmHullWater.Area.around(hull, CalmHullWater.MARGIN);
        assertTrue(area.has(-16, -9) && area.has(9, 25));
        assertFalse(area.has(-17, 0) || area.has(10, 0));
        assertTrue(area.holds(hull.move(3.5, 0, -3.5), CalmHullWater.TRIGGER));
        assertFalse(area.holds(hull.move(5, 0, 0), CalmHullWater.TRIGGER));
    }

    @Test void topsAreTrackedOneByOneAcrossNegativeCoordinates() {
        var map = new HashMap<Long, long[]>();
        for (int x = -16; x < 0; x++) for (int z = -16; z < 0; z++) CalmHullWater.mark(map, 7, x, z, true);
        assertArrayEquals(new long[]{-1, -1, -1, -1}, map.get(7L));
        for (int x = -16; x < 0; x++) for (int z = -16; z < 0; z++) if (x != -3 || z != -9) CalmHullWater.mark(map, 7, x, z, false);
        assertEquals(1, java.util.Arrays.stream(map.get(7L)).map(Long::bitCount).sum());
        CalmHullWater.mark(map, 7, -3, -9, false);
        assertTrue(map.isEmpty());
    }

    @Test void theScreenChangesHandsOnlyWhenTheMeshIsUploaded() {
        var built = new HashMap<Long, long[]>();
        var shown = new HashMap<Long, long[]>();
        CalmHullWater.mark(built, 7, 3, 4, true);
        assertTrue(shown.isEmpty());
        CalmHullWater.show(built, shown, 7);
        assertEquals(1L << 3, shown.get(7L)[1]);
        CalmHullWater.mark(built, 7, 3, 4, false);
        assertEquals(1L << 3, shown.get(7L)[1]);
        CalmHullWater.show(built, shown, 7);
        assertTrue(shown.isEmpty());
    }
}
