package com.toin.piratesableseas.navigation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FittingsMathTest {
    @Test void aSlackRopePullsNothingAndATightOnePullsMoreTheMoreItStretches() {
        assertEquals(0,Moorings.pull(-1,5));
        assertEquals(0,Moorings.pull(0,5));
        double last=0;
        for(double s=.1;s<8;s+=.1) { double f=Moorings.pull(s,0); assertTrue(f>=last); last=f; }
        assertEquals(14,Moorings.pull(100,100));
        assertTrue(Moorings.pull(2,1)>Moorings.pull(2,0));
    }
    @Test void theRopeNeverPushesTheShipAway() { assertEquals(0,Moorings.pull(.5,-20)); }
    @Test void theHelmsmanEasesTheRudderBeforeTheShipSwingsPast() {
        assertTrue(CourseKeeper.rudder(20,0)>0);
        assertTrue(CourseKeeper.rudder(-20,0)<0);
        assertTrue(CourseKeeper.rudder(10,3)<0);
        assertEquals(40,CourseKeeper.rudder(170,0));
        assertEquals(0,CourseKeeper.rudder(0,0));
    }
    /** Largest error of the last half minute, for a ship that takes lag seconds to answer and turns gain degrees per second for each degree of rudder. */
    private static double settle(double lag,double gain,double wind,double wave) {
        double yaw=-90,rate=0,rudder=0,feel=0,lean=0,worst=0;
        for(int t=0;t<3600;t++) {
            feel+=(rate-feel)*.15;
            lean=CourseKeeper.lean(lean,-yaw,feel);
            double want=Math.clamp(CourseKeeper.rudder(-yaw,feel)+lean,-40,40);
            if(Math.abs(want-rudder)>=2) rudder+=Math.clamp(want-rudder,-.75,.75);
            rate+=(gain*(rudder+wind+wave*Math.sin(t*.0628))-rate)/lag/20;
            yaw+=rate/20;
            if(t>3000) worst=Math.max(worst,Math.abs(yaw));
        }
        return worst;
    }
    @Test void smallAndLargeShipsHoldTheirCourseInWindAndWaves() {
        assertTrue(settle(8,.15,0,0)<4,"boat "+settle(8,.15,0,0));
        assertTrue(settle(8,.15,15,20)<4,"wind "+settle(8,.15,15,20));
        assertTrue(settle(3,.3,-10,30)<8,"light "+settle(3,.3,-10,30));
        assertTrue(settle(15,.12,12,20)<4,"heavy "+settle(15,.12,12,20));
        assertTrue(settle(3,.2,-15,20)<4,"weather helm "+settle(3,.2,-15,20));
        assertTrue(settle(6,.15,-15,30)<4,"slow boat "+settle(6,.15,-15,30));
    }
    @Test void theCompassNamesTheEightWinds() {
        assertTrue(CourseKeeper.name(0).endsWith("norte"));
        assertTrue(CourseKeeper.name(359.8).startsWith("000"));
        assertTrue(CourseKeeper.name(359.8).endsWith("norte"));
        assertTrue(CourseKeeper.name(91).endsWith(" leste"));
        assertTrue(CourseKeeper.name(224).endsWith("sudoeste"));
    }
}
