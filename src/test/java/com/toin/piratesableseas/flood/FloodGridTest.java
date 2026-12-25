package com.toin.piratesableseas.flood;

import com.toin.piratesableseas.hull.HullInteriorMap;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FloodGridTest {
    @Test void externalSprayParcelsAreCappedAndDoNotCreateWaterInSolidCells() {
        FloodGrid grid = hull();
        grid.set(OX + 7, OY + 1, OZ + 4, 0.9f);
        assertEquals(0.1f, grid.add(OX + 7, OY + 1, OZ + 4, 0.5f), 0.000001f);
        assertEquals(0, grid.add(OX + 7, OY, OZ + 4, 0.5f));
        assertEquals(1, grid.totalVolume(), 0.000001f);
    }
    @Test void fallingWaterCannotAlsoTravelSidewaysInTheSameStep() {
        FloodGrid grid = hull();
        int x = OX + 7, z = OZ + 4;
        grid.set(x, OY + 2, z, 0.5f);
        grid.step(solid, (a, b, c) -> 0, 0.1, 0);
        assertEquals(0.5f, grid.get(x, OY + 1, z));
        assertEquals(0, grid.get(x + 1, OY + 1, z));
        assertEquals(0, grid.get(x + 2, OY + 1, z));
        grid.step(solid, (a, b, c) -> 0, 0.1, 0);
        assertTrue(grid.get(x + 1, OY + 1, z) > 0);
        assertEquals(0, grid.get(x + 2, OY + 1, z));
        assertEquals(0.5f, grid.totalVolume(), 0.0001f);
    }
    // Same dimensions and offset as the M7 synthetic hull.
    private static final int OX = -3, OY = 4, OZ = -2;
    private final boolean[][][] blocks = new boolean[15][5][9];
    private final HullInteriorMap.SolidQuery solid = (x, y, z) -> {
        int a = x - OX, b = y - OY, c = z - OZ;
        return a >= 0 && a < 15 && b >= 0 && b < 5 && c >= 0 && c < 9 && blocks[a][b][c];
    };

    private FloodGrid hull() {
        for (int x = 3; x < 12; x++) for (int z = 2; z < 7; z++) {
            blocks[x][0][z] = true;
            for (int y = 1; y < 4; y++)
                if (x == 3 || x == 11 || z == 2 || z == 6) blocks[x][y][z] = true;
        }
        HullInteriorMap map = HullInteriorMap.compute(solid, OX, OY, OZ,
                OX + 14, OY + 4, OZ + 8, 32, 6);
        assertEquals(63, map.interiorCount());
        return new FloodGrid(map);
    }

    private void hole() { blocks[7][2][2] = false; }
    private double head(int x, int y, int z) {
        return x == OX + 7 && y == OY + 2 && z == OZ + 2 ? 2 : 0;
    }

    @Test void submergedFloorBreachFeedsTheLayerAboveWithoutCrossingADeck() {
        FloodGrid grid=hull();
        blocks[7][0][4]=false;
        int x=OX+7,z=OZ+4;
        grid.set(x,OY+1,z,1);
        grid.step(solid,(a,b,c)->4,.1,.3,false);
        assertEquals(.06,grid.get(x,OY+2,z),1e-6);
        assertEquals(1.06,grid.totalVolume(),1e-6);
        blocks[7][2][4]=true;
        grid.fill(0);
        grid.set(x,OY+1,z,1);
        grid.step(solid,(a,b,c)->4,.1,.3,false);
        assertEquals(1,grid.totalVolume(),1e-6);
    }

    @Test void sealedHullStaysDry() {
        FloodGrid grid = hull();
        for (int i = 0; i < 100; i++) assertFalse(grid.step(solid, this::head, 0.1, 0.3));
        assertEquals(0, grid.totalVolume());
    }

    @Test void debugFillAndOpeningCountUseInteriorFaces() {
        FloodGrid grid = hull();
        assertEquals(21, grid.countOpenings(solid)); // Open deck, despite watertight walls.
        hole();
        assertEquals(22, grid.countOpenings(solid));
        grid.fill(0.5f);
        assertEquals(31.5f, grid.totalVolume());
        grid.fill(0);
        assertEquals(0, grid.totalVolume());
        assertThrows(IllegalArgumentException.class, () -> grid.fill(1.01f));
    }

    @Test void holeFillsSlowlyAndSettlesToFloor() {
        FloodGrid grid = hull();
        hole();
        float previous = 0;
        for (int i = 0; i < 50; i++) {
            grid.step(solid, this::head, 0.1, 0.3);
            float now = grid.totalVolume();
            assertTrue(now >= previous - 0.00001);
            assertTrue(now - previous < 0.05);
            previous = now;
        }
        assertTrue(previous > 1);
        float floor = 0, upper = 0;
        for (int x = 4; x <= 10; x++) for (int z = 3; z <= 5; z++) {
            floor += grid.get(OX + x, OY + 1, OZ + z);
            upper += grid.get(OX + x, OY + 2, OZ + z);
        }
        assertTrue(floor > upper);
        assertTrue(grid.get(OX + 6, OY + 1, OZ + 3) > 0);
    }

    @Test void spreadsAndConservesWithoutOpenings() {
        FloodGrid grid = hull();
        grid.set(OX + 7, OY + 3, OZ + 4, 1);
        grid.set(OX + 7, OY + 2, OZ + 4, 1);
        float initial = grid.totalVolume();
        for (int i = 0; i < 100; i++) grid.step(solid, (x, y, z) -> 0, 0.1, 0.3);
        assertEquals(initial, grid.totalVolume(), 0.0001);
        assertTrue(grid.get(OX + 6, OY + 1, OZ + 4) > 0);
        assertTrue(grid.get(OX + 8, OY + 1, OZ + 4) > 0);
        assertEquals(grid.get(OX + 6, OY + 1, OZ + 4), grid.get(OX + 8, OY + 1, OZ + 4), 0.000001);
    }

    @Test void dryHoleDrains() {
        for (double head : new double[] {0, -1}) {
            FloodGrid grid = hull();
            grid.set(OX + 7, OY + 2, OZ + 3, 1);
            hole();
            float initial = grid.totalVolume();
            grid.step(solid, (x, y, z) -> head, 0.1, 0.3);
            assertTrue(grid.totalVolume() < initial);
        }
    }

    @Test void snapshotsAreIndependentAndValidated() {
        FloodGrid grid = hull();
        grid.set(OX + 7, OY + 1, OZ + 4, 0.75f);
        float[] saved = grid.snapshot();
        grid.set(OX + 7, OY + 1, OZ + 4, 0);
        grid.load(saved);
        saved[grid.index(OX + 7, OY + 1, OZ + 4)] = 0;
        assertEquals(0.75f, grid.get(OX + 7, OY + 1, OZ + 4));
        assertThrows(IllegalArgumentException.class, () -> grid.load(new float[1]));
        assertThrows(IllegalArgumentException.class, () -> grid.set(OX + 7, OY + 1, OZ + 4, Float.NaN));
    }

    @Test void floodingStillWorksAfterMapIsRecomputedWithHole() {
        hull();
        hole();
        HullInteriorMap map = HullInteriorMap.computeFloodInterior(solid, OX, OY, OZ,
                OX + 14, OY + 4, OZ + 8, 32, 6, 1);
        FloodGrid grid = new FloodGrid(map);
        for (int i = 0; i < 20; i++) grid.step(solid, this::head, 0.1, 0.3);
        assertTrue(grid.totalVolume() > 0);
    }

    @Test void remapPreservesOnlySharedInteriorAcrossChangedBounds() {
        hull();
        blocks[5][1][4] = true;
        HullInteriorMap oldMap = HullInteriorMap.computeFloodInterior(solid, OX, OY, OZ,
                OX + 14, OY + 4, OZ + 8, 32, 6, 1);
        FloodGrid oldGrid = new FloodGrid(oldMap);
        oldGrid.set(OX + 7, OY + 1, OZ + 4, 0.7f);
        oldGrid.set(OX + 6, OY + 1, OZ + 3, 0.8f);
        oldGrid.set(OX + 8, OY + 1, OZ + 4, 0.4f);
        float[] original = oldGrid.snapshot();
        blocks[5][1][4] = false;
        blocks[6][1][3] = true;
        HullInteriorMap nextMap = HullInteriorMap.computeFloodInterior(solid, OX + 1, OY, OZ,
                OX + 13, OY + 4, OZ + 8, 32, 6, 2);
        assertTrue(nextMap.isInterior(OX + 5, OY + 1, OZ + 4));
        assertFalse(nextMap.isInterior(OX + 6, OY + 1, OZ + 3));
        FloodGrid next = new FloodGrid(nextMap);
        next.load(FloodGrid.remap(oldMap, original, nextMap));
        assertArrayEquals(original, oldGrid.snapshot());
        assertEquals(0.7f, next.get(OX + 7, OY + 1, OZ + 4));
        assertEquals(0.4f, next.get(OX + 8, OY + 1, OZ + 4));
        assertEquals(0, next.get(OX + 5, OY + 1, OZ + 4));
        assertEquals(0, next.get(OX + 6, OY + 1, OZ + 3));
        assertEquals(1.1f, next.totalVolume(), 0.000001);
        assertTrue(next.totalVolume() <= oldGrid.totalVolume());
        assertThrows(IllegalArgumentException.class, () -> FloodGrid.remap(oldMap, new float[1], nextMap));
    }

    @Test void pluggedHoleKeepsWaterAndAllowsBucketCollection() {
        hull();
        hole();
        HullInteriorMap broken = HullInteriorMap.computeFloodInterior(solid, OX, OY, OZ,
                OX + 14, OY + 4, OZ + 8, 32, 6, 1);
        FloodGrid water = new FloodGrid(broken);
        water.set(OX + 7, OY + 1, OZ + 4, 1);
        water.set(OX + 6, OY + 1, OZ + 4, 1);
        blocks[7][2][2] = true;
        HullInteriorMap repaired = HullInteriorMap.computeFloodInterior(solid, OX, OY, OZ,
                OX + 14, OY + 4, OZ + 8, 32, 6, 2);
        FloodGrid after = new FloodGrid(repaired);
        after.load(FloodGrid.remap(broken, water.snapshot(), repaired));
        assertEquals(2, after.totalVolume(), 0.00001);
        for (int i = 0; i < 2; i++) after.step(solid, this::head, 0.1, 0.3);
        assertEquals(2, after.totalVolume(), 0.00001);
        int[] plan = FloodBucketMath.plan(after, repaired, OX + 7, OY + 1, OZ + 4);
        assertNotNull(plan);
        float remaining = 1;
        for (int cell : plan) remaining -= after.drain(cell, remaining);
        assertEquals(0, remaining, 0.000001);
        assertEquals(1, after.totalVolume(), 0.00001);
    }

    @org.junit.jupiter.api.Test void frozenGeometryGivesTheSameWaterAndTracksItsContents() {
        FloodGrid live = hull(), fast = hull();
        fast.freeze(solid);
        int dry = fast.revision();
        fast.step(solid, (a, b, c) -> 0, 0.1, .3, false);
        assertEquals(dry, fast.revision());
        for (var grid : java.util.List.of(live, fast)) grid.set(OX + 4, OY + 2, OZ + 3, 1);
        for (int i = 0; i < 40; i++) {
            for (var grid : java.util.List.of(live, fast)) {
                grid.step(solid, (a, b, c) -> i0(b), 0.1, .3, false);
                grid.tilt(solid, .2, 0.96, -.1);
            }
        }
        assertArrayEquals(live.snapshot(), fast.snapshot());
        double sum = 0, moment = 0;
        for (int y = OY - 9; y <= OY + 40; y++) for (int z = OZ - 9; z < OZ + 40; z++) for (int x = OX - 9; x < OX + 40; x++) {
            float held;
            try { held = fast.get(x, y, z); } catch (IndexOutOfBoundsException outside) { continue; }
            sum += held; moment += held * (x + .5);
        }
        assertEquals(sum, fast.contents()[0], 1e-6);
        assertEquals(moment, fast.contents()[1], 1e-4);
    }
    private static double i0(int y) { return y <= OY + 1 ? 1 : 0; }
    @Test void bailingTakesWhatIsThereAndNoMore() {
        FloodGrid grid = hull();
        grid.set(OX + 5, OY + 1, OZ + 4, 0.8f);
        grid.set(OX + 7, OY + 1, OZ + 4, 0.5f);
        assertEquals(1, grid.bail(1), 0.000001f);
        assertEquals(0.3f, grid.totalVolume(), 0.000001f);
        assertEquals(0.3f, grid.bail(5), 0.000001f);
        assertEquals(0, grid.bail(5));
        assertEquals(0, grid.bail(-1));
        assertEquals(0, grid.bail(Float.NaN));
    }
}
