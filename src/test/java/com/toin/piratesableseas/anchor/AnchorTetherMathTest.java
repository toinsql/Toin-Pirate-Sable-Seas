package com.toin.piratesableseas.anchor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AnchorTetherMathTest {
    @Test
    void slackRopeProducesNoForce() {
        assertArrayEquals(new double[] {0.0, 0.0, 0.0},
                AnchorTetherMath.tetherForce(0, 0, 0, 3, 0, 0, 5, 0, 0, 4, 10, 2));
    }

    @Test
    void tautRopePullsTowardAnchor() {
        double[] force = AnchorTetherMath.tetherForce(0, 0, 0, 5, 0, 0, 0, 0, 0, 2, 10, 2);
        assertTrue(force[0] < 0.0);
        assertEquals(0.0, force[1], 1e-9);
        assertEquals(0.0, force[2], 1e-9);
    }

    @Test
    void outwardVelocityAddsDampingAndInwardVelocityDoesNotReduceSpring() {
        double[] spring = AnchorTetherMath.tetherForce(0, 0, 0, 5, 0, 0, 0, 0, 0, 2, 10, 2);
        double[] outward = AnchorTetherMath.tetherForce(0, 0, 0, 5, 0, 0, 3, 0, 0, 2, 10, 2);
        double[] inward = AnchorTetherMath.tetherForce(0, 0, 0, 5, 0, 0, -3, 0, 0, 2, 10, 2);
        assertTrue(Math.abs(outward[0]) > Math.abs(spring[0]));
        assertEquals(spring[0], inward[0], 1e-9);
    }

    @Test
    void horizontalDragOpposesVelocity() {
        double[] drag = AnchorTetherMath.horizontalDrag(4.0, -3.0, 0.5);
        assertEquals(-2.0, drag[0], 1e-9);
        assertEquals(1.5, drag[1], 1e-9);
    }

    @Test
    void nextRopeLengthClampsAtBothEnds() {
        assertEquals(10.0, AnchorTetherMath.nextRopeLength(8.0, 10.0, 3.0, true), 1e-9);
        assertEquals(0.0, AnchorTetherMath.nextRopeLength(1.0, 10.0, 3.0, false), 1e-9);
        assertEquals(7.0, AnchorTetherMath.nextRopeLength(5.0, 10.0, 2.0, true), 1e-9);
    }

    @Test
    void freeFallPaysOutAheadOfTheMovingHeadWithoutReelingIn() {
        assertEquals(1.35, AnchorTetherMath.freeFallLength(1.0, 48.0, 1.0, 0.0), 1e-9);
        assertEquals(5.85, AnchorTetherMath.freeFallLength(3.0, 48.0, 5.0, 10.0), 1e-9);
        assertEquals(8.0, AnchorTetherMath.freeFallLength(8.0, 48.0, 5.0, -10.0), 1e-9);
        assertEquals(48.0, AnchorTetherMath.freeFallLength(47.0, 48.0, 49.0, 10.0), 1e-9);
    }

    @Test
    void reelingKeepsHeadFixedUntilUpwardPullOrMinimumRopeLength() {
        assertTrue(!AnchorTetherMath.canLiftGroundedHead(-24.5, 10.0, 48.0, 0.025));
        assertTrue(!AnchorTetherMath.canLiftGroundedHead(0.0, 10.0, 48.0, 0.025));
        assertTrue(AnchorTetherMath.canLiftGroundedHead(1.38, 10.0, 48.0, 0.025));
        assertTrue(AnchorTetherMath.canLiftGroundedHead(-1.0, 1.01, 48.0, 0.025));
    }

    @Test
    void freeFallPayoutAnticipatesGravityUntilTheRopeLimit() {
        double distance = 1.0;
        double speed = 0.0;
        double rope = 1.0;
        for (int tick = 0; tick < 100 && distance < 48.0; tick++) {
            rope = AnchorTetherMath.freeFallLength(rope, 48.0, distance, speed);
            speed += 9.81 / 20.0;
            double nextDistance = distance + speed / 20.0;
            assertTrue(rope + 1e-9 >= Math.min(nextDistance, 48.0));
            assertTrue(rope <= 48.0);
            distance = nextDistance;
        }
        assertEquals(48.0, rope, 1e-9);
    }

    /** Caught on the planks, the chain takes one block more than the straight line. The ship used to go down with her anchor. */
    @Test
    void aCaughtChainNeverTiesTheShipToTheFallingHead() {
        double head = 0.0, speed = 1.5, rope = 3.0, caught = 1.9;
        for (int tick = 0; tick < 60; tick++) {
            rope = AnchorTetherMath.runOut(rope, 48.0, 1.1 + head, 0.0, speed);
            speed = Math.min(10.0, speed + 9.81 / 20.0);
            head += speed / 20.0;
            assertTrue(rope + speed / 20.0 >= 1.1 + head + caught - 1.0);
        }
        // Where the ship goes makes no difference: the head alone decides.
        assertEquals(5.5, AnchorTetherMath.runOut(5.0, 48.0, 2.0, 0.0, 10.0), 1e-9);
        assertEquals(5.0, AnchorTetherMath.runOut(5.0, 48.0, 2.0, 0.0, 0.0), 1e-9);
        assertEquals(48.0, AnchorTetherMath.runOut(47.9, 48.0, 2.0, 0.0, 10.0), 1e-9);
        assertEquals(5.85, AnchorTetherMath.runOut(3.0, 48.0, 5.0, 10.0, 0.0), 1e-9);
    }

    private static void assertArrayEquals(double[] expected, double[] actual) {
        assertEquals(expected.length, actual.length);
        for (int i = 0; i < expected.length; i++) {
            assertEquals(expected[i], actual[i], 1e-9);
        }
    }

    @Test void groundedRopeNeverPullsTheHullStraightDown() {
        assertEquals(34, AnchorTetherMath.scope(20, 21, 48), 1e-9);
        assertEquals(48, AnchorTetherMath.scope(40, 21, 48), 1e-9);
        assertEquals(40, AnchorTetherMath.scope(10, 40, 48), 1e-9);
        assertEquals(25, AnchorTetherMath.slackFor(20, 25, 48), 1e-9);
        assertEquals(22, AnchorTetherMath.slackFor(20, 20.4, 48), 1e-9);
        // Inside the swinging circle the hull is free.
        assertEquals(0, AnchorTetherMath.restrain(5, 20, 34, 3), 1e-9);
        assertTrue(AnchorTetherMath.restrain(29, 20, 34, 2) > 0.9 * 0.35);
        assertTrue(AnchorTetherMath.restrain(27.2, 20, 34, 0) > 0);
        assertEquals(0.35, AnchorTetherMath.restrain(60, 20, 34, 9), 1e-9);
    }

    @Test
    void draggedHeadFollowsTheSeabedAndStopsAtWallsAndCliffs() {
        assertEquals(0.0, AnchorTetherMath.step(0.0), 1e-9);
        assertEquals(1.0, AnchorTetherMath.step(1.0), 1e-9);
        assertEquals(-1.0, AnchorTetherMath.step(-1.0), 1e-9);
        assertEquals(Double.POSITIVE_INFINITY, AnchorTetherMath.step(1.5));
        assertEquals(Double.NEGATIVE_INFINITY, AnchorTetherMath.step(Double.NEGATIVE_INFINITY));
    }

    @Test
    void headSlidesOnlyWhileTheShipIsBeyondItsRope() {
        assertEquals(0.0, AnchorTetherMath.slip(3.9, 3.0, 5.0), 1e-9);
        assertEquals(0.25, AnchorTetherMath.slip(5.0, -3.0, 5.0), 1e-9);
        assertEquals(0.5, AnchorTetherMath.slip(40.0, 3.0, 5.0), 1e-9);
        assertEquals(0.5, AnchorTetherMath.slip(4.0, 9.0, 5.0), 1e-9);
    }
}
