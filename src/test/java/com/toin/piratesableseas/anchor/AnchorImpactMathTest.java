package com.toin.piratesableseas.anchor;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AnchorImpactMathTest {
    @Test void dryLargeImpactIsStrongerAndLastsThreeSeconds() {
        var medium = AnchorImpactMath.shake(AnchorSize.MEDIUM, false, 0);
        var large = AnchorImpactMath.shake(AnchorSize.LARGE, false, 0);
        assertEquals(60, large.durationTicks());
        assertTrue(large.amplitude() > medium.amplitude() * 3);
        assertTrue(medium.amplitude() > 0);
    }

    @Test void underwaterImpactGetsWeakerWithDistance() {
        var near = AnchorImpactMath.shake(AnchorSize.LARGE, true, 0);
        var middle = AnchorImpactMath.shake(AnchorSize.LARGE, true, 32);
        var far = AnchorImpactMath.shake(AnchorSize.LARGE, true, 64);
        assertTrue(near.amplitude() < AnchorImpactMath.shake(AnchorSize.LARGE, false, 0).amplitude());
        assertEquals(near.amplitude() / 2, middle.amplitude(), 0.0001);
        assertEquals(0, far.amplitude(), 0.0001);
        assertTrue(near.durationTicks() < 60);
    }
}
