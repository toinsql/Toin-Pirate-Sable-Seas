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
    void operatorUsesNearestPositionBehindAnAvailableHandle() {
        boolean[] occupied = new boolean[CapstanMath.HANDLES];
        double angle = CapstanMath.operatorAngle(2.0, 2);
        assertEquals(2, CapstanMath.nearestFreeSlot(occupied, 2.0, angle - CapstanMath.BEHIND_HANDLE_ANGLE));
        occupied[2] = true;
        int next = CapstanMath.nearestFreeSlot(occupied, 2.0, angle - CapstanMath.BEHIND_HANDLE_ANGLE);
        org.junit.jupiter.api.Assertions.assertTrue(Math.abs(CapstanMath.angleDifference(
                CapstanMath.operatorAngle(2.0, next), angle)) <= Math.PI / 2.0 + 1e-9);
    }

    @Test
    void approachGoesAroundTheSupportForAnOppositeHandle() {
        assertEquals(0.15, CapstanMath.approachAngle(0.0, Math.PI, 1.2), 1e-9);
        assertEquals(-0.15, CapstanMath.approachAngle(0.0, -Math.PI / 2.0, 1.2), 1e-9);
        assertEquals(0.4, CapstanMath.approachAngle(0.0, 0.4, 1.2), 1e-9);
    }

    @Test
    void visualLengthApproachesUpdatesWithoutReversingOrOvershooting() {
        double visual = 10.0;
        for (int i = 0; i < 40; i++) {
            double next = CapstanMath.smoothVisualLength(visual, 8.0);
            org.junit.jupiter.api.Assertions.assertTrue(next <= visual && next >= 8.0);
            visual = next;
        }
        assertEquals(8.0, visual, 1e-4);
        assertEquals(3.0, CapstanMath.smoothVisualLength(3.0, 3.0), 0.0);
    }

    @Test
    void coordinatedPushReelsSlowlyAndTurnsWithTheRope() {
        double one = CapstanMath.ropeReeledForWork(CapstanMath.WORK_PER_TICK);
        double four = CapstanMath.ropeReeledForWork(CapstanMath.WORK_PER_TICK * CapstanMath.HANDLES);
        org.junit.jupiter.api.Assertions.assertTrue(one > 0.0 && one < 0.01);
        assertEquals(one * 4.0, four, 1e-9);
        for (int slot = 0; slot < CapstanMath.HANDLES; slot++) {
            assertEquals(-CapstanMath.WORK_PER_TICK,
                    CapstanMath.angleDifference(CapstanMath.operatorAngle(10.0 - one, slot),
                            CapstanMath.operatorAngle(10.0, slot)), 1e-9);
        }
        assertEquals(10.0 - four, AnchorTetherMath.nextRopeLength(10.0, 48.0, four, false), 1e-9);
        assertEquals(0.0, AnchorTetherMath.nextRopeLength(0.01, 48.0, four, false), 1e-9);
    }
}
