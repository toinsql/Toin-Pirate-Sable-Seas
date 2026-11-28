package com.toin.piratesableseas.hull;

import com.toin.piratesableseas.flood.FloodGrid;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HullInteriorCacheTest {
    private static final HullInteriorManager.Bounds BOUNDS = new HullInteriorManager.Bounds(0, 0, 0, 4, 4, 4);

    @Test void unchangedGeometryKeepsMapAndCrestMaskAcrossRefresh() {
        var entry = new HullInteriorManager.Entry(null, new Object(), new Object());
        var original = entry.refreshSmall(geometry(false, Map.of()), BOUNDS, 10);
        var crest = original.crestMask();
        assertTrue(entry.fresh(BOUNDS, 49));
        assertFalse(entry.fresh(BOUNDS, 50));
        assertSame(original, entry.refreshSmall(geometry(false, Map.of()), BOUNDS, 50));
        assertSame(crest, entry.map.crestMask());
        assertTrue(entry.fresh(BOUNDS, 89));
        assertFalse(entry.fresh(BOUNDS, 49));
        entry.dirty = true;
        assertFalse(entry.fresh(BOUNDS, 89));
    }

    @Test void breachAndRepairReclassifyWhileKeepingFloodedInterior() {
        var entry = new HullInteriorManager.Entry(null, new Object(), new Object());
        var intact = entry.refreshSmall(geometry(false, Map.of()), BOUNDS, 20);
        var original = new FloodGrid(intact);
        assertEquals(0.75f, original.add(2, 1, 2, 0.75f));
        var breached = entry.refreshSmall(geometry(true, Map.of()), BOUNDS, 21);
        assertNotSame(intact, breached);
        assertTrue(breached.isInterior(2, 1, 2));
        assertFalse(breached.excludesWater(2, 1, 0));
        var leaking = new FloodGrid(breached);
        leaking.load(FloodGrid.remap(intact, original.snapshot(), breached));
        var repaired = entry.refreshSmall(geometry(false, Map.of()), BOUNDS, 22);
        assertNotSame(breached, repaired);
        assertTrue(repaired.excludesWater(2, 1, 0));
        var retained = new FloodGrid(repaired);
        retained.load(FloodGrid.remap(breached, leaking.snapshot(), repaired));
        assertEquals(0.75f, retained.totalVolume());
        assertEquals(0.75f, retained.get(2, 1, 2));
    }

    @Test void partialShapeAndBoundsArePartOfTheGeometryCheck() {
        var entry = new HullInteriorManager.Entry(null, new Object(), new Object());
        int cornerFloor = 4 * 5 + 4;
        var lower = Map.of(cornerFloor, List.of(new HullInteriorMap.Box(4, 0, 4, 5, 0.5, 5)));
        var upper = Map.of(cornerFloor, List.of(new HullInteriorMap.Box(4, 0.5, 4, 5, 1, 5)));
        var bottomSlab = entry.refreshSmall(geometry(false, lower), BOUNDS, 1);
        var topSlab = entry.refreshSmall(geometry(false, upper), BOUNDS, 2);
        assertNotSame(bottomSlab, topSlab);
        assertTrue(bottomSlab.excludesWater(4.5, 0.25, 4.5));
        assertFalse(topSlab.excludesWater(4.5, 0.25, 4.5));
        assertTrue(topSlab.excludesWater(4.5, 0.75, 4.5));
        var full = geometry(false, Map.of());
        var original = entry.refreshSmall(full, BOUNDS, 3);
        var shifted = new HullInteriorManager.Bounds(-9, 0, 0, -5, 4, 4);
        var moved = entry.refreshSmall(full, shifted, 4);
        assertNotSame(original, moved);
        assertTrue(moved.isInterior(-7, 1, 2));
    }

    private static HullInteriorManager.BlockSnapshot geometry(boolean breached,
            Map<Integer, List<HullInteriorMap.Box>> partial) {
        BitSet solid = new BitSet(125);
        for (int y = 0; y <= 3; y++) for (int z = 0; z <= 4; z++) for (int x = 0; x <= 4; x++) {
            boolean opening = breached && y > 0 && z == 0 && x > 0 && x < 4;
            if (!opening && (y == 0 || x == 0 || x == 4 || z == 0 || z == 4)) {
                solid.set((y * 5 + z) * 5 + x);
            }
        }
        return new HullInteriorManager.BlockSnapshot(solid, partial);
    }
}
