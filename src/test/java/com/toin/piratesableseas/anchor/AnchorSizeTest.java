package com.toin.piratesableseas.anchor;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AnchorSizeTest {
    @Test void shipLimitsAreExclusive() {
        assertTrue(AnchorSize.SMALL.canHoldShip(599));
        assertFalse(AnchorSize.SMALL.canHoldShip(600));
        assertTrue(AnchorSize.MEDIUM.canHoldShip(2499));
        assertFalse(AnchorSize.MEDIUM.canHoldShip(2500));
        assertTrue(AnchorSize.LARGE.canHoldShip(5999));
        assertFalse(AnchorSize.LARGE.canHoldShip(6000));
        for (AnchorSize size : AnchorSize.values()) assertFalse(size.canHoldShip(-1));
    }

    @Test void smallFitsInOneBlockAndLargeIsAtLeastTwiceAsTall() {
        var small = AnchorSize.SMALL.modelBounds();
        var medium = AnchorSize.MEDIUM.modelBounds();
        var large = AnchorSize.LARGE.modelBounds();
        assertTrue(small.minX >= 0 && small.minY >= 0 && small.minZ >= 0);
        assertTrue(small.maxX <= 1 && small.maxY <= 1 && small.maxZ <= 1);
        assertTrue(large.getYsize() >= 2 * medium.getYsize());
        assertTrue(large.getZsize() > medium.getZsize());
        for (AnchorSize size : AnchorSize.values()) {
            var bounds = size.modelBounds();
            assertTrue(size.eyeHeight() >= bounds.minY && size.eyeHeight() <= bounds.maxY);
        }
    }
}
