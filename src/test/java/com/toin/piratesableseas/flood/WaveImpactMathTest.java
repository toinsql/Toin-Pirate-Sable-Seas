package com.toin.piratesableseas.flood;

import com.toin.piratesableseas.hull.*;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.WaveOctave;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WaveImpactMathTest {
    @Test void splashPeaksEarlyAndShrinksThroughTheThirtiethTick() {
        assertEquals(0, WaveImpactMath.splashScale(0));
        assertEquals(1, WaveImpactMath.splashScale(0.3));
        double previous = 1;
        for (int tick = 7; tick < 30; tick++) {
            double scale = WaveImpactMath.splashScale(tick / 20.0);
            assertTrue(scale > 0 && scale < previous);
            previous = scale;
        }
        assertEquals(0, WaveImpactMath.splashScale(1.5));
    }
    @Test void headOnMotionAddsWhileFollowingAndTangentialMotionProduceLessSpray() {
        assertEquals(5, WaveImpactMath.closingSpeed(2 - (-3), 0, 0, 2, 0, 0));
        assertEquals(1, WaveImpactMath.closingSpeed(-2 - (-3), 0, 0, 2, 0, 0));
        assertEquals(0, WaveImpactMath.closingSpeed(-4 - (-3), 0, 0, 2, 0, 0));
        assertEquals(0, WaveImpactMath.closingSpeed(0, 1, 4, 2, 0, 0));
    }
    @Test void onlyTheHorizontalClosingComponentOfADirectStrikeCreatesSpray() {
        assertEquals(0, WaveImpactMath.impactSpeed(0.2, 4, 1, 0));
        assertEquals(0, WaveImpactMath.impactSpeed(1, 5, 1, 0));
        assertEquals(0, WaveImpactMath.impactSpeed(-3, 0, 1, 0));
        assertEquals(2, WaveImpactMath.impactSpeed(2, 1, 1, 0));
    }
    @Test void lateralOverflowLandsInsideAnOpenHullAndTapersAcrossPointTwoBlocks() {
        var rim = new HullCrestMask.Rim(0, 4, 3.5, -1, 0);
        assertEquals(new WaveImpactMath.Overflow(1, 3, 3, 1), WaveImpactMath.overflow(map(false), rim));
        assertNull(WaveImpactMath.overflow(map(true), new HullCrestMask.Rim(0, 5, 3.5, -1, 0)));
        assertEquals(0.2, WaveImpactMath.overflowHeight(3, 0));
        assertEquals(0.1, WaveImpactMath.overflowHeight(3, 0.1));
        assertEquals(0, WaveImpactMath.overflowHeight(3, 0.2));
        assertEquals(0.05, WaveImpactMath.overflowHeight(0.05, 0));
    }
    @Test void topOverflowKeepsFeedingThePoolUntilTheHeadEqualizes() {
        var hull = map(false);
        var lip = new HullCrestMask.Rim(0, 4, 3.5, -1, 0);
        var opening = WaveImpactMath.overflow(hull, lip);
        assertNotNull(opening);
        assertEquals(1, WaveImpactMath.receivingSurface(hull, solid(false), (x, y, z) -> 0, opening));
        assertEquals(2.5, WaveImpactMath.receivingSurface(hull, solid(false), (x, y, z) -> y == 2 ? 0.5 : 0, opening));
        assertEquals(1.5, WaveImpactMath.inflowHead(1.5, lip.y(), 1));
        assertEquals(0.5, WaveImpactMath.inflowHead(1.5, lip.y(), 5));
        assertEquals(0, WaveImpactMath.inflowHead(1.5, lip.y(), 5.5));
    }
    @Test void sourceFacingRimsMatchActualGerstnerCrestMotionInEveryQuadrant() {
        var previous = GerstnerOcean.getActiveOctaves();
        try {
            for (double angle : new double[]{0, 45, 90, 160, 225, 310}) {
                double dx = Math.cos(Math.toRadians(angle)), dz = Math.sin(Math.toRadians(angle));
                var octave = new WaveOctave(1, 20, dx, dz, 0);
                GerstnerOcean.setActiveOctaves(new WaveOctave[]{octave});
                double dt = 0.2, distance = octave.speed * GerstnerOcean.getConfig().speedScale() * dt;
                double crest = GerstnerOcean.sampleRest(0, 0, 0).displacedY();
                assertEquals(crest, GerstnerOcean.sampleRest(-dx * distance, -dz * distance, dt).displacedY(), 1e-8);
                assertTrue(WaveImpactMath.facesWave(dx, dz, dx, dz), "Missing source-facing spray at " + angle);
                assertFalse(WaveImpactMath.facesWave(-dx, -dz, dx, dz), "Receding side selected at " + angle);
                assertFalse(WaveImpactMath.facesWave(-dz, dx, dx, dz), "Parallel side selected at " + angle);
            }
        } finally { GerstnerOcean.setActiveOctaves(previous); }
    }
    @Test void sourceFacingSelectionUsesTheRotatedNormalAndIgnoresShipScale() {
        double[] normal = new double[3];
        for (double angle : new double[]{0, 0.7, 2.5, 4.8}) {
            HullTransformMath.localToWorld(-1, 0, 0, 0, 0, 0, 0, Math.sin(angle / 2), 0, Math.cos(angle / 2), normal);
            for (double scale : new double[]{0.05, 1, 12}) {
                assertTrue(WaveImpactMath.facesWave(normal[0] * scale, normal[2] * scale, normal[0], normal[2]));
                assertFalse(WaveImpactMath.facesWave(normal[0] * scale, normal[2] * scale, -normal[0], -normal[2]));
            }
        }
        assertFalse(WaveImpactMath.facesWave(0, 0, 1, 0));
    }
    private HullInteriorMap.SolidQuery solid(boolean roof) {
        return (x, y, z) -> x >= 0 && x <= 6 && z >= 0 && z <= 6
                && (y == 0 || (y >= 1 && y <= 3 && (x == 0 || x == 6 || z == 0 || z == 6)) || (roof && y == 4));
    }
    private HullInteriorMap map(boolean roof) {
        return HullInteriorMap.computeStructural(solid(roof), 0, 0, 0, 6, 5, 6, 0, java.util.Map.of(), null);
    }
    @Test void openHullReceivesOnlyTheSprayThatActuallyLandsInside() {
        var map = map(false);
        var rim = new HullCrestMask.Rim(0, 4, 3.5, -1, 0);
        var hit = WaveImpactMath.landing(map, solid(false), rim, 2);
        assertNotNull(hit);
        assertTrue(hit.interior());
        assertEquals(1, hit.y());
        assertTrue(hit.time() > 0.5 && hit.time() < 2);
        FloodGrid grid = new FloodGrid(map);
        float parcel = WaveImpactMath.volume(2, 0.3);
        assertEquals(parcel, grid.add(hit.x(), hit.y(), hit.z(), parcel), 0.000001f);
        grid.step(solid(false), (x, y, z) -> 10, 0.1, 0.3, false);
        assertEquals(parcel, grid.totalVolume(), 0.0001f); // No duplicate open-deck inflow.
    }
    @Test void sealedRoofReceivesSprayOutsideWithoutFloodingTheRoom() {
        var hit = WaveImpactMath.landing(map(true), solid(true), new HullCrestMask.Rim(0, 5, 3.5, -1, 0), 2);
        assertNotNull(hit);
        assertEquals(5, hit.y());
        assertFalse(hit.interior());
    }
    @Test void curtainRisesBrieflyThenFallsAndFadesWithoutAHeightJump() {
        assertTrue(WaveImpactMath.height(4, 2, 0.1) > 4);
        assertTrue(WaveImpactMath.height(4, 2, 1) < 4);
        assertEquals(0, WaveImpactMath.fade(0, 1));
        assertEquals(1, WaveImpactMath.fade(0.5, 1));
        assertEquals(0, WaveImpactMath.fade(1.2, 1), 0.000001f);
        assertEquals(0, WaveImpactMath.volume(2, 0));
        assertEquals(WaveImpactMath.volume(6, 0.3), WaveImpactMath.volume(100, 0.3));
    }
    @Test void crestMaskStartsAtTheLocalRimAndDoesNotSealAnApertureBelowIt() {
        var map = map(false);
        var crest = map.crestMask();
        assertSame(crest, map.crestMask());
        assertTrue(crest.protects(3.5, 5, 3.5));
        assertFalse(crest.protects(3.5, 3, 3.5));
        assertFalse(crest.protects(8, 5, 3.5));
        assertFalse(crest.rims().isEmpty());
        HullQuadClip clip = new HullQuadClip();
        double[][] quad = {{2, 6, 2}, {2, 6, 3}, {3, 6, 3}, {3, 6, 2}};
        clip.reset();
        for (var box : crest.boxes()) clip.subtract(quad, box);
        assertTrue(clip.isEmpty());
        quad[0][1] = quad[1][1] = quad[2][1] = quad[3][1] = 2;
        clip.reset();
        for (var box : crest.boxes()) clip.subtract(quad, box);
        assertTrue(clip.isFull());
    }
}
