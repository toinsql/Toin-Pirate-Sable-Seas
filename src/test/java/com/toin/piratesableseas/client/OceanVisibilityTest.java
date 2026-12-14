package com.toin.piratesableseas.client;

import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OceanVisibilityTest {
    @Test
    void keepsSeamsRaisedFoamAndDeferredPasses() {
        var visibility = new OceanVisibility();
        Matrix4f projection = new Matrix4f().ortho(-8, 8, -8, 8, 0.1f, 128);
        Matrix4f identity = new Matrix4f();
        float[] y = {63, 63, 63, 63};
        visibility.prepare(false, projection, identity, identity);
        for (int step : new int[] {1, 4, 16}) {
            assertFalse(visibility.outside(-8 - step, -40, step, 63, y, 0, 2));
            assertTrue(visibility.outside(-10 - step, -40, step, 63, y, 0, 2));
            assertFalse(visibility.outside(0, -40, step, 71.35, y, 0, 2));
            assertTrue(visibility.outside(0, 2, step, 63, y, 0, 2));
        }
        visibility.prepare(false, projection, new Matrix4f().rotateY((float) Math.PI), identity);
        assertFalse(visibility.outside(0, 2, 1, 63, y, 0, 2));
        visibility.prepare(true, projection, identity, identity);
        assertFalse(visibility.outside(0, 2, 1, 63, y, 0, 2));
    }
}
