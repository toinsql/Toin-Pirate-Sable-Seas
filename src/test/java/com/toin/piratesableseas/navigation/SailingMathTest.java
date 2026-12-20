package com.toin.piratesableseas.navigation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SailingMathTest {
    @Test void onlyDownwindClothIsSheltered() {
        assertEquals(1,SailingMath.exposure(-1,0,0,5,5));
        assertEquals(1,SailingMath.exposure(3,7,0,5,5));
        assertEquals(1,SailingMath.exposure(3,0,6,5,5));
        assertEquals(.48,SailingMath.exposure(3,0,0,5,5),1e-6);
    }
    @Test void shotMustCrossExposedCloth() {
        var p=SailingMath.fullProfile();
        assertTrue(SailingMath.hit(0,p,4,6,1,5,-2,0,0,4));
        assertFalse(SailingMath.hit(1,p,4,6,1,5,-2,0,0,4));
        assertFalse(SailingMath.hit(0,p,4,2,1,5,-2,0,0,4));
        assertFalse(SailingMath.hit(0,p,4,6,1,5,-2,0,0,-4));
    }
    @Test void stillAirAndHeadwindAllowTravel() {
        assertEquals(2.7,SailingMath.targetSpeed(20,0,0,0),1e-7);
        assertEquals(3,SailingMath.targetSpeed(20,-10,0,0),1e-7);
        assertEquals(6.6,SailingMath.targetSpeed(20,10,0,0),1e-7);
        assertTrue(SailingMath.targetSpeed(20,0,10,Math.PI/3)>SailingMath.targetSpeed(20,0,10,0));
    }
    @Test void forceIsBoundedAndStopsWhenFurled() {
        assertEquals(0,SailingMath.acceleration(100,0,0,6));
        assertEquals(0,SailingMath.acceleration(100,10,6,6));
        assertEquals(1.6,SailingMath.acceleration(100,10000,0,6));
        assertEquals(.6,SailingMath.acceleration(100,5,0,6),1e-6);
    }
    @Test void rudderNeedsWaterAndKeelOpposesSlip() {
        assertEquals(0,SailingMath.lateral(5,0,.5,-1),1e-6);
        assertTrue(SailingMath.lateral(5,0,.5,1)<0);
        assertTrue(SailingMath.lateral(5,-1,0,1)>0);
        assertEquals(-.325,SailingMath.lateral(0,1,0,.5),1e-7);
    }
    @Test void areaAndCostRespectCut() {
        byte[] p=SailingMath.fullProfile();
        assertEquals(.5,SailingMath.area(1,p));
        assertEquals(.75,SailingMath.area(3,p));
        assertEquals(3,SailingMath.cost(5,4,0,p,0));
        java.util.Arrays.fill(p,(byte)8);
        assertEquals(.5,SailingMath.area(4,p));
        assertEquals(2,SailingMath.cost(5,4,4,p,0));
        p[4]=0;
        assertFalse(SailingMath.validProfile(p));
        assertFalse(SailingMath.validProfile(new byte[16]));
    }
    @Test void clothStaysPinnedAndSettlesAfterReefing() {
        CanvasMesh m=new CanvasMesh();
        for (int i=0;i<120;i++) m.update(i/60.,24,1,12,6,1);
        assertTrue(m.z(12,12)>.5);
        assertEquals(0,m.z(12,0));
        for (int i=120;i<360;i++) m.update(i/60.,24,0,12,6,1);
        assertEquals(0,m.z(12,12),.01);
        m.update(30,4,1,-12,6,1);
        assertTrue(Double.isFinite(m.z(2,2)));
    }
    @Test void windFollowsOceanAndStorm() {
        var calm=SailingMath.wind(90,10,0,0,0,0);
        assertEquals(10,calm.z(),1e-6);
        assertEquals(0,calm.x(),1e-6);
        assertEquals(14.5,SailingMath.wind(90,10,0,0,0,1).z(),1e-6);
    }
}
