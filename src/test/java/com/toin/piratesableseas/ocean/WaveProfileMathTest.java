package com.toin.piratesableseas.ocean;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for WaveProfileMath crest-peaking functions and analytical derivatives.
 */
public class WaveProfileMathTest {

    @Test
    @DisplayName("Identity check: with sharpness <= 1.0, peakedCos equals cosTheta")
    public void testIdentityCheck() {
        for (double c = -1.0; c <= 1.0; c += 0.05) {
            assertEquals(c, WaveProfileMath.peakedCos(c, 1.0), 1e-12, "sharpness=1.0 should return unmodified cosTheta");
            assertEquals(c, WaveProfileMath.peakedCos(c, 0.5), 1e-12, "sharpness<1.0 should return unmodified cosTheta");
        }
    }

    @Test
    @DisplayName("Peak check: peakedCos(1.0, s) == 1.0 and peakedCos(-1.0, s) == -1.0 for s in [1.0, 2.5]")
    public void testPeakCheck() {
        double[] sharpnessValues = {1.0, 1.25, 1.5, 1.75, 2.0, 2.25, 2.5, 3.0, 3.5};
        for (double s : sharpnessValues) {
            assertEquals(1.0, WaveProfileMath.peakedCos(1.0, s), 1e-12, "Peak crest must equal 1.0 for sharpness=" + s);
            assertEquals(-1.0, WaveProfileMath.peakedCos(-1.0, s), 1e-12, "Trough must equal -1.0 for sharpness=" + s);
        }
    }

    @Test
    @DisplayName("Sharpness check: for theta in (0, PI/4), peakedCos(cos(theta), 2.0) is strictly lower than cos(theta)")
    public void testSharpnessCheck() {
        for (double theta = 0.02; theta < Math.PI / 4.0; theta += 0.02) {
            double cosTheta = Math.cos(theta);
            double peaked = WaveProfileMath.peakedCos(cosTheta, 2.0);
            assertTrue(peaked < cosTheta,
                    "Crest falls off steeper: expected peaked (" + peaked + ") < cosTheta (" + cosTheta + ") at theta=" + theta);
        }
    }

    @Test
    @DisplayName("Derivative continuity check: analytical vs numerical differentiation across [0, 2*PI]")
    public void testDerivativeContinuity() {
        double h = 1e-5;
        double[] testSharpnesses = {1.0, 1.25, 1.5, 2.0, 2.5, 3.0};

        for (double s : testSharpnesses) {
            double maxDiff = 0.0;
            for (double theta = 0.0; theta <= 2.0 * Math.PI; theta += 0.005) {
                double cosTheta = Math.cos(theta);
                double sinTheta = Math.sin(theta);

                double analytical = -sinTheta * WaveProfileMath.peakedDerivativeFactor(cosTheta, s);
                double cosPlus = Math.cos(theta + h);
                double cosMinus = Math.cos(theta - h);
                double numerical = (WaveProfileMath.peakedCos(cosPlus, s) - WaveProfileMath.peakedCos(cosMinus, s)) / (2.0 * h);

                double diff = Math.abs(analytical - numerical);
                if (diff > maxDiff) {
                    maxDiff = diff;
                }
            }
            assertTrue(maxDiff < 1e-4,
                    "Maximum absolute difference (" + maxDiff + ") between analytical and numerical derivative must be < 1e-4 for sharpness " + s);
        }
    }
}
