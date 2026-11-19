package com.toin.piratesableseas.flood;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SurfaceFloodGridTest {
    private SurfaceFloodGrid.Terrain floor(boolean sea) {
        return new SurfaceFloodGrid.Terrain() {
            public boolean loaded(SurfaceFloodGrid.Cell c) { return true; }
            public boolean solid(SurfaceFloodGrid.Cell c) { return c.y() == 0; }
            public boolean water(SurfaceFloodGrid.Cell c) { return sea && c.x() >= 2; }
        };
    }
    @Test void aBucketSpreadsOneNeighbourAtATimeAndConservesItsFiniteVolume() {
        var grid = new SurfaceFloodGrid(); var centre = new SurfaceFloodGrid.Cell(0, 1, 0);
        assertEquals(1, grid.add(centre, 1)); grid.step(floor(false));
        assertEquals(1, grid.total(), 1e-6);
        assertEquals(5, grid.cells().size());
        assertEquals(0, grid.get(new SurfaceFloodGrid.Cell(2, 1, 0)));
        for (int i = 0; i < 100; i++) { grid.step(floor(false)); assertEquals(1, grid.total(), 1e-4); }
        assertTrue(grid.cells().size() > 5);
    }
    @Test void waterFallsAndStopsAtTheFloorRatherThanTeleportingThere() {
        var grid = new SurfaceFloodGrid(); grid.add(new SurfaceFloodGrid.Cell(0, 3, 0), 1);
        grid.step(floor(false));
        assertEquals(0, grid.get(new SurfaceFloodGrid.Cell(0, 1, 0)));
        assertEquals(0.5, grid.get(new SurfaceFloodGrid.Cell(0, 2, 0)), 1e-6);
        for (int i = 0; i < 20; i++) grid.step(floor(false));
        assertEquals(1, grid.total(), 1e-4);
        assertEquals(0, grid.cells().keySet().stream().filter(c -> c.y() < 1).count());
    }
    @Test void seaAbsorbsTheWaterAndAnUnloadedNeighbourIsNeverQueried() {
        var grid = new SurfaceFloodGrid(); grid.add(new SurfaceFloodGrid.Cell(1, 1, 0), 1);
        grid.step(floor(true)); assertTrue(grid.total() < 1);
        assertTrue(grid.cells().keySet().stream().noneMatch(c -> c.x() >= 2));
        var isolated = new SurfaceFloodGrid(); var c = new SurfaceFloodGrid.Cell(0, 1, 0); isolated.add(c, 1);
        isolated.step(new SurfaceFloodGrid.Terrain() {
            public boolean loaded(SurfaceFloodGrid.Cell p) { return p.equals(c); }
            public boolean solid(SurfaceFloodGrid.Cell p) { assertEquals(c, p); return false; }
            public boolean water(SurfaceFloodGrid.Cell p) { assertEquals(c, p); return false; }
        });
        assertEquals(1, isolated.total());
    }
    @Test void aSmallPuddleCanBeScoopedWithoutCreatingNegativeWater() {
        var grid = new SurfaceFloodGrid(); var c = new SurfaceFloodGrid.Cell(0, 1, 0); grid.add(c, 0.02f);
        assertEquals(0.02f, grid.drain(c, 1)); assertEquals(0, grid.total());
        assertEquals(0, grid.drain(c, 1));
    }
}
