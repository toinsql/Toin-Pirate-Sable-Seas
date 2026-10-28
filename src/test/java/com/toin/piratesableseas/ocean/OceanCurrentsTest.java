package com.toin.piratesableseas.ocean;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for OceanCurrents deterministic current field simulation.
 */
public class OceanCurrentsTest {

    @BeforeEach
    @AfterEach
    public void resetDefaults() {
        OceanCurrents.resetToDefaults();
    }

    @Test
    @DisplayName("sample is deterministic for identical inputs")
    public void testDeterministicForSameInputs() {
        long[] testSeeds = {0L, 42L, 0x5EAE_5EA5L, -123456789L};
        for (long seed : testSeeds) {
            for (double x = -200.0; x <= 200.0; x += 100.0) {
                for (double z = -200.0; z <= 200.0; z += 100.0) {
                    OceanCurrents.Current c1 = OceanCurrents.sample(seed, x, z, 150.0);
                    OceanCurrents.Current c2 = OceanCurrents.sample(seed, x, z, 150.0);

                    assertEquals(c1.vx(), c2.vx(), 1e-12, "vx must be strictly identical for same inputs");
                    assertEquals(c1.vz(), c2.vz(), 1e-12, "vz must be strictly identical for same inputs");
                    assertEquals(c1.speed(), c2.speed(), 1e-12, "speed must be strictly identical for same inputs");
                }
            }
        }
    }

    @Test
    @DisplayName("speed <= strength + 1e-9 everywhere on a 100x100 grid")
    public void testSpeedUpperBoundOnGrid() {
        long seed = 0x1234_5678_9ABCL;
        double strength = OceanCurrents.getStrength();
        double tolerance = strength + 1e-9;

        for (int x = 0; x < 100; x++) {
            for (int z = 0; z < 100; z++) {
                // Stride of 15 blocks covers a 1500m x 1500m sea area
                OceanCurrents.Current c = OceanCurrents.sample(seed, x * 15.0, z * 15.0, 1000.0);
                double speed = c.speed();
                final int fx = x;
                final int fz = z;
                assertTrue(speed <= tolerance,
                        () -> String.format("Speed %f exceeded strength + 1e-9 (%f) at (%d, %d)", speed, tolerance, fx, fz));
            }
        }
    }

    @Test
    @DisplayName("continuity: |sample(x) - sample(x+0.5)| < 0.2*strength")
    public void testSpatialContinuity() {
        long seed = 0xCAFE_BABE_DEAD_BEEFL;
        double strength = OceanCurrents.getStrength();
        double maxJump = 0.2 * strength;

        // Sample along multiple trajectories across the field
        for (double x = -300.0; x <= 300.0; x += 25.0) {
            for (double z = -300.0; z <= 300.0; z += 25.0) {
                OceanCurrents.Current c = OceanCurrents.sample(seed, x, z, 200.0);
                OceanCurrents.Current cDx = OceanCurrents.sample(seed, x + 0.5, z, 200.0);
                double jumpX = Math.hypot(cDx.vx() - c.vx(), cDx.vz() - c.vz());

                final double fx = x;
                final double fz = z;
                assertTrue(jumpX < maxJump,
                        () -> String.format("Vector jumpX %f exceeded threshold %f at x=%f, z=%f", jumpX, maxJump, fx, fz));

                OceanCurrents.Current cDz = OceanCurrents.sample(seed, x, z + 0.5, 200.0);
                double jumpZ = Math.hypot(cDz.vx() - c.vx(), cDz.vz() - c.vz());

                assertTrue(jumpZ < maxJump,
                        () -> String.format("Vector jumpZ %f exceeded threshold %f at x=%f, z=%f", jumpZ, maxJump, fx, fz));
            }
        }
    }

    @Test
    @DisplayName("returns zero when disabled")
    public void testReturnsZeroWhenDisabled() {
        OceanCurrents.setEnabled(false);
        assertFalse(OceanCurrents.isEnabled());

        OceanCurrents.Current c = OceanCurrents.sample(12345L, 100.0, 200.0, 50.0);
        assertEquals(0.0, c.vx(), 0.0);
        assertEquals(0.0, c.vz(), 0.0);
        assertEquals(0.0, c.speed(), 0.0);

        OceanCurrents.Current cShore = OceanCurrents.sampleWithShore(12345L, 100.0, 200.0, 50.0, 1.0f);
        assertEquals(0.0, cShore.vx(), 0.0);
        assertEquals(0.0, cShore.vz(), 0.0);
        assertEquals(0.0, cShore.speed(), 0.0);
    }

    @Test
    @DisplayName("waveFactor 0 gives zero")
    public void testWaveFactorZeroGivesZero() {
        long seed = 54321L;
        for (int i = 0; i < 20; i++) {
            double x = i * 67.89;
            double z = i * 43.21;

            OceanCurrents.Current cZero = OceanCurrents.sampleWithShore(seed, x, z, 300.0, 0.0f);
            assertEquals(0.0, cZero.vx(), 0.0, "vx must be 0 for waveFactor 0");
            assertEquals(0.0, cZero.vz(), 0.0, "vz must be 0 for waveFactor 0");
            assertEquals(0.0, cZero.speed(), 0.0, "speed must be 0 for waveFactor 0");

            OceanCurrents.Current cNeg = OceanCurrents.sampleWithShore(seed, x, z, 300.0, -1.0f);
            assertEquals(0.0, cNeg.vx(), 0.0, "vx must be 0 for negative waveFactor");
            assertEquals(0.0, cNeg.vz(), 0.0, "vz must be 0 for negative waveFactor");
            assertEquals(0.0, cNeg.speed(), 0.0, "speed must be 0 for negative waveFactor");
        }
    }

