package com.toin.piratesableseas.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TrailFieldTest {
    final TrailField field = new TrailField();
    final TrailField.Track track = new TrailField.Track();

    void sail(int ticks, double speed) {
        for (int i=0; i<=ticks; i++) track.move(i,0,i*speed,3,1);
        field.begin(0,0);
        track.draw(field,ticks);
    }

    @Test void rimFoamIsLocalAndFollowsSpeed() {
        track.move(0,0,0,4,1);
        assertEquals(0,track.contactStrength());
        for(int i=1;i<=20;i++) track.move(i,0,.1*i,4,1);
        field.begin(0,0);
        field.contact(5,2,track.contactStrength());
        assertTrue(field.foam(5,2)>.9f);
        assertTrue(field.wash(5,2)>0);
        assertEquals(0,field.foam(0,2));
        for(int i=21;i<=50;i++) track.move(i,0,2,4,1);
        assertEquals(0,track.contactStrength());
    }

    @Test void trailDoesNotJumpAcrossCoordinatesAtWorldBorder() {
        field.begin(-29000000,29000000);
        field.contact(-29000000.5,29000000.5,1);
        assertTrue(field.foam(-29000001,29000001)>0);
        assertEquals(0,field.foam(-29000002,29000002));
    }

    @Test void stillWaterPreservesBiome() {
        sail(100,0);
        assertEquals(0,field.foam(0,0));
        assertEquals(0x3456ac,field.tint(0x3456ac,0,0));
    }

    @Test void shouldersExpandAndMiddleChangesWaterColor() {
        sail(100,.2);
        assertTrue(field.foam(3,20) > field.foam(0,20));
        assertTrue(field.foam(-3,20) > field.foam(0,20));
        assertTrue(field.foam(5,10) > field.foam(3,10));
        assertTrue(field.foam(-5,10) > field.foam(-3,10));
        assertTrue(field.wash(0,10) > 0);
        assertNotEquals(0x3456ac,field.tint(0x3456ac,0,10));
        assertEquals(0,field.foam(0,35));
    }

    @Test void turnDoesNotRotateOldFoam() {
        sail(100,.2);
        for (int i=1; i<=50; i++) track.move(100+i,.2*i,20,3,1);
        field.begin(0,0);
        track.draw(field,150);
        assertTrue(field.foam(7,10) > 0);
        assertTrue(field.foam(10,23) > 0);
    }

    @Test void stopLetsTrailDissipate() {
        sail(100,.2);
        field.begin(0,0);
        assertFalse(track.draw(field,801));
        assertEquals(0,field.foam(3,20));
        assertEquals(0,field.wash(0,20));
    }

    @Test void teleportAndTrackingGapsDoNotConnect() {
        track.move(0,0,0,3,1);
        track.move(1,80,0,3,1);
        track.move(50,81,0,3,1);
        field.begin(0,0);
        track.draw(field,50);
        for (int x=0;x<90;x++) assertEquals(0,field.wash(x,0));
    }

    @Test void cameraMovementDoesNotWrapOrDragTrail() {
        sail(100,.2);
        float before = field.foam(3,20);
        field.begin(-60,14);
        track.draw(field,100);
        assertEquals(before,field.foam(3,20));
        assertEquals(0,field.foam(259,20));
        field.begin(300,14);
        track.draw(field,100);
        assertEquals(0,field.foam(259,20));
    }

    @Test void strongerMotionGeneratesBrighterFoam() {
        sail(100,.04);
        float slow = field.foam(3,4);
        assertTrue(slow > 0);
        for (int i=101; i<=181; i++) track.move(i,0,4+(i-100)*.2,3,1);
        field.begin(0,0);
        track.draw(field,181);
        assertTrue(field.foam(3,20)>slow);
    }

    @Test void longFastRunStaysBoundedAndFinite() {
        sail(5000,1);
        field.begin(0,5000);
        track.draw(field,5000);
        for (int z=4872;z<=5127;z++) for (int x=-128;x<128;x++) {
            assertTrue(field.wash(x,z)>=0 && field.wash(x,z)<=1);
            assertTrue(field.foam(x,z)>=0 && field.foam(x,z)<=1);
        }
    }
}
