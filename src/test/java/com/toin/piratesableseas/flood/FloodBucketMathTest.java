package com.toin.piratesableseas.flood;

import com.toin.piratesableseas.hull.HullInteriorMap;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FloodBucketMathTest {
    @Test void tinyScoopsCarryOnlyTheRemovedVolumeAndCannotCreateWaterWhenPoured() {
        var map = hull();
        var source = new FloodGrid(map);
        var destination = new FloodGrid(map);
        source.set(3, 1, 3, 0.02f);
        float before = source.totalVolume();
        float collected = FloodBucketMath.collect(source, map, 3, 1, 3);
        assertEquals(0.02f, collected, 1e-7);
        assertEquals(0, source.totalVolume());
        assertEquals(0, FloodBucketMath.collect(source, map, 3, 1, 3));
        destination.set(3, 1, 3, BucketPourMath.volume(collected));
        assertEquals(before, source.totalVolume() + destination.totalVolume(), 1e-7);
    }
    @Test void actualCollectionStopsAtOneWithoutEmptyingOtherCells() {
        var map = hull();
        var grid = new FloodGrid(map);
        grid.set(3, 1, 3, 0.75f);
        grid.set(4, 1, 3, 0.4f);
        grid.set(5, 1, 3, 0.9f);
        float before = grid.totalVolume();
        assertEquals(1, FloodBucketMath.collect(grid, map, 3, 1, 3), 1e-6);
        assertEquals(before - 1, grid.totalVolume(), 1e-6);
        assertEquals(0.15f, grid.get(4, 1, 3), 1e-6);
        assertEquals(0.9f, grid.get(5, 1, 3));
    }
    private static HullInteriorMap hull() {
        return HullInteriorMap.compute((x, y, z) -> y == 0 || (y < 4 && (x == 0 || x == 6 || z == 0 || z == 6)),
                0, 0, 0, 6, 4, 6, 32, 6);
    }

    @Test void partialBucketCollectsAvailableWater() {
        HullInteriorMap map = hull();
        FloodGrid grid = new FloodGrid(map);
        grid.set(3, 1, 3, 0.5f);
        grid.set(4, 1, 3, 0.49f);
        float[] before = grid.snapshot();
        int[] plan = FloodBucketMath.plan(grid, map, 3, 1, 3);
        assertNotNull(plan);
        assertArrayEquals(before, grid.snapshot());
        for (int cell : plan) grid.drain(cell, 1);
        assertEquals(0, grid.totalVolume());
    }

    @Test void planUsesNearestCellsAndDrainsOneBucket() {
        HullInteriorMap map = hull();
        FloodGrid grid = new FloodGrid(map);
        grid.set(3, 1, 3, 0.75f);
        grid.set(4, 1, 3, 0.4f);
        grid.set(5, 1, 3, 0.9f);
        int[] plan = FloodBucketMath.plan(grid, map, 3, 1, 3);
        assertNotNull(plan);
        assertArrayEquals(new int[] {grid.index(3, 1, 3), grid.index(4, 1, 3)}, plan);
        float before = grid.totalVolume(), remaining = 1;
        for (int cell : plan) remaining -= grid.drain(cell, remaining);
        assertEquals(0, remaining, 0.000001);
        assertEquals(before - 1, grid.totalVolume(), 0.000001);
        assertEquals(0.15f, grid.get(4, 1, 3), 0.000001);
        assertEquals(0.9f, grid.get(5, 1, 3));
    }
}
