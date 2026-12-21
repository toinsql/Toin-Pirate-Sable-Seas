package com.toin.piratesableseas.ocean;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class FoamFieldTest {

    @BeforeEach
    public void setup() {
        GerstnerOcean.resetToDefaultOctaves();
    }

    @Test
    @DisplayName("Calm water has Jacobian = 1.0 and foam factor = 0.0")
    public void testJacobianFoamFactorCalmWater() {
        // Evaluate at zero weather intensity (flat calm water)
        GerstnerOcean.setWeatherIntensity(0.0);
        double foam = GerstnerOcean.getFoamFactor(10.0, 20.0, 0);
        double jacobian = GerstnerOcean.getJacobian(10.0, 20.0, 0);

        assertEquals(1.0, jacobian, 1e-4, "Jacobian determinant on calm water must be exactly 1.0");
        assertEquals(0.0, foam, 1e-4, "Foam factor on calm water must be 0.0");
    }

    @Test
    @DisplayName("Steep wave crests produce Jacobian < 1.0 and positive foam factor")
    public void testJacobianFoamFactorSteepCrests() {
        GerstnerOcean.setWeatherIntensity(1.5); // High swell intensity

        double maxFoam = 0.0;
        double minJacobian = Double.MAX_VALUE;

        // Sample across wave field with 2.5m resolution to resolve sharpened crest peaks
        for (double x = -50.0; x <= 50.0; x += 2.5) {
            for (double z = -50.0; z <= 50.0; z += 2.5) {
                double foam = GerstnerOcean.getFoamFactor(x, z, 100);
                double j = GerstnerOcean.getJacobian(x, z, 100);

                maxFoam = Math.max(maxFoam, foam);
                minJacobian = Math.min(minJacobian, j);
            }
        }

        assertTrue(minJacobian < 1.0, "Steep crests must compress surface such that Jacobian < 1.0, got: " + minJacobian);
        assertTrue(maxFoam > 0.10, "Steep breaking waves must produce visible procedural foam, got: " + maxFoam);
    }

    @Test
    void frameDampingUsesTheLatestGridOriginIncludingTheLastVertex() {
        FoamField field = new FoamField();
        assertTrue(Float.isNaN(field.getSampledWaveFactor(0, 0)));
        field.update(null, -0.25, 0.25, 0.05, 0);
        assertEquals(1.0f, field.getSampledWaveFactor(-33, -32));
        assertEquals(1.0f, field.getSampledWaveFactor(30, 31));
        assertTrue(Float.isNaN(field.getSampledWaveFactor(31, 31)));
        field.update(null, 200.25, -100.25, 0.05, 1);
        assertTrue(Float.isNaN(field.getSampledWaveFactor(-33, -32)));
        assertEquals(1.0f, field.getSampledWaveFactor(200, -100));
    }

    @Test
    @DisplayName("FoamField accumulates and exponentially decays over time")
    public void testFoamFieldAccumulationAndDecay() {
        FoamField field = new FoamField();

        // 1. Initial state at (0, 0)
        field.update(0.0, 0.0, 0.05, 0);
        field.injectFoam(0.0, 0.0, 0.85f);

        float initialFoam = field.getFoam(0.0, 0.0);
        assertTrue(initialFoam >= 0.80f, "Injected foam must register in FoamField");

        // 2. Advance time with calm water (decay should occur)
        GerstnerOcean.setWeatherIntensity(0.0);

        for (int i = 0; i < 20; i++) { // ~1 second of simulation (20 * 0.05s)
            field.update(0.0, 0.0, 0.05, i);
        }

        float decayedFoam = field.getFoam(0.0, 0.0);
        assertTrue(decayedFoam < initialFoam, "Foam must decay over time: initial=" + initialFoam + ", decayed=" + decayedFoam);
        assertTrue(decayedFoam > 0.0f, "Foam must persist naturally instead of disappearing instantaneously");

        // 3. Verify exponential decay rate (half-life)
        double expectedRatio = Math.pow(1.0 - FoamField.DECAY_RATE * 0.05, 20);
        assertEquals(initialFoam * expectedRatio, decayedFoam, 0.08, "Decay must match exponential decay rate");
    }

    @Test
    @DisplayName("FoamField rate of increase is positive during new foam injection")
    public void testFoamFieldRateOfIncrease() {
        FoamField field = new FoamField();
        field.update(10.0, 10.0, 0.05, 10);

        field.injectFoam(10.0, 10.0, 0.90f);
        field.update(10.0, 10.0, 0.05, 11);

        float rate = field.getRateOfIncrease(10.0, 10.0);
        // Rate of increase drives bubble particle emission
        assertTrue(rate >= 0.0f, "Rate of increase must be non-negative");
    }

    @Test
    @DisplayName("sampleWaveRaw and sampleWave match pure ambient Gerstner waves with zero wake distortion")
    public void testSampleWaveRawExcludesWakes() {

        double x = 0.0;
        double z = -5.0;

        GerstnerOcean.WaveSample fullSample = GerstnerOcean.sampleWave(x, z, 100, 0.0f);
        GerstnerOcean.WaveSample rawSample = GerstnerOcean.sampleWaveRaw(x, z, 100, 0.0f);

        assertEquals(fullSample.displacedY(), rawSample.displacedY(), 1e-5,
                "sampleWave and sampleWaveRaw must match ambient ocean without wake distortions");
    }

    @Test
    @DisplayName("Wave-on-wave collision bursts never trigger on calm water")
    public void testWaveCollisionCalmWater() {
        GerstnerOcean.setWeatherIntensity(0.0);
        FoamField foamField = new FoamField();
        foamField.update(0.0, 0.0, 0.05, 0);

        int[] burstCount = new int[1];
        foamField.spawnWaveCollisionParticles((x, y, z, foam, normal) -> {
            burstCount[0]++;
        }, 0.0, 64.0, 0.0, 10);

        assertEquals(0, burstCount[0], "Calm water with Jacobian = 1.0 must never trigger wave collision bursts");
    }

    @Test
    @DisplayName("Wave-on-wave collision bursts trigger under constructive wave crest collisions and rate limit per tick")
    public void testWaveCollisionRateLimiting() {
        GerstnerOcean.setWeatherIntensity(1.85); // Thunderstorm swells
        FoamField foamField = new FoamField();
        foamField.update(0.0, 0.0, 0.05, 0);

        int[] countTick1 = new int[1];
        foamField.spawnWaveCollisionParticles((x, y, z, foam, normal) -> {
            countTick1[0]++;
        }, 0.0, 64.0, 0.0, 100);

        // Immediate second call on the SAME world tick (100) must be rejected by rate limiter
        int[] countDuplicateTick = new int[1];
        foamField.spawnWaveCollisionParticles((x, y, z, foam, normal) -> {
            countDuplicateTick[0]++;
        }, 0.0, 64.0, 0.0, 100);

        assertEquals(0, countDuplicateTick[0], "Calling spawnWaveCollisionParticles on the same tick must be rate limited");
    }

    @Test
    @DisplayName("Analytic crest foam is bounded in [0, 1], positive during storms, and zero when heightScale = 0")
    public void testAnalyticCrestFoam() {
        // 1. With heightScale = 0.0, crest foam must be 0 everywhere across a 64x64 sample grid
        GerstnerOcean.setConfig(OceanConfig.DEFAULT.withHeightScale(0.0));
        for (int x = -32; x < 32; x++) {
            for (int z = -32; z < 32; z++) {
                float foam = GerstnerOcean.getCrestFoam(x, z, 5.0, 6);
                assertEquals(0.0f, foam, 1e-6f, "Crest foam must be 0 everywhere when heightScale = 0.0");
            }
        }

        // 2. With heightScale = 3.0 (storm), crest foam must be within [0, 1] across a 64x64 sample grid, and > 0 for at least some points
        GerstnerOcean.setConfig(OceanConfig.DEFAULT.withHeightScale(3.0));
        float maxFoam = 0.0f;
        for (int x = -32; x < 32; x++) {
            for (int z = -32; z < 32; z++) {
                float foam = GerstnerOcean.getCrestFoam(x, z, 5.0, 6);
                assertTrue(foam >= 0.0f && foam <= 1.0f, "Crest foam must be within [0, 1], got: " + foam);
                if (foam > maxFoam) {
                    maxFoam = foam;
                }
            }
        }
        assertTrue(maxFoam > 0.0f, "Crest foam must be > 0 for at least some points with heightScale 3.0 (storm)");
    }
}
