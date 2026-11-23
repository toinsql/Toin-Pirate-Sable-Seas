package com.toin.piratesableseas.client;

import com.toin.piratesableseas.hull.HullCrestMask.Rim;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RimSprayBandsTest {
    @Test void oneCrestWrapsTheBowAndEmitsDropsOnlyAtItsStrongestContact() {
        var bands = new RimSprayBands(List.of(new Rim(0.5, 4, 0, 0, -1),
                new Rim(0, 4, 0.5, -1, 0), new Rim(0, 4, 1.5, -1, 0)));
        var bow = bands.faces.getFirst();
        var side = bands.faces.get(1);
        assertSame(side, bow.after);
        for (var face : bands.faces) { face.head = 1; face.closing = 1; }
        side.strength = 0.9;
        bands.update(100);
        assertTrue(side.peak && side.emit);
        assertEquals(1, bands.faces.stream().filter(f -> f.peak).count());
        assertTrue(side.height > bow.height);
        bands.update(101);
        assertFalse(side.emit);
        side.head = 0;
        bands.update(102);
        assertEquals(2, bands.faces.stream().filter(f -> f.peak).count());
        assertTrue(side.height > 0);
        bands.update(131);
        assertEquals(0, side.height, 1e-9);
    }

    @Test void disconnectedAndDiagonalContactsDoNotShareTheirSplash() {
        var bands = new RimSprayBands(List.of(new Rim(0.5, 4, 0, 0, -1),
                new Rim(0, 4, 0.5, -1, 0), new Rim(-0.5, 4, 0, 0, 1),
                new Rim(0, 4, -0.5, 1, 0)));
        for (var face : bands.faces) { face.head = 1; face.closing = 0.99; }
        bands.update(100);
        assertEquals(2, bands.faces.stream().filter(f -> f.peak).count());
        assertFalse(bands.faces.stream().anyMatch(f -> f.emit));
    }
}
