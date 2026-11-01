package com.toin.piratesableseas.anchor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CapstanMathTest {
    @Test
    void assignsDistinctNearestHandlesAndRejectsFifthOperator() {
        boolean[] occupied = new boolean[CapstanMath.HANDLES];
        for (int slot = 0; slot < CapstanMath.HANDLES; slot++) {
            int selected = CapstanMath.nearestFreeSlot(occupied, 0.0, slot * Math.PI / 2.0);
            assertEquals(slot, selected);
            occupied[selected] = true;
        }
        assertEquals(-1, CapstanMath.nearestFreeSlot(occupied, 0.0, 0.0));
    }

    @Test
    void nearestHandleAccountsForRotorAngleAndWraparound() {
        boolean[] occupied = new boolean[CapstanMath.HANDLES];
        assertEquals(0, CapstanMath.nearestFreeSlot(occupied, 1.0, Math.PI / 4.0));
        occupied[0] = true;
        assertEquals(3, CapstanMath.nearestFreeSlot(occupied, 1.0, -Math.PI / 4.0));
    }

    @Test
    void approachGoesAroundTheSupportForAnOppositeHandle() {
        assertEquals(0.15, CapstanMath.approachAngle(0.0, Math.PI, 1.2), 1e-9);
        assertEquals(-0.15, CapstanMath.approachAngle(0.0, -Math.PI / 2.0, 1.2), 1e-9);
        assertEquals(0.4, CapstanMath.approachAngle(0.0, 0.4, 1.2), 1e-9);
    }

    @Test
    void onlyForwardMovementContributesWithinPerTickLimit() {
        double single = CapstanMath.forwardWork(0.1, 0.0);
        assertEquals(0.1, single, 1e-9);
        assertEquals(0.0, CapstanMath.forwardWork(0.0, 0.1), 1e-9);
        assertEquals(0.2, CapstanMath.forwardWork(0.3, 0.0), 1e-9);
        assertEquals(0.1, CapstanMath.forwardWork(-Math.PI + 0.05, Math.PI - 0.05), 1e-9);
    }
}
