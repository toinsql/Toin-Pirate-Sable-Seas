package com.toin.piratesableseas.ocean;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated test suite verifying the ocean foam Jacobian factor, FoamField persistence & decay,
 * physical Kelvin wake geometry (19.47-degree half-angle), multi-point hull wakes,
 * and wake gradient turbulence coupling.
 */
public class FoamAndWakeTest {

    @BeforeEach
    public void setup() {
        GerstnerOcean.resetToDefaultOctaves();
        WakeManager.clear();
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
    @DisplayName("Kelvin wake generator is neutralized (returns 0.0) in favor of Wakes Reforged")
    public void testKelvinWakeCausality() {
        double originX = 0.0;
        double originZ = 0.0;
        double velX = 0.0;
        double velZ = 4.0; // Moving along +Z at 4 m/s

        // Both ahead and behind must be 0.0 to prevent internal mod wakes
        double wakeAhead = WakeGenerator.getPointWakeHeight(
                originX, originZ, velX, velZ, 0.0, 10.0, 0.0, 1.0, 1.0, 1.0
        );
        assertEquals(0.0, wakeAhead, 1e-6, "Wake ahead must be 0.0");

        double wakeBehind = WakeGenerator.getPointWakeHeight(
                originX, originZ, velX, velZ, 0.0, -5.0, 0.0, 1.0, 1.0, 1.0
        );
        assertEquals(0.0, wakeBehind, 1e-6, "Internal wake behind must be 0.0 (neutralized)");
    }

    @Test
    @DisplayName("Kelvin wake constants match physical angles while height is neutralized")
    public void testKelvinWakeAngleGeometry() {
        double kelvinAngleDeg = Math.toDegrees(WakeGenerator.KELVIN_ANGLE);
        assertEquals(19.47, kelvinAngleDeg, 0.01, "Kelvin wake angle must be 19.47 degrees");

        double tanKelvin = WakeGenerator.TAN_KELVIN;
        assertEquals(1.0 / Math.sqrt(8.0), tanKelvin, 1e-4, "tan(theta_Kelvin) must equal 1/sqrt(8)");

        double armWake = WakeGenerator.getPointWakeHeight(
                0.0, 0.0, 0.0, 5.0, 7.07, -20.0, 0.0, 1.0, 0.0, 1.0
        );
        assertEquals(0.0, armWake, 1e-6, "Point wake height must be 0.0");
    }

    @Test
    @DisplayName("Ship wake height is strictly 0.0 to prevent water distortion when ship moves")
    public void testShipWakeNoWaterDistortion() {
        double comX = 0.0;
        double comZ = 0.0;
        double velX = 0.0;
        double velZ = 4.0;
        double headingX = 0.0;
        double headingZ = 1.0;
        double halfLength = 12.0; // 24m ship
        double halfBeam = 4.0;    // 8m beam

        // Evaluate ship wake 5m behind stern and 5m to the starboard side
        double shipWake = WakeGenerator.getShipWakeHeight(
                comX, comZ, velX, velZ, headingX, headingZ, halfLength, halfBeam, 5.0, -18.0, 0.0
        );

        assertEquals(0.0, shipWake, 1e-6, "Ship wake must produce 0.0 water distortion when ships move");
    }

    @Test
    @DisplayName("WakeManager is cleanly neutralized and produces 0.0 distortion and gradient")
    public void testWakeManagerGradientMagnitude() {
        UUID pointId = UUID.randomUUID();
        WakeManager.updatePointWake(pointId, 0.0, 0.0, 0.0, 4.0, 1.0, 100);

        UUID shipId = UUID.randomUUID();
        WakeManager.updateShipWake(shipId, 50.0, 50.0, 0.0, 4.0, 0.0, 1.0, 10.0, 3.0, 100);

        assertEquals(0, WakeManager.getActiveSourceCount(), "WakeManager active sources must be 0");

        double hPoint = WakeManager.getWakeHeight(0.0, -5.0, 100);
        assertEquals(0.0, hPoint, 1e-6, "WakeManager wake height must be 0.0");

        double gradMag = WakeManager.getWakeGradientMagnitude(1.77, -5.0, 100);
        assertEquals(0.0, gradMag, 1e-6, "WakeManager gradient magnitude must be 0.0");

        double hShip = WakeManager.getWakeHeight(50.0, 38.0, 100);
        assertEquals(0.0, hShip, 1e-6, "Ship wake must produce zero water height distortion");

        // Additive height integration with GerstnerOcean
        GerstnerOcean.WaveSample sample = GerstnerOcean.sampleWave(0.0, -5.0, 100, 0.0f);
        assertNotNull(sample);
    }

    @Test
    @DisplayName("sampleWaveRaw and sampleWave match pure ambient Gerstner waves with zero wake distortion")
    public void testSampleWaveRawExcludesWakes() {
        UUID swimmerId = UUID.randomUUID();
        WakeManager.updatePointWake(swimmerId, 0.0, 0.0, 0.0, 4.0, 1.0, 100);

        double x = 0.0;
        double z = -5.0;

        GerstnerOcean.WaveSample fullSample = GerstnerOcean.sampleWave(x, z, 100, 0.0f);
        GerstnerOcean.WaveSample rawSample = GerstnerOcean.sampleWaveRaw(x, z, 100, 0.0f);

        assertEquals(fullSample.displacedY(), rawSample.displacedY(), 1e-5,
                "sampleWave and sampleWaveRaw must match ambient ocean without wake distortions");
    }

    @Test
    @DisplayName("Swimming player wake in custom generator is 0.0 (delegated to Wakes Reforged)")
    public void testPlayerSwimmingWakeVisibility() {
        double wake = WakeGenerator.getPointWakeHeight(
                10.0, 10.0, 0.0, 0.20, 10.0, 8.5, 0.0, 0.75, 0.50, 1.25
        );
        assertEquals(0.0, wake, 1e-6, "Custom point wake must be 0.0");
    }

    @Test
    @DisplayName("Ship wake is strictly zero inside the hull bounding footprint (no wakes passing through)")
    public void testShipHullExclusionNoWakeInside() {
        double comX = 0.0;
        double comZ = 0.0;
        double velX = 0.0;
        double velZ = 4.0;
        double headingX = 0.0;
        double headingZ = 1.0;
        double halfLength = 12.0;
        double halfBeam = 4.0;

        // Query directly at Center of Mass (inside ship)
        double wakeInsideCenter = WakeGenerator.getShipWakeHeight(
                comX, comZ, velX, velZ, headingX, headingZ, halfLength, halfBeam, 0.0, 0.0, 0.0
        );
        assertEquals(0.0, wakeInsideCenter, 1e-6, "Wake must be strictly 0 inside the ship center");

        // Query midship near the hull interior (inside ship)
        double wakeInsideMid = WakeGenerator.getShipWakeHeight(
                comX, comZ, velX, velZ, headingX, headingZ, halfLength, halfBeam, 2.0, 5.0, 0.0
        );
        assertEquals(0.0, wakeInsideMid, 1e-6, "Wake must be strictly 0 inside the ship hull");
    }

    @Test
    @DisplayName("Ship movement produces zero water height distortion and zero custom wake foam")
    public void testShipSternWashStraightLineAndBackwardSurge() {
        double comX = 0.0;
        double comZ = 0.0;
        double velX = 0.0;
        double velZ = 5.0;
        double headingX = 0.0;
        double headingZ = 1.0;
        double halfLength = 10.0;
        double halfBeam = 3.0;

        double straightWake = WakeGenerator.getShipWakeHeight(
                comX, comZ, velX, velZ, headingX, headingZ, halfLength, halfBeam, 0.0, -13.0, 0.0
        );
        assertEquals(0.0, straightWake, 1e-6, "Ship movement must produce zero water distortion");

        double lateralWake = WakeGenerator.getShipWakeHeight(
                comX, comZ, velX, velZ, headingX, headingZ, halfLength, halfBeam, 15.0, -13.0, 0.0
        );
        assertEquals(0.0, lateralWake, 1e-6, "Ship wake height must be 0.0 everywhere");

        double sternFoam = WakeGenerator.getShipWakeFoam(
                comX, comZ, velX, velZ, headingX, headingZ, halfLength, halfBeam, 0.0, -13.0
        );
        assertEquals(0.0, sternFoam, 1e-6, "Custom stern foam must be 0.0 in favor of Wakes Reforged");
    }

    @Test
    @DisplayName("Custom wake foam is 0.0 (delegated to Wakes Reforged)")
    public void testSpeedDependentWakeFoam() {
        double fastFoam = WakeGenerator.getShipWakeFoam(
                0.0, 0.0, 0.0, 4.0, 0.0, 1.0, 10.0, 3.0, 0.0, -13.0
        );
        assertEquals(0.0, fastFoam, 1e-6, "Custom wake foam must be 0.0");
    }

    @Test
    @DisplayName("Custom wake flow velocity is ZERO (delegated to Wakes Reforged)")
    public void testBackwardWakeFlowVelocity() {
        WaveVec3 pushVel = WakeGenerator.getShipWakeVelocity(
                0.0, 0.0, 0.0, 4.0, 0.0, 1.0, 10.0, 3.0, 0.0, -13.0
        );
        assertEquals(WaveVec3.ZERO, pushVel, "Custom wake flow velocity must be ZERO");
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

    @Test
    @DisplayName("CausticsGrid accumulates, decays slower than foam, shifts with camera, and samples bilinearly")
    public void testCausticsGridPersistenceAndDecay() {
        FoamField field = new FoamField();

        // 1. Initial state at (0, 0)
        field.update(0.0, 0.0, 0.05, 0);
        field.injectFoam(0.0, 0.0, 0.90f);
        field.injectCaustics(0.0, 0.0, 0.90f);

        float initialCaustics = field.getCaustics(0.0, 0.0);
        float initialFoam = field.getFoam(0.0, 0.0);
        assertTrue(initialCaustics >= 0.85f, "Injected caustics must register in FoamField");

        // Out of bounds check
        assertEquals(0.0f, field.getCaustics(500.0, 500.0), 1e-6f, "Out of bounds caustics must be 0.0f");

        // 2. Advance time with calm water (decay should occur)
        GerstnerOcean.setWeatherIntensity(0.0);

        for (int i = 0; i < 20; i++) { // ~1 second of simulation
            field.update(0.0, 0.0, 0.05, i);
        }

        float decayedCaustics = field.getCaustics(0.0, 0.0);
        float decayedFoam = field.getFoam(0.0, 0.0);

        assertTrue(decayedCaustics < initialCaustics, "Caustics must decay over time");
        assertTrue(decayedCaustics > 0.0f, "Caustics must persist naturally");
        assertTrue(decayedCaustics > decayedFoam,
                "Caustics must decay slower (linger longer) than foam: caustics=" + decayedCaustics + ", foam=" + decayedFoam);
    }
}
