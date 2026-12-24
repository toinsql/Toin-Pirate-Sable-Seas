package com.toin.piratesableseas.hull;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HullPartialShapeTest {
    private static final int X = -12, Y = 10, Z = -6;

    private static int index(int x, int y, int z) { return (y * 5 + z) * 9 + x; }

    private static HullInteriorMap map(int x, int y, int z, HullInteriorMap.Box shape) {
        return HullInteriorMap.compute((bx, by, bz) -> {
            int lx = bx - X, ly = by - Y, lz = bz - Z;
            return ly == 0 || lx == 0 || lx == 8 || lz == 0 || lz == 4
                    || (lx == x && ly == y && lz == z);
        }, X, Y, Z, X + 8, Y + 3, Z + 4, 32, 6, 17,
                Map.of(index(x, y, z), List.of(shape)));
    }

    @Test void slabInsideAWallLeavesNoWetGroove() {
        var slab = new HullInteriorMap.Box(X, Y + 1, Z + 2, X + 1, Y + 1.5, Z + 3);
        HullInteriorMap map = map(0, 1, 2, slab);
        assertTrue(map.excludesWater(X + 0.5, Y + 1.25, Z + 2.5));
        assertTrue(map.excludesWater(X + 0.5, Y + 1.75, Z + 2.5));
        assertTrue(map.isInterior(X + 1, Y + 1, Z + 2));
        assertTrue(map.coversFullBox(X, Y + 1, Z + 2, X + 1, Y + 2, Z + 3));
        assertTrue(map.coversFullBox(X + 1, Y + 1, Z + 2, X + 2, Y + 2, Z + 3));
    }

    @Test void outsidePanelKeepsItsInsideAirDryWithoutMovingTheCrestContact() {
        var panel=map(0,1,2,new HullInteriorMap.Box(X,Y+1,Z+2,X+.125,Y+2,Z+3));
        assertTrue(panel.excludesWater(X+.88,Y+1.4,Z+2.4));
        assertFalse(panel.excludesWater(X-.1,Y+1.4,Z+2.4));
        assertTrue(panel.contactBoxes().contains(new HullInteriorMap.Box(X,Y+1,Z+2,X+.125,Y+2,Z+3)));
    }

    @Test void upperSlabAndVerticalPanelRespectTheirOffsets() {
        var upper = map(0, 1, 2, new HullInteriorMap.Box(X, Y + 1.5, Z + 2, X + 1, Y + 2, Z + 3));
        assertTrue(upper.excludesWater(X + 0.5, Y + 1.25, Z + 2.5));
        assertTrue(upper.excludesWater(X + 0.5, Y + 1.75, Z + 2.5));
        var panel = map(0, 1, 2, new HullInteriorMap.Box(X + 0.875, Y + 1, Z + 2, X + 1, Y + 2, Z + 3));
        assertFalse(panel.excludesWater(X + 0.5, Y + 1.5, Z + 2.5));
        assertTrue(panel.excludesWater(X + 0.9375, Y + 1.5, Z + 2.5));
    }

    @Test void airAboveAThinFloorBelongsToTheRoom() {
        var base = new HullInteriorMap.Box(X + 4, Y, Z + 2, X + 5, Y + 0.0625, Z + 3);
        var map = map(4, 0, 2, base);
        assertTrue(map.excludesWater(X + 4.5, Y + 0.03, Z + 2.5));
        assertTrue(map.excludesWater(X + 4.5, Y + 0.1, Z + 2.5));
        double[][] wave = {{X + 4, Y + 0.1, Z + 2}, {X + 4, Y + 0.1, Z + 3},
                {X + 5, Y + 0.1, Z + 3}, {X + 5, Y + 0.1, Z + 2}};
        var clip = new HullQuadClip();
        clip.reset();
        for (var box : map.renderBoxes()) clip.subtract(wave, box);
        assertTrue(clip.isEmpty());
    }

    @Test void crestUsesOnlyTheOccupiedStripAndBothStairTreads() {
        // Thin plate all the way down, without a full foundation underneath it.
        Map<Integer,List<HullInteriorMap.Box>> plates=new java.util.HashMap<>();
        for(int i=0;i<=3;i++) plates.put(index(0,i,2),List.of(
                new HullInteriorMap.Box(X+.875,Y+i,Z+2,X+1,Y+i+1,Z+3)));
        var panel=HullInteriorMap.compute((x,y,z)->y==Y || x==X || x==X+8 || z==Z || z==Z+4,
                X,Y,Z,X+8,Y+3,Z+4,32,6,1,plates).crestMask();
        assertFalse(panel.protects(X+.3,Y+4.1,Z+2.5));
        assertTrue(panel.protects(X+.94,Y+4.1,Z+2.5));
        var steps=HullInteriorMap.compute((x,y,z)->y==Y || x==X || x==X+8 || z==Z || z==Z+4,
                X,Y,Z,X+8,Y+3,Z+4,32,6,1,Map.of(index(0,3,2),List.of(
                    new HullInteriorMap.Box(X,Y+3,Z+2,X+1,Y+3.5,Z+3),
                    new HullInteriorMap.Box(X+.5,Y+3.5,Z+2,X+1,Y+4,Z+3)))).crestMask();
        assertTrue(steps.contactSurfaces().stream().anyMatch(s->s.y()==Y+3.5 && s.maxX()==X+.5));
        assertTrue(steps.contactSurfaces().stream().anyMatch(s->s.y()==Y+4 && s.minX()==X+.5));
    }

    @Test void fixturesInsideADryRoomKeepTheSurroundingAirDry() {
        var map = map(4, 1, 2, new HullInteriorMap.Box(X + 4, Y + 1, Z + 2, X + 5, Y + 1.0625, Z + 3));
        assertTrue(map.excludesWater(X + 4.5, Y + 1.5, Z + 2.5));
    }

    @Test void aFloorOfThinPlatesIsOneDryBox() {
        Map<Integer, List<HullInteriorMap.Box>> bases = new java.util.HashMap<>();
        for (int z = 1; z < 4; z++) for (int x = 1; x < 8; x++) {
            bases.put(index(x, 0, z), List.of(new HullInteriorMap.Box(
                    X + x, Y, Z + z, X + x + 1, Y + 0.0625, Z + z + 1)));
        }
        var map = HullInteriorMap.compute((x, y, z) -> y == Y || x == X || x == X + 8 || z == Z || z == Z + 4,
                X, Y, Z, X + 8, Y + 3, Z + 4, 32, 6, 1, bases);
        assertEquals(1, map.renderBoxes().size());
        assertTrue(map.excludesWater(X + 4.5, Y + 0.1, Z + 2.5));
    }

    @Test void gapBetweenTwoPlatesOfAWallStaysDry() {
        var lower = new HullInteriorMap.Box(X, Y + 1, Z + 2, X + 1, Y + 1.125, Z + 3);
        var upper = new HullInteriorMap.Box(X, Y + 1.875, Z + 2, X + 1, Y + 2, Z + 3);
        var map = HullInteriorMap.compute((x, y, z) -> y == Y || x == X || x == X + 8 || z == Z || z == Z + 4,
                X, Y, Z, X + 8, Y + 3, Z + 4, 32, 6, 1, Map.of(index(0, 1, 2), List.of(lower, upper)));
        assertTrue(map.excludesWater(X + 0.5, Y + 1.0625, Z + 2.5));
        assertTrue(map.excludesWater(X + 0.5, Y + 1.9375, Z + 2.5));
        assertTrue(map.excludesWater(X + 0.5, Y + 1.5, Z + 2.5));
    }

    private static HullInteriorMap hold(java.util.function.Function<int[], List<double[]>> shapes) {
        Map<Integer, List<HullInteriorMap.Box>> partial = new java.util.HashMap<>();
        for (int y = 0; y < 4; y++) for (int z = 0; z < 5; z++) for (int x = 0; x < 9; x++) {
            if (y > 0 && x > 0 && x < 8 && z > 0 && z < 4) continue;
            var parts = shapes.apply(new int[]{x, y, z});
            if (parts == null) continue;
            int bx = X + x, by = Y + y, bz = Z + z;
            partial.put(index(x, y, z), parts.stream().map(p -> new HullInteriorMap.Box(
                    bx + p[0], by + p[1], bz + p[2], bx + p[3], by + p[4], bz + p[5])).toList());
        }
        return HullInteriorMap.compute((x, y, z) -> y == Y || x == X || x == X + 8 || z == Z || z == Z + 4,
                X, Y, Z, X + 8, Y + 3, Z + 4, 32, 6, 1, partial);
    }

    @Test void hullsBuiltOnlyOfSlabsStayDryInside() {
        var bottom = hold(c -> List.of(new double[]{0, 0, 0, 1, .5, 1}));
        for (int y = 0; y < 3; y++) for (double h : new double[]{.25, .75}) {
            assertTrue(bottom.excludesWater(X + 4.5, Y + y + h, Z + 2.5));
            assertTrue(bottom.excludesWater(X + .5, Y + y + h, Z + 2.5));
        }
        // The rim ends at the real height of the last slab.
        assertTrue(bottom.excludesWater(X + .5, Y + 3.25, Z + 2.5));
        assertFalse(bottom.excludesWater(X + .5, Y + 3.75, Z + 2.5));
        var top = hold(c -> List.of(new double[]{0, .5, 0, 1, 1, 1}));
        assertFalse(top.excludesWater(X + 4.5, Y + .25, Z + 2.5)); // Under the keel.
        assertTrue(top.excludesWater(X + 4.5, Y + .75, Z + 2.5));
        assertTrue(top.excludesWater(X + 4.5, Y + 1.25, Z + 2.5));
    }

    @Test void stairsAndPanelsKeepOnlyTheirRoomSideDry() {
        // Floor of stairs: the notch opens to the room above.
        var stairs = hold(c -> c[1] > 0 ? null : List.of(new double[]{0, 0, 0, 1, .5, 1}, new double[]{0, .5, 0, .5, 1, 1}));
        assertTrue(stairs.excludesWater(X + 4.75, Y + .75, Z + 2.5));
        // Upside down: the notch opens to the sea.
        var inverted = hold(c -> c[1] > 0 ? null : List.of(new double[]{0, .5, 0, 1, 1, 1}, new double[]{0, 0, 0, .5, .5, 1}));
        assertFalse(inverted.excludesWater(X + 4.75, Y + .25, Z + 2.5));
        assertTrue(inverted.excludesWater(X + 4.25, Y + .25, Z + 2.5));
        var panel = hold(c -> c[0] == 0 && c[1] > 0 && c[2] > 0 && c[2] < 4 ? List.of(new double[]{.4, 0, 0, .6, 1, 1}) : null);
        assertFalse(panel.excludesWater(X + .2, Y + 1.5, Z + 2.5));
        assertTrue(panel.excludesWater(X + .8, Y + 1.5, Z + 2.5));
    }

    @Test void onlyRealGapsInTheSkinCountAsOpenings() {
        // Bottom and top slabs in turn leave a slot one block high all around the hull.
        var slots = hold(c -> List.of(c[1] % 2 == 0 ? new double[]{0, 0, 0, 1, .5, 1} : new double[]{0, .5, 0, 1, 1, 1}));
        assertTrue(slots.dryAir(X + .02, Y + 1, Z + 2.5));
        assertFalse(slots.dryAir(X + .02, Y + 1.75, Z + 2.5));
        assertFalse(slots.dryAir(X - .1, Y + 1, Z + 2.5));
        assertEquals(.7, slots.openingDepth(X + .02, Y + 1.2, Z + 2.5, 3), .1);
        // The sea can stand above the slot and still be visible through it.
        assertEquals(1.4, slots.openingDepth(X + .02, Y + 1.9, Z + 2.5, 3), .1);
        assertTrue(slots.openingDepth(X + .02, Y + .52, Z + 2.5, 3) > 0);
        var closed = hold(c -> null);
        assertEquals(0, closed.openingDepth(X + .02, Y + 1.9, Z + 2.5, 3));
    }

    @Test void theRemainingSurfaceKnowsWhereItWasCut() {
        double[][] sea = {{0, 0, 0}, {0, 0, 1}, {1, 0, 1}, {1, 0, 0}};
        var clip = new HullQuadClip();
        clip.reset();
        clip.subtract(sea, new HullInteriorMap.Box(.5, -1, 0, 2, 1, .5));
        assertTrue(clip.covers(.25, .25));
        assertTrue(clip.covers(.75, .75));
        assertFalse(clip.covers(.75, .25));
    }
}
