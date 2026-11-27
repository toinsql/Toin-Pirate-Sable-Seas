package com.toin.piratesableseas.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RimRunoffTest {
    private static final HullWaveContact.Contact CREST = new HullWaveContact.Contact(0.05, 0.2, 0.12, 0);

    @Test void aShortCrestPropagatesDownTheFallAndItsTailReachesTheFloor() {
        var runoff = new RimRunoff();
        for (int tick = 100; tick <= 103; tick++) assertTrue(runoff.advance(tick, CREST));
        assertTrue(runoff.headAt(103.5, 0.5, 0, 2) > 0.16);
        assertEquals(0, runoff.headAt(103.5, 0.5, 1, 2));
        for (int tick = 104; tick <= 117; tick++) assertTrue(runoff.advance(tick, null));
        assertEquals(0, runoff.headAt(117.5, 0.5, 0, 2), 0.001);
        assertTrue(runoff.headAt(117.5, 0.5, 1, 2) > 0.14, "Trailing water is still landing after the lip dries");
        boolean visible = true;
        for (int tick = 118; tick <= 150; tick++) visible = runoff.advance(tick, null);
        assertFalse(visible);
        assertEquals(0, runoff.headAt(150.5, 0.5, 1, 2));
    }

    @Test void feedingAndReleasingInterpolateBetweenTicksAtEachPartOfTheLip() {
        var runoff = new RimRunoff();
        assertTrue(runoff.advance(100, CREST));
        assertEquals(0, runoff.headAt(100, 0.5, 0, 1));
        assertEquals(0.072, runoff.headAt(100.5, 0.5, 0, 1), 1e-6);
        assertTrue(runoff.headAt(100.9, 0.05, 0, 1) < runoff.headAt(100.9, 0.5, 0, 1));
        assertTrue(runoff.advance(101, null));
        double first = runoff.headAt(101, 0.5, 0, 1);
        double middle = runoff.headAt(101.5, 0.5, 0, 1);
        assertTrue(first > middle && middle > runoff.headAt(102, 0.5, 0, 1));
    }

    @Test void aMissedFrameDoesNotDiscardWaterAlreadyFalling() {
        var runoff = new RimRunoff();
        for (int tick = 100; tick < 105; tick++) assertTrue(runoff.advance(tick, CREST));
        assertTrue(runoff.advance(114, null));
        assertTrue(runoff.headAt(114.5, 0.5, 1, 1.1) > 0.16);
        assertTrue(runoff.headAt(114.5, 0.5, 0, 1.1) < 0.004);
    }

    @Test void aFeedingCrestStaysContinuousAcrossMissedFrames() {
        var runoff = new RimRunoff();
        for (int tick = 100; tick < 106; tick++) assertTrue(runoff.advance(tick, CREST));
        assertTrue(runoff.advance(115, CREST));
        assertTrue(runoff.headAt(115, 0.5, 1, 0.5) > 0.19);
    }
}
