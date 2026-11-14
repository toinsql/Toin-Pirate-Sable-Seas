package com.toin.piratesableseas.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OceanDistanceFogMathTest {
    @Test void skyAndSurfaceStayClearWhileDeepBackgroundBecomesOpaque() {
        assertEquals(0, OceanDistanceFogMath.opacity(-20));
        assertEquals(0, OceanDistanceFogMath.opacity(0));
        assertTrue(OceanDistanceFogMath.opacity(1) < OceanDistanceFogMath.opacity(3));
        assertTrue(OceanDistanceFogMath.opacity(8) > 0.97);
        assertEquals(1, OceanDistanceFogMath.opacity(512));
    }

    @Test void curtainFollowsTheNearerDrawBoundaryWithoutCuttingLoadedForeground() {
        assertEquals(144, OceanDistanceFogMath.radius(512,128));
        assertEquals(80, OceanDistanceFogMath.radius(64,256));
        assertEquals(32, OceanDistanceFogMath.radius(16,32));
    }
}
