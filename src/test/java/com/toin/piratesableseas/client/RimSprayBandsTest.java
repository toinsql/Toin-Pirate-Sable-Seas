package com.toin.piratesableseas.client;

import com.toin.piratesableseas.hull.HullCrestMask.Rim;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RimSprayBandsTest {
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

        bands.update(100);
        assertTrue(strike.emit);
        assertTrue(strike.height > bow.height);
        assertEquals(0, otherSide.height);
        double initialHeight = strike.height;

        // Rendering the same tick twice used to try reading the last element of an empty run.
        assertDoesNotThrow(() -> bands.update(100));
        assertFalse(strike.emit);
        assertEquals(initialHeight, strike.height);
        otherSide.closing = 8;
        bands.update(101);
        assertTrue(initialHeight > strike.height * 0.75, "The first tick already reaches most of the peak");
        assertEquals(0, otherSide.height);

        strike.head = 0;
        for (int tick = 102; tick <= 130; tick++) bands.update(tick);
        assertEquals(0, strike.height);
        assertTrue(otherSide.height > 0);
    }

    @Test void tangentialWetRimDoesNotSplashAndSlowDirectImpactHasNoDrops() {
        var bands = new RimSprayBands(List.of(new Rim(0.5, 4, 0, 0, -1),
                new Rim(0, 4, 0.5, -1, 0)));
        var lateral = bands.faces.getFirst();
        var direct = bands.faces.getLast();
        lateral.head = 2;
        bands.update(1);
        assertEquals(0, lateral.height);
        assertNull(bands.newPulse());
        direct.head = 1;
        direct.closing = 0.99;
        bands.update(2);
        assertTrue(direct.height > 0);
        assertEquals(0, lateral.height);
        assertSame(direct, bands.newPulse());
        assertFalse(bands.faces.stream().anyMatch(f -> f.emit));
    }

    @Test void anotherCrestCanStrikeWhileTheFirstFaceIsStillWet() {
        var bands = new RimSprayBands(List.of(new Rim(0, 4, 0.5, -1, 0), new Rim(4, 4, 3.5, 1, 0)));
        var first = bands.faces.getFirst();
        var second = bands.faces.getLast();
        first.head = 2;
        first.closing = 3;
        for (long tick = 100; tick <= 130; tick++) bands.update(tick);
        assertEquals(0, first.height, "A sustained contact should not start another splash");
        second.head = 1;
        second.closing = 2;
        bands.update(131);
        assertTrue(second.emit);
        assertEquals(0, first.height);
    }
}
