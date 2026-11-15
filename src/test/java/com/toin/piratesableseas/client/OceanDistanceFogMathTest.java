package com.toin.piratesableseas.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OceanDistanceFogMathTest {
    @Test void hazeCompletesBeforeTheChunkBoundaryAtEveryDrawDistance() {
        for (int radius : new int[]{16,64,128,512}) {
            assertTrue(OceanDistanceFogMath.fogStart(radius) > 0);
            assertTrue(OceanDistanceFogMath.fogStart(radius) < OceanDistanceFogMath.fogEnd(radius));
            assertTrue(OceanDistanceFogMath.fogEnd(radius) < radius);
        }
    }

    @Test void fogFollowsTheNearerRenderBoundary() {
        assertEquals(128, OceanDistanceFogMath.radius(512,128));
        assertEquals(64, OceanDistanceFogMath.radius(64,256));
        assertEquals(16, OceanDistanceFogMath.radius(16,32));
    }

    @Test void opticalHorizonIsBoundedAndDoesNotChangeNativeShaderOrLandCases() {
        assertEquals(144,OceanDistanceFogMath.horizonRadius(128,128,true));
        assertEquals(48,OceanDistanceFogMath.horizonRadius(32,32,true));
        assertEquals(512,OceanDistanceFogMath.horizonRadius(512,512,true));
        assertEquals(128,OceanDistanceFogMath.horizonRadius(128,128,false));
    }

    @Test void aerialFogHasTheSameHorizontalBoundaryAtSeaAndInTheAir() {
        for(double height:new double[]{0,65,157}) {
            float far=OceanDistanceFogMath.aerialDistance(OceanDistanceFogMath.fogEnd(128),height);
            assertEquals(OceanDistanceFogMath.fogEnd(128),Math.sqrt(far*far-height*height),0.001);
        }
        assertEquals(128,OceanDistanceFogMath.aerialDistance(128,-20));
    }
}
