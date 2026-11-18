package com.toin.piratesableseas.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RenderedOceanSurfaceTest {
    @Test void aCrestTouchingTheEndOfTheRimIsNotMissedByItsDryCentre() {
        RenderedOceanSurface surface = new RenderedOceanSurface();
        surface.set(0, new float[]{2, 4, 2, 4}, new boolean[]{true, true, true, true}, 0, 0, 1, 1, 2);
        double[] pose = {0, 0, 0, 0, 0, 0, 1, 1, 1, 1}, world = new double[3];
        for (int dx : new int[]{-1, 1}) {
            var rim = new com.toin.piratesableseas.hull.HullCrestMask.Rim(0.5, 3.1, 0.5, dx, 0);
            assertEquals(3, surface.localHeightAt(pose, rim.x() + dx * 0.04, rim.y(), rim.z(), world), 0.001);
            assertEquals(0.88, surface.rimHeadAt(pose, rim, world), 0.001);
        }
        surface.clear();
        assertEquals(0, surface.rimHeadAt(pose, new com.toin.piratesableseas.hull.HullCrestMask.Rim(0.5, 3.1, 0.5, 1, 0), world));
    }
    @Test void samplesActualTrianglesRatherThanBilinearOrAnalyticWave() {
        RenderedOceanSurface surface = new RenderedOceanSurface();
        surface.set(0, new float[]{2, 2, 2, 6}, new boolean[]{true, true, true, true}, 0, 0, 1, 1, 2);
        assertEquals(4, surface.heightAt(0.5, 0.5)); // Bilinear would give 3.
        assertEquals(3, surface.heightAt(0.25, 0.75));
        assertEquals(3, surface.heightAt(0.75, 0.25));
    }
    @Test void finalMorphHeightsAndFreshFramesAreReadWithoutRecomputingWaves() {
        RenderedOceanSurface surface = new RenderedOceanSurface();
        float[] heights = {2, 2, 2, 2};
        surface.set(0, heights, new boolean[]{true, true, true, true}, 0, 0, 1, 1, 2);
        assertEquals(2, surface.heightAt(0.5, 0.5));
        java.util.Arrays.fill(heights, 1.25f);
        assertEquals(1.25, surface.heightAt(0.5, 0.5));
        surface.clear();
        assertTrue(Double.isNaN(surface.heightAt(0.5, 0.5)));
    }
    @Test void selectsFinestDrawnRegionAndDoesNotInventWaterOverDryOrMissingMesh() {
        RenderedOceanSurface surface = new RenderedOceanSurface();
        surface.set(1, new float[]{5, 5, 5, 5}, new boolean[]{true, true, true, true}, 0, 0, 4, 1, 2);
        surface.set(0, new float[]{1, 1, 1, 1}, new boolean[4], 0, 0, 1, 1, 2);
        assertTrue(Double.isNaN(surface.heightAt(0.5, 0.5)));
        assertEquals(5, surface.heightAt(2, 2));
        assertTrue(Double.isNaN(surface.heightAt(6, 6)));
    }
    @Test void rolledShipSamplesTheMeshAlongItsOwnLocalColumn() {
        RenderedOceanSurface surface = new RenderedOceanSurface();
        surface.set(0, new float[]{2, 2, 2, 2}, new boolean[]{true, true, true, true}, -4, -4, 8, 1, 2);
        double angle = Math.toRadians(30);
        double[] pose = {0, 0, 0, 0, 0, Math.sin(angle / 2), Math.cos(angle / 2), 1, 1, 1};
        double[] world = new double[3];
        double y = surface.localHeightAt(pose, 2, 0, 0, world);
        assertEquals((2 - 2 * Math.sin(angle)) / Math.cos(angle), y, 0.00001);
        assertEquals(2, world[1], 0.001);
    }
    @Test void steepCrestDoesNotBlinkOutWhenFixedPointIterationFails() {
        RenderedOceanSurface surface = new RenderedOceanSurface();
        // y = 2*x + 2. Fixed-point iteration diverges for a 30-degree roll.
        surface.set(0, new float[]{-6, -6, 10, 10}, new boolean[]{true, true, true, true}, -4, -4, 8, 1, 2);
        double angle = Math.toRadians(30);
        double[] pose = {0, 0, 0, 0, 0, Math.sin(angle / 2), Math.cos(angle / 2), 1, 1, 1};
        double[] world = new double[3];
        double y = surface.localHeightAt(pose, 0, 0, 0, world);
        assertTrue(Double.isFinite(y));
        assertEquals(2 / (Math.cos(angle) + 2 * Math.sin(angle)), y, 0.001);
    }
}
