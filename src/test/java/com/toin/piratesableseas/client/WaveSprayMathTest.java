package com.toin.piratesableseas.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WaveSprayMathTest {
    @Test void everyCropStaysInsideTheMaterialAndUsesOnlyASmallPart() {
        for (int variant = 0; variant < 16; variant++) {
            assertTrue(WaveSprayMath.cropSpan(variant) < 0.35);
            for (int axis = 0; axis < 2; axis++) {
                double start = WaveSprayMath.cropStart(variant, axis);
                assertTrue(start >= 0 && start + WaveSprayMath.cropSpan(variant) <= 1);
            }
            for (int i = 0; i <= 100; i++) {
                double t = i / 100.0;
                assertEquals(0, WaveSprayMath.feather(0, t, variant));
                assertEquals(0, WaveSprayMath.feather(1, t, variant));
                assertEquals(0, WaveSprayMath.feather(t, 0, variant));
                assertEquals(0, WaveSprayMath.feather(t, 1, variant));
            }
            assertEquals(1, WaveSprayMath.feather(0.5, 0.5, variant));
            assertTrue(WaveSprayMath.atlasU(variant, 0) > (variant & 3) / 4f);
            assertTrue(WaveSprayMath.atlasU(variant, 1) < ((variant & 3) + 1) / 4f);
        }
    }
    @Test void blackBackgroundIsTransparentAndCoverageFadesBeforeTheCardBoundary() {
        assertEquals(0, WaveSprayMath.alpha(0.02, 1));
        assertEquals(0, WaveSprayMath.alpha(1, 0));
        assertEquals(255, WaveSprayMath.alpha(1, 1));
        double interior = WaveSprayMath.feather(0.75, 0.5, 2);
        double edge = WaveSprayMath.feather(0.9, 0.5, 2);
        assertTrue(interior > edge && edge > 0);
        assertTrue(WaveSprayMath.alpha(0.5, edge) < WaveSprayMath.alpha(0.5, interior));
    }
    @Test void ribbonHasNoHardSideOrEndAndMaterialScaleFollowsArcLength() {
        assertEquals(0, WaveSprayMath.ribbonFeather(-1, 0.5));
        assertEquals(0, WaveSprayMath.ribbonFeather(1, 0.5));
        assertEquals(0, WaveSprayMath.ribbonFeather(0, 0));
        assertEquals(0, WaveSprayMath.ribbonFeather(0, 1));
        assertEquals(1, WaveSprayMath.ribbonFeather(0, 0.5));
        double t = 0.6, dt = 0.00001, speed = 3, lift = 2, gravity = 9.8;
        double derivative = (WaveSprayMath.pathLength(speed, lift, gravity, t + dt) - WaveSprayMath.pathLength(speed, lift, gravity, t)) / dt;
        assertEquals(Math.hypot(speed, lift - gravity * t), derivative, 0.001);
        assertEquals(0, WaveSprayMath.pathLength(speed, lift, gravity, 0));
    }
}