    @Test
    @DisplayName("waveFactor smoothstep transition")
    public void testWaveFactorSmoothstepTransition() {
        long seed = 99999L;
        double x = 150.0;
        double z = 250.0;
        double time = 50.0;

        OceanCurrents.Current fullCurrent = OceanCurrents.sample(seed, x, z, time);
        assertTrue(fullCurrent.speed() > 0.0, "Open ocean speed should be non-zero");

        // waveFactor >= 0.5 must yield full unattenuated current
        OceanCurrents.Current atHalf = OceanCurrents.sampleWithShore(seed, x, z, time, 0.5f);
        assertEquals(fullCurrent.vx(), atHalf.vx(), 1e-12);
        assertEquals(fullCurrent.vz(), atHalf.vz(), 1e-12);

        OceanCurrents.Current atOne = OceanCurrents.sampleWithShore(seed, x, z, time, 1.0f);
        assertEquals(fullCurrent.vx(), atOne.vx(), 1e-12);
        assertEquals(fullCurrent.vz(), atOne.vz(), 1e-12);

        // waveFactor == 0.25 (midpoint of [0, 0.5]): smoothstep(0, 0.5, 0.25) = 0.5
        OceanCurrents.Current atQuarter = OceanCurrents.sampleWithShore(seed, x, z, time, 0.25f);
        assertEquals(fullCurrent.vx() * 0.5, atQuarter.vx(), 1e-12);
        assertEquals(fullCurrent.vz() * 0.5, atQuarter.vz(), 1e-12);
        assertEquals(fullCurrent.speed() * 0.5, atQuarter.speed(), 1e-12);
    }

    @Test
    @DisplayName("getters and setters clamp values correctly")
    public void testClamping() {
        // Strength: 0.0 .. 0.3
        OceanCurrents.setStrength(-1.0);
        assertEquals(0.0, OceanCurrents.getStrength(), 1e-9);
        OceanCurrents.setStrength(1.0);
        assertEquals(0.3, OceanCurrents.getStrength(), 1e-9);
        OceanCurrents.setStrength(0.15);
        assertEquals(0.15, OceanCurrents.getStrength(), 1e-9);

        // Scale: 100.0 .. 4000.0
        OceanCurrents.setScale(50.0);
        assertEquals(100.0, OceanCurrents.getScale(), 1e-9);
        OceanCurrents.setScale(5000.0);
        assertEquals(4000.0, OceanCurrents.getScale(), 1e-9);
        OceanCurrents.setScale(1200.0);
        assertEquals(1200.0, OceanCurrents.getScale(), 1e-9);

        // TimeScale: 0.0 .. 1.0 / 600.0
        OceanCurrents.setTimeScale(-0.1);
        assertEquals(0.0, OceanCurrents.getTimeScale(), 1e-9);
        OceanCurrents.setTimeScale(1.0);
        assertEquals(1.0 / 600.0, OceanCurrents.getTimeScale(), 1e-9);
        OceanCurrents.setTimeScale(1.0 / 3000.0);
        assertEquals(1.0 / 3000.0, OceanCurrents.getTimeScale(), 1e-9);
    }

    @Test
    @DisplayName("current flows to the same side that waves are going across all cardinal angles")
    public void testCurrentAlignsWithWaveDirection() {
        long seed = 0x5EAE_5EA5L;
        double[] testAnglesDeg = {0.0, 45.0, 90.0, 135.0, 180.0, 225.0, 270.0, 315.0};

        for (double angleDeg : testAnglesDeg) {
            double waveAngleRad = Math.toRadians(angleDeg);
            double waveDirX = Math.cos(waveAngleRad);
            double waveDirZ = Math.sin(waveAngleRad);

            // Sample across a wide area: dot product with wave direction must be strictly positive (> 0.5)
            for (double x = -100.0; x <= 100.0; x += 50.0) {
                final double fx = x;
                for (double z = -100.0; z <= 100.0; z += 50.0) {
                    final double fz = z;
                    OceanCurrents.Current c = OceanCurrents.sample(seed, fx, fz, 500.0, waveAngleRad);
                    assertTrue(c.speed() > 0.0, "Current speed must be positive");

                    double dot = (c.vx() * waveDirX + c.vz() * waveDirZ) / c.speed();
                    assertTrue(dot > 0.5,
                            () -> String.format("Current at (%f, %f) with wave angle %f° had dot product %f <= 0.5 (must align with wave direction)", fx, fz, angleDeg, dot));
                }
            }
        }
    }

    @Test
    @DisplayName("sample() automatically aligns with Gerstner wave propagation direction")
    public void testSampleAlignsWithGerstnerWavePropagation() {
        long seed = 0x5EAE_5EA5L;
        // In GerstnerOcean, waves propagate opposite to windDir vector (-cos(windAngle), -sin(windAngle))
        double windAngle = GerstnerOcean.getConfig().windAngle();
        double wavePropX = -Math.cos(Math.toRadians(windAngle));
        double wavePropZ = -Math.sin(Math.toRadians(windAngle));

        for (double x = -100.0; x <= 100.0; x += 50.0) {
            final double fx = x;
            for (double z = -100.0; z <= 100.0; z += 50.0) {
                final double fz = z;
                OceanCurrents.Current c = OceanCurrents.sample(seed, fx, fz, 100.0);
                assertTrue(c.speed() > 0.0);
                double dot = (c.vx() * wavePropX + c.vz() * wavePropZ) / c.speed();
                assertTrue(dot > 0.5,
                        () -> String.format("Current at (%f, %f) had dot product %f with wave propagation direction <= 0.5", fx, fz, dot));
            }
        }
    }
}
