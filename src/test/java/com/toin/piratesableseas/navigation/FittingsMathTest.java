package com.toin.piratesableseas.navigation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FittingsMathTest {
    @Test void aSlackRopePullsNothingAndATightOnePullsMoreTheMoreItStretches() {
        assertEquals(0,Moorings.pull(-1,5));
        assertEquals(0,Moorings.pull(0,5));
        double last=0;
        for(double s=.1;s<8;s+=.1) { double f=Moorings.pull(s,0); assertTrue(f>=last); last=f; }
        assertEquals(7,Moorings.pull(100,100));
        assertTrue(Moorings.pull(2,1)>Moorings.pull(2,0));
    }
    @Test void theRopeNeverPushesTheShipAway() { assertEquals(0,Moorings.pull(.5,-20)); }
    @Test void theHelmsmanEasesTheRudderBeforeTheShipSwingsPast() {
        assertTrue(CourseKeeper.rudder(20,0)>0);
        assertTrue(CourseKeeper.rudder(-20,0)<0);
        assertTrue(CourseKeeper.rudder(10,6)<0);
        assertEquals(40,CourseKeeper.rudder(170,0));
        assertEquals(0,CourseKeeper.rudder(0,0));
    }
    @Test void aCourseThatIsHeldSettlesWithoutSwinging() {
        // A ship that turns 0.35 degrees per second for each degree of rudder, with two seconds of lag.
        double yaw=-60,rate=0,past=0;
        for(int t=0;t<1200;t++) {
            rate+=(.35*CourseKeeper.rudder(-yaw,rate)-rate)/40;
            yaw+=rate/20;
            if(t>300) past=Math.max(past,yaw);
        }
        assertTrue(Math.abs(yaw)<1,"yaw "+yaw);
        assertTrue(past<8,"past "+past);
    }
    @Test void theCompassNamesTheEightWinds() {
        assertTrue(CourseKeeper.name(0).endsWith("norte"));
        assertTrue(CourseKeeper.name(359.8).startsWith("000"));
        assertTrue(CourseKeeper.name(359.8).endsWith("norte"));
        assertTrue(CourseKeeper.name(91).endsWith(" leste"));
        assertTrue(CourseKeeper.name(224).endsWith("sudoeste"));
    }
}
