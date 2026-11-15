package com.toin.piratesableseas.hull;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class HullTransformMathTest {
    @Test void identityPose() {
        double[] out = new double[3];
        HullTransformMath.worldToLocal(4, 7, 9, 1, 2, 3, 0, 0, 0, 1, out);
        assertArrayEquals(new double[] {3, 5, 6}, out, 1e-10);
    }

    @Test void inverseYaw() {
        double[] out = new double[3];
        double s = Math.sqrt(0.5);
        HullTransformMath.worldToLocal(0, 0, -1, 0, 0, 0, 0, s, 0, s, out);
        assertArrayEquals(new double[] {1, 0, 0}, out, 1e-10);
    }

    @Test void knownForwardTransformRoundTrips() {
        double[] out = new double[3];
        // A 120-degree rotation around (1,1,1) cycles (x,y,z) to (z,x,y).
        HullTransformMath.localToWorld(2, 4, 3, 10, -4, 5, 0.5, 0.5, 0.5, 0.5, out);
        assertArrayEquals(new double[] {13, -2, 9}, out, 1e-10);
        HullTransformMath.worldToLocal(13, -2, 9, 10, -4, 5, 0.5, 0.5, 0.5, 0.5, out);
        assertArrayEquals(new double[] {2, 4, 3}, out, 1e-10);
    }
}
