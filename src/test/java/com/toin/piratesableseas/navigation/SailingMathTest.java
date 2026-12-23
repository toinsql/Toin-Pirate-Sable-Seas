package com.toin.piratesableseas.navigation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SailingMathTest {
    @Test void rudderReversesWithFlowAndLosesAuthorityWhenDryOrDamaged() {
        assertEquals(0,SailingMath.rudderLoad(4,-1,1),1e-8);
        assertEquals(0,SailingMath.rudderLoad(4,1,0),1e-8);
        assertEquals(0,SailingMath.rudderLoad(0,1,1),1e-8);
        double full=SailingMath.rudderLoad(2,1,1);
        assertTrue(full<0);
        assertEquals(-full,SailingMath.rudderLoad(-2,1,1),1e-8);
        assertEquals(full/4,SailingMath.rudderLoad(2,.5,.5),1e-8);
    }

    @Test void submergedCanvasCannotDriveAWreck() {
        assertEquals(0,SailingMath.dryFraction(-2,4));
        assertEquals(.5,SailingMath.dryFraction(2.07,4),1e-6);
        assertEquals(1,SailingMath.dryFraction(6,4));
    }

    @Test void fourCornersControlIndependentEdges() {
        byte[] p=new byte[4];
        java.util.Arrays.fill(p,(byte)16);
        SailingMath.moveCorner(p,0,.25);
        SailingMath.moveCorner(p,1,0);
        SailingMath.moveCorner(p,2,1);
        SailingMath.moveCorner(p,3,.875);
        assertTrue(SailingMath.validProfile(p));
        assertEquals(12,SailingMath.expandCorners(p)[8]);
        assertEquals(14,SailingMath.expandCorners(p)[25]);
        assertEquals(.75,SailingMath.span(4,0,p));
        assertEquals(.875,SailingMath.span(4,1,p));
        assertEquals(.8125,SailingMath.area(4,p));
    }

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
        assertEquals(3.645,SailingMath.targetSpeed(20,0,0,0),1e-7);
        assertEquals(4.05,SailingMath.targetSpeed(20,-10,0,0),1e-7);
        assertEquals(8.91,SailingMath.targetSpeed(20,10,0,0),1e-7);
        assertTrue(SailingMath.targetSpeed(20,0,10,Math.PI/3)>SailingMath.targetSpeed(20,0,10,0));
    }
    @Test void sailSpeedCapsScaleWithMassEvenInExtremeWind() {
        double light = SailingMath.targetSpeed(20,100,0,0);
        assertEquals(10.53,light,1e-7);
        assertEquals(7.02,SailingMath.targetSpeed(2000,100,0,0),1e-7);
        assertEquals(4.2,SailingMath.acceleration(100,100,light/2,light),1e-7);
        assertEquals(0,SailingMath.acceleration(100,100,light,light));
        assertEquals(0,SailingMath.acceleration(100,100,light+1,light));
    }
    @Test void forceIsBoundedAndStopsWhenFurled() {
        assertEquals(0,SailingMath.acceleration(100,0,0,6));
        assertEquals(0,SailingMath.acceleration(100,10,6,6));
        assertEquals(5.6,SailingMath.acceleration(100,10000,0,6));
        assertEquals(2.10,SailingMath.acceleration(100,5,0,6),1e-6);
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
        assertEquals(20.3,SailingMath.wind(90,10,0,0,0,1).z(),1e-6);
        assertTrue(SailingMath.windLoad(17)>SailingMath.windLoad(5));
        assertTrue(SailingMath.windLoad(-17)>0);
    }
    @Test void wheelClicksOncePerCrossingAndDistinguishesNeutral() {
        assertEquals(1,SailingMath.wheelCue(29.25f,30));
        assertEquals(0,SailingMath.wheelCue(30,30.75f));
        assertEquals(1,SailingMath.wheelCue(-30.75f,-30));
        assertEquals(2,SailingMath.wheelCue(-.25f,.5f));
        assertEquals(2,SailingMath.wheelCue(.75f,0));
        assertEquals(0,SailingMath.wheelCue(0,0));
    }
}
