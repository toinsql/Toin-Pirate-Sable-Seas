package com.toin.piratesableseas.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MarineMixTest {
    @Test void surfRequiresBothWaterAndLand() {
        assertEquals(0,MarineMix.breakers(Double.POSITIVE_INFINITY,0));
        assertEquals(0,MarineMix.breakers(0,Double.POSITIVE_INFINITY));
        assertEquals(1,MarineMix.breakers(4,0));
        assertTrue(MarineMix.breakers(12,0)>MarineMix.breakers(28,0));
        assertEquals(0,MarineMix.breakers(0,40));
        assertEquals(0,MarineMix.breakers(45,0));
    }

    @Test void washRespondsToSpeedHullAndWeatherWithoutClipping() {
        double calm=MarineMix.swell(.35,3.5,1);
        double normal=MarineMix.swell(2,10,1);
        double storm=MarineMix.swell(2,10,1.85);
        assertTrue(calm<normal && normal<storm);
        assertTrue(MarineMix.wash(4,4,normal)>MarineMix.wash(4,.72,normal));
        assertTrue(MarineMix.wash(4,4,storm)>MarineMix.wash(4,4,normal));
        assertTrue(MarineMix.wash(12,22,MarineMix.swell(5,50,1.85))<=1);
        assertTrue(MarineMix.wash(0,4,normal)<.1);
    }

    @Test void teleportDoesNotTriggerBowSurge() {
        var track=new TrailField.Track();
        track.move(1,10,5,2,1);
        track.move(2,10.1,5,2,1);
        assertTrue(track.velocityX()>0);
        track.move(3,400,400,2,1);
        assertEquals(0,track.velocityX());
        assertEquals(0,track.velocityZ());
    }
}
