package com.toin.piratesableseas.hull;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HullInteriorMapTest {
    @Test void interruptedWorkStopsBeforeQueryingBlocks() {
        Thread.currentThread().interrupt();
        try {
            assertThrows(java.util.concurrent.CancellationException.class,
                    () -> HullInteriorMap.compute((x, y, z) -> {
                        fail("Cancelled work must not scan blocks");
                        return false;
                    }, 0, 0, 0, 8, 3, 4, 32, 6));
        } finally {
            Thread.interrupted();
        }
    }

    private static final int OX = -3, OY = 4, OZ = -2;

    private static boolean[][][] grid() {
        return new boolean[15][5][9];
    }

    private static void hull(boolean[][][] blocks, int startX, boolean floor) {
        for (int x = startX; x < startX + 9; x++) {
            for (int z = 2; z < 7; z++) {
                if (floor) blocks[x][0][z] = true;
                for (int y = 1; y < 4; y++) {
                    if (x == startX || x == startX + 8 || z == 2 || z == 6) blocks[x][y][z] = true;
                }
            }
        }
    }

    private static HullInteriorMap map(boolean[][][] blocks, int length, int hits, long version) {
        return HullInteriorMap.compute((x, y, z) -> blocks[x - OX][y - OY][z - OZ],
                OX, OY, OZ, OX + 14, OY + 4, OZ + 8, length, hits, version);
    }

    @Test void openRoofHullHasInteriorAndOutsideIsExcluded() {
        boolean[][][] blocks = grid();
        hull(blocks, 3, true);
        HullInteriorMap map = map(blocks, 32, 6, 123L);
        assertEquals(63, map.interiorCount());
        for (int x = 4; x <= 10; x++) for (int y = 1; y <= 3; y++) for (int z = 3; z <= 5; z++) {
            assertTrue(map.isInterior(OX + x, OY + y, OZ + z));
        }
        assertFalse(map.isInterior(OX + 2, OY + 1, OZ + 4));
        assertFalse(map.isInterior(OX + 4, OY, OZ + 3));
        assertFalse(map.isInterior(OX + 4, OY + 4, OZ + 3));
        assertFalse(map.isInterior(OX - 1, OY + 1, OZ + 3));
        assertFalse(map.isInterior(OX + 15, OY + 1, OZ + 3));
        assertEquals(OX, map.minX());
        assertEquals(OY, map.minY());
        assertEquals(OZ, map.minZ());
        assertEquals(OX + 14, map.maxX());
        assertEquals(OY + 4, map.maxY());
        assertEquals(OZ + 8, map.maxZ());
        assertEquals(123L, map.version());
    }

    @Test void singleWallHoleKeepsInteriorButLeavesAperture() {
        boolean[][][] blocks = grid();
        hull(blocks, 3, true);
        blocks[7][2][2] = false;
        HullInteriorMap map = map(blocks, 32, 6, 0);
        assertEquals(63, map.interiorCount());
        assertTrue(map.isInterior(OX + 7, OY + 1, OZ + 4));
        assertTrue(map.isInterior(OX + 7, OY + 2, OZ + 4));
        assertTrue(map.isInterior(OX + 7, OY + 3, OZ + 4));
        assertFalse(map.excludesWater(OX + 7, OY + 2, OZ + 2));
    }

    @Test void floodClassificationKeepsCompartmentAtWallHole() {
        boolean[][][] blocks = grid();
        hull(blocks, 3, true);
        blocks[7][2][2] = false;
        HullInteriorMap map = HullInteriorMap.computeFloodInterior((x, y, z) -> blocks[x - OX][y - OY][z - OZ],
                OX, OY, OZ, OX + 14, OY + 4, OZ + 8, 32, 6, 0);
        assertTrue(map.isInterior(OX + 7, OY + 2, OZ + 3));
        assertFalse(map.isInterior(OX + 7, OY + 2, OZ + 2));
    }

    @Test void steppedBowHasNoDiagonalSeaInletsOrFoamOnDeck() {
        // Four rays miss the corners of this diamond, but there is no open face.
        int ox=20481032, oz=20483080;
        var map=HullInteriorMap.computeStructural((x,y,z)-> {
            int distance=Math.abs(x-ox)+Math.abs(z-oz);
            return y==0 ? distance<=3 : y==1 && distance==3;
        },ox-4,0,oz-4,ox+4,2,oz+4,1,java.util.Map.of(),null);
        assertTrue(map.isInterior(ox,1,oz));
        assertTrue(map.excludesWater(ox+.5,1.92,oz+.5));
        assertFalse(map.excludesWater(ox+.5,2.03,oz+.5));
        assertFalse(map.isInterior(ox+3,1,oz+3));
        HullQuadClip clip=new HullQuadClip();
        clip.reset();
        double[][] crest={{ox,1.2,oz},{ox,1.4,oz+1},{ox+1,1.4,oz+1},{ox+1,1.2,oz}};
        for (var box:map.renderBoxes()) clip.subtract(crest,box);
        assertTrue(clip.isEmpty());
    }

    @Test void structuralRefreshPreservesAirAfterLargerBreach() {
        boolean[][][] blocks = grid();
        hull(blocks, 3, true);
        HullInteriorMap original = map(blocks, 32, 6, 0);
        for (int x = 3; x <= 11; x++) for (int y = 1; y <= 3; y++) blocks[x][y][2] = false;
        HullInteriorMap damaged = HullInteriorMap.computeStructural(
                (x, y, z) -> blocks[x - OX][y - OY][z - OZ], OX, OY, OZ,
                OX + 14, OY + 4, OZ + 8, 1, java.util.Map.of(), original);
        for (int x = 4; x <= 10; x++) for (int y = 1; y <= 3; y++) for (int z = 3; z <= 5; z++)
            assertTrue(damaged.isInterior(OX + x, OY + y, OZ + z));
        assertFalse(damaged.excludesWater(OX + 7, OY + 2, OZ + 2));
    }

    @Test void floodClassificationKeepsCellAboveFloorHole() {
        boolean[][][] blocks = grid();
        hull(blocks, 3, true);
        blocks[7][0][4] = false;
        HullInteriorMap map = HullInteriorMap.computeFloodInterior((x, y, z) -> blocks[x - OX][y - OY][z - OZ],
                OX, OY, OZ, OX + 14, OY + 4, OZ + 8, 32, 6, 0);
        assertTrue(map.isInterior(OX + 7, OY + 1, OZ + 4));
        assertFalse(map.isInterior(OX + 7, OY, OZ + 4));
    }

    @Test void fallingOntoDryDeckDoesNotSplashAboveTheRim() {
        boolean[][][] blocks = grid();
        hull(blocks, 3, true);
        HullInteriorMap map = map(blocks, 32, 6, 0);
        assertTrue(map.occludesSplash(OX + 7.5, OY + 12, OZ + 4.5));
        assertTrue(map.occludesSplash(OX + 7.5, OY + 1.1, OZ + 4.5));
        assertFalse(map.occludesSplash(OX + 7.5, OY - 0.1, OZ + 4.5));
        assertFalse(map.occludesSplash(OX + 2.5, OY + 12, OZ + 4.5));
        blocks[7][0][4] = false;
        assertTrue(map(blocks, 32, 6, 0).occludesSplash(OX + 7.5, OY + 12, OZ + 4.5));
    }

    @Test void visualMaskCoversTheDeckUnderAFixture() {
        boolean[][][] blocks = grid();
        hull(blocks, 3, true);
        blocks[7][1][4] = true;
        HullInteriorMap map = map(blocks, 32, 6, 0);
        double x = OX + 7, z = OZ + 4;
        // A sloping wave crosses the deck/fixture boundary within one render quad.
        double[][] wave = {{x, OY + 0.9, z}, {x, OY + 1.1, z + 1},
                {x + 1, OY + 1.2, z + 1}, {x + 1, OY + 0.8, z}};
        HullQuadClip clip = new HullQuadClip();
        clip.reset();
        for (var box : map.renderBoxes()) clip.subtract(wave, box);
        assertTrue(clip.isEmpty());
        assertFalse(map.isInterior((int) x, OY, (int) z));
        assertFalse(map.isInterior((int) x, OY + 1, (int) z));
        assertTrue(map.excludesWater((int) x, OY, (int) z));
        assertTrue(map.excludesWater((int) x, OY + 1, (int) z));
        assertFalse(map.excludesWater(OX + 2, OY + 1, OZ + 4));
    }

    @Test void floorHoleOpensOnlyTheConnectedCompartment() {
        boolean[][][] blocks = grid();
        hull(blocks, 3, true);
        for (int y = 1; y < 4; y++) for (int z = 2; z < 7; z++) blocks[7][y][z] = true;
        blocks[5][0][4] = false;
        HullInteriorMap map = map(blocks, 32, 6, 0);
        assertTrue(map.isInterior(OX + 5, OY + 2, OZ + 4));
        assertTrue(map.isInterior(OX + 9, OY + 2, OZ + 4));
    }

    @Test void hullWithoutFloorHasNoInterior() {
        boolean[][][] blocks = grid();
        hull(blocks, 3, false);
        assertEquals(0, map(blocks, 32, 6, 0).interiorCount());
    }

    @Test void flatPlankHasNoInterior() {
        boolean[][][] blocks = grid();
        for (int x = 3; x < 12; x++) for (int z = 2; z < 7; z++) blocks[x][0][z] = true;
        assertEquals(0, map(blocks, 32, 6, 0).interiorCount());
    }

    @Test void separatedRoomsAreBothInterior() {
        boolean[][][] blocks = grid();
        hull(blocks, 3, true);
        for (int y = 1; y < 4; y++) for (int z = 2; z < 7; z++) blocks[7][y][z] = true;
        HullInteriorMap map = map(blocks, 32, 6, 0);
        assertEquals(54, map.interiorCount());
        assertTrue(map.isInterior(OX + 5, OY + 2, OZ + 4));
        assertTrue(map.isInterior(OX + 9, OY + 2, OZ + 4));
    }

    @Test void raysRespectLengthAndBoxAndRequireSolidBelow() {
        boolean[][][] blocks = grid();
        hull(blocks, 3, true);
        assertFalse(map(blocks, 1, 6, 0).isInterior(OX + 7, OY + 2, OZ + 4));
        assertFalse(map(blocks, 32, 8, 0).isInterior(OX + 7, OY + 4, OZ + 4));
        HullInteriorMap noVersion = HullInteriorMap.compute((x, y, z) -> false, 0, 0, 0, 0, 0, 0, 32, 6);
        assertEquals(0L, noVersion.version);
        assertEquals(0, noVersion.interiorCount());
    }
}
