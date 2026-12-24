package com.toin.piratesableseas.crew;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class SeamanshipTest {
    @Test void headingsRoundTrip() {
        for(int h=-170;h<=180;h+=10)
            assertEquals(0,Seamanship.wrap(h-Seamanship.heading(Seamanship.x(h),Seamanship.z(h))),1e-6);
    }
    @Test void broadsideShowsTheChosenBeam() {
        // The mark lies to the south (+Z), bearing 0. Heading east shows starboard to it.
        double east=Seamanship.broadside(0,50,50,1);
        assertEquals(Seamanship.heading(1,0),east,1e-6);
        assertEquals(Seamanship.heading(-1,0),Seamanship.broadside(0,50,50,-1),1e-6);
        // Too far away, the bow falls towards the mark. Too close, away from it.
        assertTrue(Math.abs(Seamanship.broadside(0,120,50,1))<60);
        assertTrue(Math.abs(Seamanship.broadside(0,10,50,1))>120);
    }
    @Test void interceptsOnlyWhatItCanCatch() {
        assertEquals(10,Seamanship.intercept(50,0,0,0,5),1e-6);
        assertEquals(25,Seamanship.intercept(50,0,3,0,5),1e-6);
        assertEquals(Double.POSITIVE_INFINITY,Seamanship.intercept(50,0,6,0,5));
    }
    @Test void avoidsLandAndKeepsAnOpenCourse() {
        double[] clear=new double[Seamanship.RAYS];
        assertEquals(37,Seamanship.avoid(37,0,clear),1e-9);
        double[] wall=new double[Seamanship.RAYS];
        for(int i=-2;i<=2;i++) wall[Math.floorMod(i,wall.length)]=1;
        double turned=Math.abs(Seamanship.wrap(Seamanship.avoid(0,0,wall)));
        assertTrue(turned>=45 && turned<=75,"turned "+turned);
    }
    @Test void theirBowHurtsLessThanTheirBeam() {
        assertTrue(Seamanship.exposure(5)<.01);
        assertEquals(1,Seamanship.exposure(90),1e-9);
        assertTrue(Seamanship.sail(45)>Seamanship.sail(0) && Seamanship.sail(180)<.6);
    }
    @Test void routesAroundAnIsland() {
        RoutePlanner.Cost sea=(x,z)->Math.abs(x)<=30 && Math.abs(z)<=30 && !(x==5 && z>-8 && z<8)?0:Double.POSITIVE_INFINITY;
        var path=RoutePlanner.find(0,0,10,0,sea,4000);
        assertArrayEquals(new int[]{10,0},path.getLast());
        assertTrue(path.stream().allMatch(c->Double.isFinite(sea.at(c[0],c[1]))));
        var legs=RoutePlanner.straighten(path,0,0,sea);
        assertTrue(legs.size()<=4 && legs.size()>=2,"legs "+legs.size());
    }
    @Test void deadEndLeadsToTheNearestWater() {
        RoutePlanner.Cost sea=(x,z)->x<4?0:Double.POSITIVE_INFINITY;
        var path=RoutePlanner.find(0,0,9,0,sea,600);
        assertEquals(3,path.getLast()[0]);
    }
}
