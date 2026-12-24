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
        for (int x = -16; x < 0; x++) for (int z = -16; z < 0; z++) SectionTops.mark(map, 7, x, z, true);
        assertArrayEquals(new long[]{-1, -1, -1, -1}, map.get(7L));
        for (int x = -16; x < 0; x++) for (int z = -16; z < 0; z++) if (x != -3 || z != -9) SectionTops.mark(map, 7, x, z, false);
        assertEquals(1, java.util.Arrays.stream(map.get(7L)).map(Long::bitCount).sum());
        SectionTops.mark(map, 7, -3, -9, false);
        assertTrue(map.isEmpty());
    }

    @Test void theScreenChangesHandsOnlyWhenTheMeshIsUploaded() {
        var tops = new SectionTops();
        long key = SectionTops.key(-13, 20);
        SectionTops.uploads = true;
        try {
            tops.mark(-13, 20, true);
            assertFalse(tops.out(-13, 20));
            assertTrue(tops.known(key));
            tops.uploaded(key);
            assertTrue(tops.out(-13, 20));
            assertFalse(tops.out(-12, 20));
            tops.mark(-13, 20, false);
            assertTrue(tops.out(-13, 20));
            tops.uploaded(key);
            assertTrue(tops.isEmpty() && !tops.known(key));
        } finally { SectionTops.uploads = false; }
        // A renderer that never reports an upload: the build counts at once.
        tops.mark(5, 6, true);
        assertTrue(tops.out(5, 6));
    }
}
