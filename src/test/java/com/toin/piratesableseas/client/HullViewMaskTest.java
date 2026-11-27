package com.toin.piratesableseas.client;

import com.toin.piratesableseas.hull.HullInteriorMap;
import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.hull.HullTransformMath;
import com.toin.piratesableseas.flood.WaveImpactMath;
import java.lang.reflect.Array;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HullViewMaskTest {
    @Test void visibleCrestMeetsTheHullWithClearanceButImpactStillReadsTheIncomingHeight() throws Exception {
        var ocean = new RenderedOceanSurface();
        ocean.set(2, new float[]{8, 8, 0, 0}, new boolean[]{true, true, true, true}, -4, -4, 16, 1, 2);
        var pose = identity();
        var hull = hulls(pose);
        ocean.contact.prepare(ocean, hull, 0, 10, 0, 32, 1);
        assertEquals(3.8, ocean.heightAt(-0.04, 3.5), 1e-5);
        assertTrue(ocean.contact.submerged().isEmpty(), "A crest on one side cannot release the hull cut");
        assertEquals(0, ocean.heightAt(12, 3.5));
        var rim = new com.toin.piratesableseas.hull.HullCrestMask.Rim(0, 4, 3.5, -1, 0);
        assertEquals(2.02, ocean.rimHeadAt(pose, rim, new double[3]), 1e-6);
        // The actual renderer must produce that contact height even between distant LOD vertices.
        var parent = new HullSurfaceMask();
        parent.sampleOcean(ocean.contact, hull, 0, 4, 0, 4, 6, 6, 4, 4);
        assertEquals(4, parent.subdivisions());
        var cell = new HullSurfaceMask();
        parent.sampleCell(0, 3, cell);
        assertEquals(3.8, cell.height(0, 0.5f), 1e-5);
        assertTrue(cell.isEmpty(), "The displaced solid wall still clips the ocean");
    }

    @Test void aCrestCoveringAnOpenHullKeepsTheOceanAndFoamAboveIt() throws Exception {
        var hull = hulls(identity());
        var ocean = new RenderedOceanSurface();
        ocean.set(0, new float[]{8, 8, 8, 8}, new boolean[]{true, true, true, true}, -4, -4, 16, 1, 2);
        ocean.contact.prepare(ocean, hull, 0, 10, 0, 32, 1);
        assertFalse(ocean.contact.submerged().isEmpty(), "Use the actual crest even when the still sea is low");
        assertEquals(8, ocean.heightAt(0.5, 3));
        var mask = new HullSurfaceMask();
        var submerged = hull.forOcean(ocean.contact.overflowCovers(), ocean.contact.submerged());
        mask.sampleOcean(ocean.contact, submerged, 0, 7, 2, 3, 8, 8, 8, 8);
        assertTrue(mask.isFull());
        mask.includeRaisedSurface(0.2);
        assertTrue(mask.isFull());
        // A marine window still relies on the ordinary finite hull mask.
        mask.sample(submerged, 2, 3, 2, 3, 2, 2, 2, 2);
        assertTrue(mask.isEmpty());
    }

    @Test void pitchedRimProducesOneContinuousContactPlaneAcrossLodBoundary() {
        var ocean = new RenderedOceanSurface();
        var wet = new boolean[]{true, true, true, true};
        ocean.set(1, new float[]{8, 8, 8, 8}, wet, 0, 0, 16, 1, 2);
        ocean.set(0, new float[]{8, 8, 8, 8}, wet, 0, 0, 4, 1, 2);
        ocean.contact.stamp(ocean, new double[]{2, 3, 2}, new double[]{7, 4, 2}, new double[]{2, 3, 3}, 1);
        for (double x = 2; x <= 7; x += 0.125)
            assertEquals(2.8 + (x - 2) * 0.2, ocean.heightAt(x, 2.4), 1e-5);
        double previous = ocean.heightAt(4, 3);
        for (double z = 3.125; z <= 7; z += 0.125) {
            double current = ocean.heightAt(4, z);
            assertTrue(current >= previous - 1e-5 && current <= 8);
            previous = current;
        }
        assertEquals(8, previous);
    }

    @Test void lowWavesAndFullySubmergedRoofsDoNotDeformTheMesh() throws Exception {
        var ocean = new RenderedOceanSurface();
        var wet = new boolean[]{true, true, true, true};
        var hull = hulls(identity(), true);
        ocean.set(0, new float[]{2, 2, 2, 2}, wet, 0, 0, 16, 1, 2);
        ocean.contact.prepare(ocean, hull, 0, 10, 0, 32, 1);
        assertEquals(2, ocean.heightAt(3, 3));
        assertFalse(ocean.contact.affects(0, 0, 16));
        ocean.set(0, new float[]{10, 10, 10, 10}, wet, 0, 0, 16, 1, 2);
        ocean.contact.prepare(ocean, hull, 0, 10, 0, 32, 9);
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

    @Test void lateralOverflowReplacesTheFullWidthOceanMeshOverTheRim() throws Exception {
        var hull = hulls(identity());
        var rim = new com.toin.piratesableseas.hull.HullCrestMask.Rim(0, 4, 3.5, -1, 0);
        var cover = HullWaveContact.overflowCover(rim, 1, 2048);
        var glancing = hull.withOverflowCovers(Collections.singletonMap(null, List.of(cover)));
        var mask = new HullSurfaceMask();
        // The normal hull cut alone keeps the whole block of ocean above the wall.
        mask.sample(hull, 0.21, 0.99, 3.01, 3.99, 4.2f, 4.2f, 4.2f, 4.2f);
        assertTrue(mask.isFull());
        mask.sample(glancing, 0.21, 0.99, 3.01, 3.99, 4.2f, 4.2f, 4.2f, 4.2f);
        assertTrue(mask.isEmpty());
        mask.sample(glancing, 0.005, 0.055, 3.01, 3.99, 4.2f, 4.2f, 4.2f, 4.2f);
        assertTrue(mask.isFull(), "Preserve the real ocean up to its join with the rail");
        mask.sample(glancing, -0.4, 1.4, 3.01, 3.99, 4.2f, 4.2f, 4.2f, 4.2f);
        mask.includeRaisedSurface(0.03);
        assertFalse(mask.isEmpty());
        assertFalse(mask.isFull());
        for (int p = 0; p < mask.clip().polygonCount(); p++)
            for (int i = 0; i < mask.clip().vertexCount(p); i++)
                assertTrue(-0.4 + 1.8 * mask.clip().u(p, i) <= HullWaveContact.OUTER_LEDGE + 1e-6,
                        "Exterior water and foam stay connected to the rail transition");
    }

    @Test void overflowStartsAtTheInnerLipOfTheWallAndUsesTheIncomingCrest() {
        var rim = new com.toin.piratesableseas.hull.HullCrestMask.Rim(8, 4, 4.5, 1, 0);
        var contact = new HullWaveContact.Contact(0, 0.5, 0.2, 0, new WaveImpactMath.Overflow(5, 3, 4, 2), true);
        double lip = contact.overflow().lipDistance();
        assertEquals(6, rim.inwardX(lip));
        assertEquals(5.8, rim.inwardX(lip + WaveImpactMath.RIM_OVERFLOW), 1e-9);
        assertEquals(4.5, rim.inwardZ(lip + WaveImpactMath.RIM_OVERFLOW));
        assertEquals(0.25, contact.headAt(0.25));
        assertEquals(0.35, contact.headAt(0.75), 1e-9);
        assertEquals(0, WaveSprayMath.overflowAcross(0));
        assertEquals(0.175, WaveSprayMath.overflowAcross(0.5), 1e-9);
        assertEquals(0.2, WaveSprayMath.overflowAcross(1), 1e-9);
        assertEquals(0.2, WaveSprayMath.overflowElevation(3, 0), 1e-9);
        assertEquals(-0.035, WaveSprayMath.overflowElevation(3, 1), 1e-9);
    }

    @Test void coarseOceanQuadSubdividesWhenContactOnlyTouchesItsFarChunk() {
        var ocean = new RenderedOceanSurface();
        float[] heights = new float[16];
        boolean[] wet = new boolean[16];
        java.util.Arrays.fill(heights, 8);
        java.util.Arrays.fill(wet, true);
        ocean.set(2, heights, wet, 0, 0, 16, 3, 4);
        ocean.contact.stamp(ocean, new double[]{25, 4, 7}, new double[]{27, 4, 7}, new double[]{25, 4, 8}, 1);
        assertFalse(ocean.contact.affects(0, 0, 16));
        assertTrue(ocean.contact.affects(0, 0, 32));
        assertTrue(ocean.contact.affects(14, 0, 16));
    }

    @Test void railJoinStartsAtOceanHeightAndDescendsToSolidAndRunoffPhaseWraps() {
        assertEquals(1, WaveSprayMath.railJoinHeight(1));
        assertEquals(0.75, WaveSprayMath.railJoinHeight(2));
        assertEquals(0, WaveSprayMath.railJoinHeight(3));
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
    @Test void openCompartmentsExcludeHighCrestsWhileTheirExteriorKeepsWater() throws Exception {
        var hulls = hulls(identity());
        var mask = new HullSurfaceMask();
        mask.sample(hulls, 2, 3, 2, 3, 6, 6, 6, 6);
        assertTrue(mask.isEmpty());
        mask.includeRaisedSurface(0.03);
        assertTrue(mask.isEmpty());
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
                world(pose, x, 6, 3.5, point);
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
                HullInteriorMap.class, HullInteriorMap.class, String.class, double[].class);
        factory.setAccessible(true);
        Object candidate = factory.invoke(null, null, map, map, "test", pose);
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
