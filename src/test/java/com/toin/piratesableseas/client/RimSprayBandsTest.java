package com.toin.piratesableseas.client;

import com.toin.piratesableseas.hull.HullCrestMask.Rim;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RimSprayBandsTest {
    @Test void hullMotionStillContributesToClosingSpeedAfterSkippedFrames() {
        double interval = HullWaveContact.motionInterval(10, 0.75f, 0.25f);
        assertEquals(0.525, interval, 1e-9);
        double speed = com.toin.piratesableseas.flood.WaveImpactMath.impactSpeed(1.05 / interval, 0, 1, 0);
        assertEquals(2, speed, 1e-9);
        assertEquals(0, HullWaveContact.motionInterval(20, 0, 0));
    }

    @Test void oneFastPulseStaysAtTheStrongestStrikeAcrossDisconnectedContacts() {
        var bands = new RimSprayBands(List.of(new Rim(0.5, 4, 0, 0, -1),
                new Rim(0, 4, 0.5, -1, 0), new Rim(0, 4, 1.5, -1, 0),
                new Rim(4, 4, 3.5, 1, 0)));
        var bow = bands.faces.getFirst();
        var strike = bands.faces.get(1);
        var otherSide = bands.faces.getLast();
        assertSame(strike, bow.after);
        for (var face : bands.faces) { face.head = 1; face.closing = 1; }
        strike.closing = 3;

        bands.update(100, false);
        assertTrue(strike.emit);
        assertTrue(strike.height > bow.height);
        assertEquals(0, otherSide.height);
        double initialHeight = strike.height;

        // Rendering the same tick twice used to try reading the last element of an empty run.
        assertDoesNotThrow(() -> bands.update(100, false));
        assertFalse(strike.emit);
        assertEquals(initialHeight, strike.height);
        otherSide.closing = 8;
        bands.update(101, false);
        assertTrue(initialHeight > strike.height * 0.75, "The first tick already reaches most of the peak");
        assertEquals(0, otherSide.height);

        strike.head = 0;
        for (int tick = 102; tick <= 130; tick++) bands.update(tick, false);
        assertEquals(0, strike.height);
        assertTrue(otherSide.height > 0);
    }

    @Test void tangentialWetRimDoesNotSplashAndSlowDirectImpactHasNoDrops() {
        var bands = new RimSprayBands(List.of(new Rim(0.5, 4, 0, 0, -1),
                new Rim(0, 4, 0.5, -1, 0)));
        var lateral = bands.faces.getFirst();
        var direct = bands.faces.getLast();
        lateral.head = 2;
        bands.update(1, false);
        assertEquals(0, lateral.height);
        direct.head = 1;
        direct.closing = 0.99;
        bands.update(2, false);
        assertTrue(direct.height > 0);
        assertEquals(0, lateral.height);
        assertFalse(bands.faces.stream().anyMatch(f -> f.emit));
    }

    @Test void anotherCrestCanStrikeWhileTheFirstFaceIsStillWet() {
        var bands = new RimSprayBands(List.of(new Rim(0, 4, 0.5, -1, 0), new Rim(4, 4, 3.5, 1, 0)));
        var first = bands.faces.getFirst();
        var second = bands.faces.getLast();
        first.head = 2;
        first.closing = 3;
        for (long tick = 100; tick <= 130; tick++) bands.update(tick, false);
        assertEquals(0, first.height, "A sustained contact should not start another splash");
        second.head = 1;
        second.closing = 2;
        bands.update(131, false);
        assertTrue(second.emit);
        assertEquals(0, first.height);
    }

    @Test void onlyAnExposedHullCanStartAnImpactSplash() {
        var bands = new RimSprayBands(List.of(new Rim(0, 4, 0.5, -1, 0)));
        var face = bands.faces.getFirst();
        face.head = 2;
        face.closing = 2;
        bands.update(1, true);
        assertEquals(0, face.height);
        face.head = 0;
        bands.update(2, false);

        face.head = 2;
        bands.update(3, true);
        assertFalse(face.emit);
        assertEquals(0, face.height, "A crest already covering the whole hull cannot start a splash");
        bands.update(4, false);
        assertTrue(face.emit);
        assertTrue(face.height > 0);
        bands.update(5, true);
        assertFalse(face.emit);
        assertTrue(face.height > 0, "The original splash keeps falling while the crest covers the hull");
        for (int tick = 6; tick < 40; tick++) bands.update(tick, true);
        assertEquals(0, face.height);
    }

    @Test void aWiderSplashStillFollowsTheConnectedStrike() {
        var rims = java.util.stream.IntStream.range(0, 8).mapToObj(i -> new Rim(0, 4, i + 0.5, -1, 0)).toList();
        var bands = new RimSprayBands(rims);
        for (var face : bands.faces) { face.head = 1; face.closing = 1; }
        var strike = bands.faces.getFirst();
        strike.closing = 3;
        bands.update(1, false);
        assertEquals(Math.exp(-0.48), bands.faces.get(2).height / strike.height, 1e-9);
        assertTrue(bands.faces.get(6).height > 0);
        assertEquals(0, bands.faces.get(7).height);
    }
}
