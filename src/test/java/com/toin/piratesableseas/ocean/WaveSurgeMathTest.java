package com.toin.piratesableseas.ocean;

import com.toin.piratesableseas.ocean.WaveSurgeMath.SurgeVelocity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for WaveSurgeMath undertow and crest surge velocity calculations.
 */
public class WaveSurgeMathTest {

    @Test
    @DisplayName("Undertow on approaching wave: when waveHeightAhead > waveHeight + 0.5, velocity opposes windDir")
    public void testUndertowOnApproachingWave() {
        double seaLevel = 63.0;
        double waveHeight = 64.0;
        double waveHeightAhead = 65.5; // +1.5m higher ahead (> waveHeight + 0.5, amp = 2.5m >= 1.2m)
        double windDirX = Math.cos(Math.toRadians(32.0));
        double windDirZ = Math.sin(Math.toRadians(32.0));

        SurgeVelocity result = WaveSurgeMath.computeSurge(
                waveHeight, waveHeightAhead, seaLevel,
                windDirX, windDirZ, 1.0, 1.0
        );

        assertNotEquals(SurgeVelocity.ZERO, result);
        double dot = result.vx() * windDirX + result.vz() * windDirZ;
        assertTrue(dot < 0.0, "Undertow velocity must oppose windDir (dot product < 0), got: " + dot);
        assertTrue(result.vx() < 0.0 && result.vz() < 0.0);
    }

    @Test
    @DisplayName("Surge on passing crest: when waveHeightAhead < waveHeight - 0.5, velocity aligns with windDir")
    public void testSurgeOnPassingCrest() {
        double seaLevel = 63.0;
        double waveHeight = 65.8; // amp = 2.8m >= 1.2m
        double waveHeightAhead = 64.2; // -1.6m lower ahead (< waveHeight - 0.5)
        double windDirX = Math.cos(Math.toRadians(32.0));
        double windDirZ = Math.sin(Math.toRadians(32.0));

        SurgeVelocity result = WaveSurgeMath.computeSurge(
                waveHeight, waveHeightAhead, seaLevel,
                windDirX, windDirZ, 1.0, 1.0
        );

        assertNotEquals(SurgeVelocity.ZERO, result);
        double dot = result.vx() * windDirX + result.vz() * windDirZ;
        assertTrue(dot > 0.0, "Surge velocity must align with windDir (dot product > 0), got: " + dot);
        assertTrue(result.vx() > 0.0 && result.vz() > 0.0);
    }

    @Test
    @DisplayName("Small wave zero: when waveAmp < 1.2m, returns ZERO")
    public void testSmallWaveZero() {
        double seaLevel = 63.0;
        double windDirX = 1.0;
        double windDirZ = 0.0;

        // Approaching small wave (amp = 1.19m < 1.2m, steep slope)
        assertEquals(SurgeVelocity.ZERO, WaveSurgeMath.computeSurge(
                63.2, 64.19, seaLevel, windDirX, windDirZ, 1.0, 1.0
        ));

        // Passing small crest (amp = 1.15m < 1.2m, steep negative slope)
        assertEquals(SurgeVelocity.ZERO, WaveSurgeMath.computeSurge(
                64.15, 63.1, seaLevel, windDirX, windDirZ, 1.0, 1.0
        ));
    }

    @Test
    @DisplayName("Calm water zero: when waveFactor == 0.0, returns ZERO")
    public void testCalmWaterZero() {
        double seaLevel = 63.0;
        double windDirX = 0.8;
        double windDirZ = 0.6;

        assertEquals(SurgeVelocity.ZERO, WaveSurgeMath.computeSurge(
                64.0, 66.5, seaLevel, windDirX, windDirZ, 0.0, 1.0
        ));
        assertEquals(SurgeVelocity.ZERO, WaveSurgeMath.computeSurge(
                66.5, 64.0, seaLevel, windDirX, windDirZ, 0.05, 1.0
        ));
        assertEquals(SurgeVelocity.ZERO, WaveSurgeMath.computeSurge(
                66.5, 64.0, seaLevel, windDirX, windDirZ, 1.0, 0.0
        ));
    }

    @Test
    @DisplayName("Safety bounds: output never exceeds MAX_SURGE_SPEED under extreme wave inputs")
    public void testSafetyBounds() {
        double seaLevel = 63.0;
        double[] angles = {0.0, 32.0, 90.0, 135.0, 210.0, 315.0};
        double[] extremeHeights = {65.0, 70.0, 100.0, 500.0};
        double[] extremeDeltas = {-50.0, -10.0, -2.0, 0.0, 2.0, 10.0, 50.0};

        for (double angle : angles) {
            double dirX = Math.cos(Math.toRadians(angle));
            double dirZ = Math.sin(Math.toRadians(angle));
            for (double h : extremeHeights) {
                for (double delta : extremeDeltas) {
                    SurgeVelocity v = WaveSurgeMath.computeSurge(
                            h, h + delta, seaLevel, dirX, dirZ, 1.0, 1.0
                    );
                    double speed = Math.hypot(v.vx(), v.vz());
                    assertTrue(speed <= WaveSurgeMath.MAX_SURGE_SPEED + 1e-9,
                            "Speed " + speed + " exceeded MAX_SURGE_SPEED (" + WaveSurgeMath.MAX_SURGE_SPEED + ")");
                    if (delta > 0.0) {
                        assertTrue(speed <= WaveSurgeMath.MAX_UNDERTOW_SPEED + 1e-9,
                                "Undertow speed " + speed + " exceeded MAX_UNDERTOW_SPEED (" + WaveSurgeMath.MAX_UNDERTOW_SPEED + ")");
                    }
                }
            }
        }
    }

    @Test
    @DisplayName("High wave crest boost: object on a higher wave crest experiences stronger push than on a lower wave")
    public void testHighWavePushStrength() {
        double seaLevel = 63.0;
        double windDirX = 1.0;
        double windDirZ = 0.0;

        // Same downward slope (-1.2m over 8m ahead), but different current wave height above seaLevel
        SurgeVelocity lowerCrest = WaveSurgeMath.computeSurge(
                64.5, 63.3, seaLevel, windDirX, windDirZ, 1.0, 1.0
        );
        SurgeVelocity higherCrest = WaveSurgeMath.computeSurge(
                66.5, 65.3, seaLevel, windDirX, windDirZ, 1.0, 1.0
        );

        assertTrue(higherCrest.vx() > lowerCrest.vx(),
                "Expected stronger push on higher wave crest (" + higherCrest.vx() + " vs " + lowerCrest.vx() + ")");
    }
}
