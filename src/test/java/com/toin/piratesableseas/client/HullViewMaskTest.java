package com.toin.piratesableseas.client;

import com.toin.piratesableseas.hull.HullInteriorMap;
import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.hull.HullTransformMath;
import com.toin.piratesableseas.flood.WaveImpactMath;
import java.lang.reflect.Array;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HullViewMaskTest {
    @Test void parallelContactMatchesSerialAtEveryQuarterAndBetweenSamples() throws Exception {
        var hull = hulls(identity());
        var serial = new RenderedOceanSurface();
        var parallel = new RenderedOceanSurface();
        for (var surface : List.of(serial, parallel))
            surface.set(0, new float[]{8, 8, 0, 0}, new boolean[]{true, true, true, true}, -4, -4, 16, 1, 2);
        double rest = 3;
        serial.contact.prepare(serial, hull, 0, 10, 0, 32, rest);
        Thread caller = Thread.currentThread();
        boolean[] finished = {false};
        parallel.contact.prepare(parallel, hull, 0, 10, 0, 32, null, 0, 0, rest, () -> {
            assertSame(caller, Thread.currentThread());
            finished[0] = true;
        });
        assertTrue(finished[0]);
        assertTrue(parallel.contact.at(0, 3.5) < 0);
        assertTrue(hull.mayClip(-1, 1, 2, 4));
        assertFalse(hull.mayClip(1000, 1001, 1000, 1001));
        assertEquals(serial.contact.submerged(), parallel.contact.submerged());
        for (int i = -16; i <= 64; i++) for (int j = -16; j <= 64; j++)
            assertEquals(serial.heightAt(i / 8.0, j / 8.0), parallel.heightAt(i / 8.0, j / 8.0));
    }

    @Test void skippingCalmTilesLeavesTheSameContact() throws Exception {
        int bent = 0;
        for (int round = 0; round < 60; round++) {
            var random = new java.util.Random(round);
            double pitch = (random.nextDouble() - .5) * .5, turn = random.nextDouble() * 6;
            // The same small tilt about a level axis after any heading.
            var q = new org.joml.Quaterniond().rotateY(turn).rotateX(pitch);
            var hull = hulls(new double[]{0, 0, 0, q.x, q.y, q.z, q.w, 1, 1, 1});
            var sparse = new RenderedOceanSurface();
            var full = new RenderedOceanSurface();
            full.contact.whole = true;
            float[] heights = new float[33 * 33];
            boolean[] wet = new boolean[heights.length];
            double phase = random.nextDouble() * 6, lift = 2 + random.nextDouble() * 3;
            for (int i = 0; i < heights.length; i++) {
                heights[i] = (float) (lift + 1.6 * Math.sin(phase + i / 33 * .55 + i % 33 * .3));
                wet[i] = true;
            }
            for (var surface : List.of(sparse, full)) {
                surface.set(0, heights, wet, -16, -16, 1, 32, 33);
                surface.contact.prepare(surface, hull, 0, 10, 0, 32, 3);
            }
            for (int i = -80; i <= 80; i++) for (int j = -80; j <= 80; j++) {
                float expected = full.contact.at(i / 8.0, j / 8.0);
                assertEquals(expected, sparse.contact.at(i / 8.0, j / 8.0), "round " + round + " at " + i + " " + j);
                if (expected != 0) bent++;
            }
        }
        assertTrue(bent > 1000, "The waves have to reach some decks: " + bent);
    }

    @Test void contactDistanceMatchesFloatHypotNearRoundingBoundaries() {
        for (float edge : new float[]{0.1f, 0.65f, 1.0f, 1.7f, Float.MIN_NORMAL, Float.MAX_VALUE}) {
            double midpoint = ((double) edge + Math.nextDown(edge)) / 2;
            double z = midpoint * 0.25;
            double x = Math.sqrt(midpoint * midpoint - z * z);
            for (double adjacent : new double[]{Math.nextDown(x), x, Math.nextUp(x)}) {
                assertEquals((float) Math.hypot(adjacent, z), HullWaveContact.contactDistance(adjacent, z));
            }
        }
        assertEquals(0.0f, HullWaveContact.contactDistance(0.0, -0.0));
        assertEquals(Float.POSITIVE_INFINITY, HullWaveContact.contactDistance(Double.MAX_VALUE, 1));
    }

    @Test void visibleCrestMeetsTheHullWithClearanceButImpactStillReadsTheIncomingHeight() throws Exception {
        var ocean = new RenderedOceanSurface();
        ocean.set(2, new float[]{8, 8, 0, 0}, new boolean[]{true, true, true, true}, -4, -4, 16, 1, 2);
        var pose = identity();
        var hull = hulls(pose);
        ocean.contact.prepare(ocean, hull, 0, 10, 0, 32, 3);
        double contactY = 4 - HullWaveContact.CLEARANCE;
        assertEquals(contactY, ocean.heightAt(-0.04, 3.5), 1e-5);
        assertTrue(ocean.contact.submerged().isEmpty(), "A crest on one side cannot release the hull cut");
        assertEquals(0, ocean.heightAt(12, 3.5));
        var rim = new com.toin.piratesableseas.hull.HullCrestMask.Rim(0, 4, 3.5, -1, 0);
        assertEquals(2.02, ocean.rimHeadAt(pose, rim, new double[3]), 1e-6);
        // The actual renderer must produce that contact height even between distant LOD vertices.
        var parent = new HullSurfaceMask();
        parent.sampleOcean(ocean.contact, hull, -1, 3, 0, 4, 6.5f, 6.5f, 4.5f, 4.5f);
        assertEquals(4, parent.subdivisions());
        var cell = new HullSurfaceMask();
        int steps = HullWaveContact.STEPS;
        assertEquals(steps, parent.cellSubdivisions(0, 3));
        assertEquals(steps, parent.cellSubdivisions(1, 3));
        parent.sampleCell(0, 3, steps - 1, 0, steps, cell);
        assertEquals(contactY, cell.height(1, 0.5f), 1e-5);
        assertTrue(cell.isFull(), "The original wave reaches the outside face of the wall");
        parent.sampleCell(1, 3, 0, 0, steps, cell);
        assertEquals(contactY, cell.height(0, 0.5f), 1e-5);
        assertTrue(cell.isEmpty(), "The displaced solid wall still clips the ocean");
    }

    @Test void aCrestCoveringAnOpenHullKeepsTheOceanAndFoamAboveIt() throws Exception {
        var hull = hulls(identity());
        var ocean = new RenderedOceanSurface();
        ocean.set(0, new float[]{8, 8, 8, 8}, new boolean[]{true, true, true, true}, -4, -4, 16, 1, 2);
        ocean.contact.prepare(ocean, hull, 0, 10, 0, 32, 7);
        assertFalse(ocean.contact.submerged().isEmpty(), "Both the still sea and the crest cover the hull");
        assertEquals(8, ocean.heightAt(0.5, 3));
        var mask = new HullSurfaceMask();
        mask.sampleOcean(ocean.contact, hull, 0, 7, 2, 3, 8, 8, 8, 8);
        assertTrue(mask.isFull());
        mask.includeRaisedSurface(0.2);
        assertTrue(mask.isFull());
        // A marine window still relies on the ordinary finite hull mask.
        mask.sample(hull, 2, 3, 2, 3, 2, 2, 2, 2);
        assertTrue(mask.isEmpty());
    }

    @Test void crestSpanningFloatingHullStillFeedsRunoffAndClipsInterior() throws Exception {
        var ocean = new RenderedOceanSurface();
        ocean.set(0, new float[]{8, 8, 8, 8}, new boolean[]{true, true, true, true}, -4, -4, 16, 1, 2);
        var hull = hulls(identity());
        ocean.contact.prepare(ocean, hull, 0, 10, 0, 32, 3);
        assertTrue(ocean.contact.submerged().isEmpty());
        assertEquals(8, ocean.rawHeightAt(0, 3));
        assertEquals(3.8, ocean.heightAt(3, 3), 1e-5);
        var mask = new HullSurfaceMask();
        mask.sample(hull, 2, 3, 2, 3, 3.8f, 3.8f, 3.8f, 3.8f);
        assertTrue(mask.isEmpty());
    }

    @Test void clearingTheWholeHullRestoresTheCrestWithoutAHeightStep() throws Exception {
        var hull = hulls(identity());
        var ocean = new RenderedOceanSurface();
        double previous = 3.8;
        for (int i = 0; i <= 80; i++) {
            double seaLevel = 3.6 + i * 0.01;
            ocean.clear();
            ocean.set(0, new float[]{4.4f, 4.4f, 4.4f, 4.4f}, new boolean[]{true, true, true, true}, -4, -4, 16, 1, 2);
            ocean.contact.prepare(ocean, hull, 0, 9, 0, 32, seaLevel);
            assertEquals(seaLevel <= 4, ocean.contact.submerged().isEmpty(), "A covered hull is submerged before the cap has eased away");
            double rendered = ocean.heightAt(0, 2);
            assertTrue(Math.abs(rendered - previous) < 0.06, "Continuous contact at sea level " + seaLevel);
            previous = rendered;
        }
        assertEquals(4.4, previous, 1e-5);
    }

    @Test void pitchedRimProducesOneContinuousContactPlaneAcrossLodBoundary() {
        var ocean = new RenderedOceanSurface();
        var wet = new boolean[]{true, true, true, true};
        ocean.set(1, new float[]{8, 8, 8, 8}, wet, 0, 0, 16, 1, 2);
        ocean.set(0, new float[]{8, 8, 8, 8}, wet, 0, 0, 4, 1, 2);
        ocean.contact.stamp(ocean, new double[]{2, 3, 2}, new double[]{7, 4, 2}, new double[]{2, 3, 3}, 0.2, 1);
        for (double x = 2; x <= 7; x += 0.125)
            assertEquals(3 - 0.2 * Math.hypot(1, 0.2) + (x - 2) * 0.2, ocean.heightAt(x, 2.4), 1e-5);
        double previous = ocean.heightAt(4, 3);
        for (double z = 3.125; z <= 7; z += 0.125) {
            double current = ocean.heightAt(4, z);
            assertTrue(current >= previous - 1e-5 && current <= 8);
            previous = current;
        }
        assertEquals(8, previous);
    }

    @Test void aLowDeckCannotPullExteriorWaterDownAcrossAHigherHullWall() {
        for (boolean lowFirst : new boolean[]{false, true}) {
            var ocean = new RenderedOceanSurface();
            ocean.set(0, new float[]{5, 5, 5, 5}, new boolean[]{true, true, true, true}, -4, -4, 16, 1, 2);
            double[] deck = {1, 3, 2}, deckX = {4, 3, 2}, deckZ = {1, 3, 6};
            double[] wall = {0, 6, 2}, wallX = {1, 6, 2}, wallZ = {0, 6, 6};
            if (lowFirst) ocean.contact.stamp(ocean, deck, deckX, deckZ, 0.2, 1);
            ocean.contact.stamp(ocean, wall, wallX, wallZ, 0.2, 1);
            if (!lowFirst) ocean.contact.stamp(ocean, deck, deckX, deckZ, 0.2, 1);
            assertEquals(5, ocean.heightAt(-0.25, 4), 1e-6, "The sea outside the wall is below its top");
            assertEquals(5, ocean.heightAt(0.75, 4), 1e-6, "The lower deck must not override the wall");
            assertEquals(2.8, ocean.heightAt(1.5, 4), 1e-6, "The exposed lower deck still clips an overtopping crest");
            assertEquals(5, ocean.rawHeightAt(1.5, 4));
        }
    }

    @Test void contactTilesInterpolateAcrossBoundariesAndClearOverflow() {
        var ocean = new RenderedOceanSurface();
        var wet = new boolean[]{true, true, true, true};
        var heights = new float[]{8, 8, 8, 8};
        ocean.set(2, heights, wet, -64, -64, 128, 1, 2);

        // A 128-block square fills more than the 512 reusable contact tiles.
        ocean.contact.stamp(ocean, new double[]{-64, 3, -64}, new double[]{64, 3, -64},
                new double[]{-64, 3, 64}, 0.2, 1);
        assertEquals(2.8, ocean.heightAt(-0.125, -4.125), 1e-6);
        assertEquals(2.8, ocean.heightAt(63.875, 63.875), 1e-6);
        assertEquals(8.0, ocean.rawHeightAt(63.875, 63.875));

        ocean.clear();
        ocean.set(2, heights, wet, -64, -64, 128, 1, 2);
        ocean.contact.stamp(ocean, new double[]{0, 5, 0}, new double[]{2, 5, 0},
                new double[]{0, 5, 2}, 0.2, 1);
        assertEquals(4.8, ocean.heightAt(1, 1), 1e-6);
        assertEquals(8.0, ocean.heightAt(-0.125, -4.125));
        assertEquals(8.0, ocean.heightAt(63.875, 63.875));
    }

    @Test void aSubmergedLedgeCannotExcavateTheSeaBesideAnExposedWall() {
        var ocean = new RenderedOceanSurface();
        var wet = new boolean[]{true, true, true, true};
        for (float height : new float[]{5, 8}) {
            ocean.clear();
            ocean.set(0, new float[]{height, height, height, height}, wet, -4, -4, 16, 1, 2);
            ocean.contact.stamp(ocean, new double[]{0, 1, 2}, new double[]{3, 1, 2},
                    new double[]{0, 1, 6}, 0.2, 1, 1.7, 5);
            ocean.contact.stamp(ocean, new double[]{3, 6, 2}, new double[]{5, 6, 2},
                    new double[]{3, 6, 6}, 0.2, 1, 1.7, 5);
            assertEquals(height, ocean.heightAt(-0.25, 4), 1e-6, "No trench outside the submerged ledge");
            assertEquals(height, ocean.heightAt(1, 4), 1e-6, "Water stays above a submerged ledge");
            assertEquals(height == 5 ? height : 5.8, ocean.heightAt(4, 4), 1e-6);
        }
    }

    @Test void tiltedHullClipsTheCrestWhileOpenSeaKeepsItsHeight() throws Exception {
        var ocean = new RenderedOceanSurface();
        var wet = new boolean[]{true, true, true, true};
        for (double angle : new double[]{0, Math.toRadians(10), Math.toRadians(25), Math.toRadians(65)}) {
            ocean.clear();
            ocean.set(0, new float[]{8, 8, -4, -4}, wet, -4, -4, 16, 1, 2);
            var pose = identity();
            pose[3] = Math.sin(angle / 2);
            pose[6] = Math.cos(angle / 2);
            ocean.contact.prepare(ocean, hulls(pose), 0, 9, 0, 32, -8);
            assertTrue(ocean.contact.submerged().isEmpty());
            double[] point = new double[3];
            world(pose, 1, 4, 3, point);
            float h = (float) ocean.heightAt(1, point[2]);
            assertTrue(h < point[1]);
            var mask = new HullSurfaceMask();
            mask.sample(hulls(pose), 1, 1.01, point[2], point[2] + 0.01, h, h, h, h);
            assertTrue(mask.isEmpty(), "Ocean below the tilted rim must be occluded");
            float outside = (float) ocean.heightAt(-0.125, point[2]);
            assertEquals(ocean.heightAt(1e-5, point[2]), ocean.heightAt(-1e-5, point[2]), 1e-3,
                    "The two slopes must meet continuously at the outer face");
            mask.sample(hulls(pose), -0.13, -0.12, point[2], point[2] + 0.01, outside, outside, outside, outside);
            assertTrue(mask.isFull(), "The exterior strip touching the hull must stay visible");
            assertEquals(ocean.rawHeightAt(-3, 3), ocean.heightAt(-3, 3));
        }
    }

    @Test void wavesJustBelowTheRoofDoNotDigATroughAndShallowOvertoppingStaysLocal() throws Exception {
        var ocean = new RenderedOceanSurface();
        var hull = hulls(identity());
        var wet = new boolean[]{true, true, true, true};
        for (float height : new float[]{3.9f, 4.05f, 8f}) {
            ocean.clear();
            ocean.set(0, new float[]{height, height, height, height}, wet, -4, -4, 16, 1, 2);
            ocean.contact.prepare(ocean, hull, 0, 10, 0, 32, 4);
            if (height < 6) assertEquals(height, ocean.heightAt(-0.75, 3), 1e-6);
            assertEquals(height > 4, ocean.contact.affects(0, 3, 1));
            if (height > 4) assertTrue(ocean.heightAt(0, 3) < 4);
        }
    }

    @Test void lowWavesAndFullySubmergedRoofsDoNotDeformTheMesh() throws Exception {
        var ocean = new RenderedOceanSurface();
        var wet = new boolean[]{true, true, true, true};
        var hull = hulls(identity(), true);
        ocean.set(0, new float[]{2, 2, 2, 2}, wet, 0, 0, 16, 1, 2);
        ocean.contact.prepare(ocean, hull, 0, 10, 0, 32, 8);
        assertEquals(2, ocean.heightAt(3, 3));
        assertFalse(ocean.contact.affects(0, 0, 16));
        ocean.set(0, new float[]{10, 10, 10, 10}, wet, 0, 0, 16, 1, 2);
        ocean.contact.prepare(ocean, hull, 0, 10, 0, 32, 8);
        assertEquals(10, ocean.heightAt(3, 3));
        assertFalse(ocean.contact.affects(0, 0, 16));
    }

    @Test void ordinaryExteriorWaterInFrontOfAWallMustNeverBeErased() throws Exception {
        var mask = new HullSurfaceMask();
        mask.sample(hulls(identity()), -1.15, -1.10, 3.49, 3.51, 6, 6, 6, 6);
        assertTrue(mask.isFull(), "Camera projection must not erase ocean outside the physical hull");
        mask.includeRaisedSurface(0.03);
        assertTrue(mask.isFull());
    }

    @Test void contactMeshUsesTheActualFootprintOfAPartialRailBlock() {
        int index = (3 * 7 + 3) * 7;
        var pane = new HullInteriorMap.Box(0.375, 3, 3, 0.625, 4, 4);
        var map = HullInteriorMap.computeStructural((x, y, z) -> x >= 0 && x <= 6 && z >= 0 && z <= 6
                        && (y == 0 || (y >= 1 && y <= 3 && (x == 0 || x == 6 || z == 0 || z == 6))),
                0, 0, 0, 6, 5, 6, 0, Map.of(index, List.of(pane)), null);
        var supports = map.crestMask().contactSurfaces().stream()
                .filter(s -> s.minX() < 1 && s.y() == 4 && s.minZ() < 3.5 && s.maxZ() > 3.5).toList();
        assertEquals(List.of(new com.toin.piratesableseas.hull.HullCrestMask.ContactSurface(0.375, 0.625, 4, 3, 4, 1)), supports);
    }

    @Test void overflowStartsAtTheInnerLipOfTheWallAndUsesTheIncomingCrest() {
        var rim = new com.toin.piratesableseas.hull.HullCrestMask.Rim(8, 4, 4.5, 1, 0);
        double lip = new WaveImpactMath.Overflow(5, 3, 4, 2).lipDistance();
        assertEquals(6, rim.inwardX(lip));
        assertEquals(5.8, rim.inwardX(lip + WaveImpactMath.RIM_OVERFLOW), 1e-9);
        assertEquals(4.5, rim.inwardZ(lip + WaveImpactMath.RIM_OVERFLOW));
        assertEquals(0, WaveSprayMath.overflowAcross(0));
        assertEquals(0.175, WaveSprayMath.overflowAcross(0.5), 1e-9);
        assertEquals(0.2, WaveSprayMath.overflowAcross(1), 1e-9);
        for (int i = 0; i <= 32; i++) {
            double t = i / 32.0;
            assertTrue(WaveSprayMath.runoffHalfWidth(0.43, t) + WaveSprayMath.overflowAcross(t) <= 0.5 + 1e-9,
                    "Perpendicular runoff sheets must fit without crossing the adjacent corner");
        }
    }

    @Test void coarseOceanQuadSubdividesWhenContactOnlyTouchesItsFarChunk() {
        var ocean = new RenderedOceanSurface();
        float[] heights = new float[16];
        boolean[] wet = new boolean[16];
        java.util.Arrays.fill(heights, 8);
        java.util.Arrays.fill(wet, true);
        ocean.set(2, heights, wet, 0, 0, 16, 3, 4);
        ocean.contact.stamp(ocean, new double[]{25, 4, 7}, new double[]{27, 4, 7}, new double[]{25, 4, 8}, 0.2, 1);
        assertFalse(ocean.contact.affects(0, 0, 16));
        assertTrue(ocean.contact.affects(0, 0, 32));
        assertTrue(ocean.contact.affects(14, 0, 16));
    }

    @Test void runoffPhaseWraps() {
        assertEquals(0.25, WaveSprayMath.runoffPhase(100_000 / 1.35 + 0.25 / 1.35), 1e-9);
        assertEquals(0.01, WaveSprayMath.runoffPhase(100_001.01 / 1.35), 1e-9);
    }
    @Test void aClosedRoofDoesNotProjectAHoleIntoTheOceanAboveIt() throws Exception {
        var mask = new HullSurfaceMask();
        mask.sample(hulls(identity(), true), 2.5, 3, 2.5, 3, 6, 6, 6, 6);
        assertTrue(mask.isFull(), "A roof already protects the interior; it must not cast an ocean cut");
        mask.includeRaisedSurface(0.03);
        assertTrue(mask.isFull());
        mask.sample(hulls(identity(), true), 2, 3, 2, 3, 2, 2, 2, 2);
        assertTrue(mask.isEmpty(), "Normal finite occlusion remains inside the closed room");
    }
    @Test void aPartiallyCoveredShipFoldsTheCrestIntoItsFiniteCompartmentMask() throws Exception {
        var hulls = hulls(identity());
        var ocean = new RenderedOceanSurface();
        ocean.set(0, new float[]{8, 8, 0, 0}, new boolean[]{true, true, true, true}, -2, -2, 10, 1, 2);
        ocean.contact.prepare(ocean, hulls, 0, 10, 0, 32, 3);
        var mask = new HullSurfaceMask();
        float inside = (float) ocean.heightAt(2, 3);
        assertEquals(3.8, inside, 1e-5);
        mask.sample(hulls, 2, 2.01, 3, 3.01, inside, inside, inside, inside);
        assertTrue(mask.isEmpty(), "The adapted wave is clipped inside the filled hull volume");
        mask.sample(hulls, 2, 3, 2, 3, 6, 6, 6, 6);
        assertTrue(mask.isFull(), "No unbounded footprint cut above the deck");
        mask.sample(hulls, -1, -0.5, 2, 3, 6, 6, 6, 6);
        assertTrue(mask.isFull());
        mask.sample(hulls, 2, 3, 2, 3, 2, 2, 2, 2);
        assertTrue(mask.isEmpty());
    }
    @Test void rotatedAndDistantShipsClipOnlyTheirPhysicalInterior() throws Exception {
        for (double offset : new double[]{0, 29_999_000}) for (double yaw : new double[]{0, 0.7}) {
            double[] pose = {offset, 60, offset, 0, Math.sin(yaw / 2), 0, Math.cos(yaw / 2), 1, 1, 1};
            var hulls = hulls(pose);
            var mask = new HullSurfaceMask();
            double[] point = new double[3];
            for (double x : new double[]{-1, 3.5}) {
                world(pose, x, 2, 3.5, point);
                mask.sample(hulls, point[0] - 0.01, point[0] + 0.01, point[2] - 0.01, point[2] + 0.01,
                        (float) point[1], (float) point[1], (float) point[1], (float) point[1]);
                assertEquals(x < 0, mask.isFull());
                assertEquals(x > 0, mask.isEmpty());
            }
        }
    }
    private static double[] identity() { return new double[]{0, 0, 0, 0, 0, 0, 1, 1, 1, 1}; }
    private static HullInteriorQuery.RenderHulls hulls(double[] pose) throws Exception { return hulls(pose, false); }
    private static HullInteriorQuery.RenderHulls hulls(double[] pose, boolean roof) throws Exception {
        var map = HullInteriorMap.computeStructural((x, y, z) -> x >= 0 && x <= 6 && z >= 0 && z <= 6
                && (y == 0 || (roof && y == 4) || (y >= 1 && y <= 3 && (x == 0 || x == 6 || z == 0 || z == 6))),
                0, 0, 0, 6, 5, 6, 0, Map.of(), null);
        var factory = HullInteriorQuery.class.getDeclaredMethod("candidate", Object.class,
                HullInteriorMap.class, String.class, double[].class);
        factory.setAccessible(true);
        Object candidate = factory.invoke(null, null, map, "test", pose);
        Object candidates = Array.newInstance(factory.getReturnType(), 1);
        Array.set(candidates, 0, candidate);
        var constructor = HullInteriorQuery.RenderHulls.class.getDeclaredConstructor(candidates.getClass());
        constructor.setAccessible(true);
        return constructor.newInstance(candidates);
    }
    private static void world(double[] p, double x, double y, double z, double[] out) {
        HullTransformMath.localToWorld(x, y, z, p[0], p[1], p[2], p[3], p[4], p[5], p[6], out);
    }
}
