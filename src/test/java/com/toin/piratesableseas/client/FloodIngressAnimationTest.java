package com.toin.piratesableseas.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FloodIngressAnimationTest {
    @Test void oneFrameContactGapDoesNotSwitchTheFlowSprite() {
        FloodIngressAnimation animation = new FloodIngressAnimation(2, 1, 1);
        animation.apply(new boolean[]{true, true}, 0);
        boolean[] cells = new boolean[2];
        animation.apply(cells, 1.0 / 3);
        assertTrue(cells[0] && cells[1]);
    }

    @Test void repeatedShortContactGapsDoNotToggleTheWholeFootprint() {
        FloodIngressAnimation animation = new FloodIngressAnimation(2, 1, 1);
        animation.apply(new boolean[]{true, true}, 0);
        for (int frame = 1; frame <= 120; frame++) {
            boolean wet = frame % 2 == 0;
            boolean[] cells = {wet, wet};
            animation.apply(cells, frame / 3.0);
            assertTrue(cells[0] && cells[1]);
        }
    }

    @Test void spriteRetiresAtTheSameTimeAtDifferentFrameRates() {
        assertEquals(retirementTime(30), retirementTime(120), 1.0 / 30);
    }

    @Test void clearingOrReturningAfterALongGapDoesNotResurrectOldFlow() {
        FloodIngressAnimation animation = new FloodIngressAnimation(2, 1, 1);
        animation.apply(new boolean[]{true, true}, 0);
        boolean[] cells = new boolean[2];
        animation.apply(cells, 11);
        assertFalse(cells[0] || cells[1]);
        animation.clear();
        animation.apply(cells, 0);
        assertFalse(cells[0] || cells[1]);
    }

    private static double retirementTime(int fps) {
        FloodIngressAnimation animation = new FloodIngressAnimation(2, 1, 1);
        animation.apply(new boolean[]{true, true}, 0);
        for (int frame = 1; frame <= fps; frame++) {
            boolean[] cells = new boolean[2];
            animation.apply(cells, frame * 20.0 / fps);
            if (!cells[0]) return frame / (double) fps;
        }
        fail("Flow sprite did not retire");
        return 0;
    }
}
