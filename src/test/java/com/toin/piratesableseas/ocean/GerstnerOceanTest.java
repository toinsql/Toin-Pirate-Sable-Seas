package com.toin.piratesableseas.ocean;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated test suite for GerstnerOcean math core.
 * Verifies mathematical parity, analytical derivatives, normal orthogonality,
 * and Banach fixed-point inverse solver convergence.
 */
public class GerstnerOceanTest {

    private static final double EPSILON = 1e-4;

    @BeforeEach
    public void setup() {
        GerstnerOcean.resetToDefaultOctaves();
    }

    @Test
    void allocationFreeRenderHeightMatchesFullPhysicsSolver() {
        double[] rest = new double[2];
        for (double intensity : new double[]{0.5, 1.0, 1.85}) {
            GerstnerOcean.setWeatherIntensity(intensity);
            for (double x = -40.0; x <= 40.0; x += 7.25) {
                for (double z = -30.0; z <= 30.0; z += 9.5) {
                    for (long tick : new long[]{0, 37, 10000}) {
                        float raw = GerstnerOcean.getWaveHeightNoAlloc(x, z, tick, 0.375f, rest);
                        var full = GerstnerOcean.sampleWave(x, z, tick, 0.375f);
                        assertEquals((float) full.displacedY(), raw);
                        assertEquals(raw, GerstnerOcean.getWaveHeight(x, z, tick, 0.375f));
                        double time = (tick + 0.375f) / GerstnerOcean.TICKS_PER_SECOND;
                        var fast = GerstnerOcean.sampleRest(GerstnerOcean.getWarpedX(x, z), GerstnerOcean.getWarpedZ(x, z), time);
                        assertEquals((float) fast.displacedY(), GerstnerOcean.getWaveHeightFast(x, z, tick, 0.375f));
                        for (double factor : new double[]{0.0, 0.05, 0.5, 1.0}) {
                            double damped = GerstnerOcean.dampSample(full, factor).displacedY();
                            assertEquals(damped, GerstnerOcean.toVisualSurfaceHeight(raw, factor), 1e-5);
                            assertEquals(damped, GerstnerOcean.getDampedHeight(x, z, tick, 0.375f, factor));
                        }
                    }
                }
            }
        }
        GerstnerOcean.setWeatherIntensity(1.0);
    }

    @Test
    void sharedMeshSamplingPreservesTheHeightAndFoamOfEachLod() {
        var sample = new GerstnerOcean.MeshSample();
        double[] rest = new double[2];
        try {
            for (OceanConfig config : new OceanConfig[]{OceanConfig.DEFAULT,
                    OceanConfig.DEFAULT.withHeightScale(0),
                    OceanConfig.DEFAULT.withHeightScale(5).withWidthScale(1.65).withSharpnessScale(2.3)}) {
                GerstnerOcean.setConfig(config);
                int octaves = GerstnerOcean.getActiveOctaveCount();
                for (double weather : new double[]{0.0, 0.05, 1.0, 1.8}) {
                    GerstnerOcean.setWeatherIntensity(weather);
                    for (long tick : new long[]{17, 2431, 16_777_217}) {
                        float partial = 0.375f;
                        double time = (tick + partial) / GerstnerOcean.TICKS_PER_SECOND;
                        for (double x = -55.5; x < 60; x += 13.25) {
                            for (double z = -20.75; z < 50; z += 9.5) {
                                float foam = GerstnerOcean.getCrestFoam(x, z, time, octaves);
                                GerstnerOcean.sampleNearMesh(x, z, time, octaves, rest, sample);
                                assertEquals(GerstnerOcean.getWaveHeight(x, z, tick, partial), sample.height());
                                assertEquals(foam, sample.crestFoam());
                                GerstnerOcean.sampleNearMesh(x, z, time, 1, rest, sample);
                                assertEquals(GerstnerOcean.getWaveHeight(x, z, tick, partial), sample.height());
                                assertEquals(GerstnerOcean.getCrestFoam(x, z, time, 1), sample.crestFoam());
                                for (int limit : new int[]{1, 2, octaves}) {
                                    GerstnerOcean.sampleOuterMesh(x, z, time, limit, octaves, sample);
                                    assertEquals(GerstnerOcean.getWaveHeightFast(x, z, tick, partial, limit), sample.height());
                                    assertEquals(foam, sample.crestFoam());
                                }
                            }
                        }
                    }
                }
            }
        } finally {
            GerstnerOcean.resetToDefaultOctaves();
        }
    }

    @Test
    void outerMeshSnapshotMatchesScalarHeightAndCrest() {
        var scalar = new GerstnerOcean.MeshSample();
        var prepared = new GerstnerOcean.MeshSample();
        try {
            GerstnerOcean.setConfig(OceanConfig.DEFAULT.withWidthScale(1.6).withSharpnessScale(2.0).withSpeedScale(1.3));
            GerstnerOcean.setSeaLevel(-16);
            for (double intensity : new double[]{0.05, 1.0, 1.9}) {
                GerstnerOcean.setWeatherIntensity(intensity);
                int octaves = GerstnerOcean.getActiveOctaveCount();
                var snapshot = new GerstnerOcean.MeshSpectrum();
                for (int heightOctaves : new int[]{2, octaves}) {
                    for (int x = -85; x < 90; x += 4) {
                        for (int z = -130; z < 78; z += 16) {
                            GerstnerOcean.sampleOuterMesh(x, z, 235.875, heightOctaves, octaves, scalar);
                            snapshot.sampleOuter(x, z, 235.875, heightOctaves, octaves, prepared);
                            assertEquals(Float.floatToRawIntBits(scalar.height()), Float.floatToRawIntBits(prepared.height()));
                            assertEquals(Float.floatToRawIntBits(scalar.crestFoam()), Float.floatToRawIntBits(prepared.crestFoam()));
                        }
                    }
                }
                assertTrue(snapshot.isCurrent(octaves));
            }
        } finally {
            GerstnerOcean.resetToDefaultOctaves();
        }
    }
    @Test
    void scalarFoamMatchesDampedWaveAtIntegerTicks() {
        FoamSettings previous = FoamSettings.get();
        int visible = 0;
        int suppressed = 0;
        try {
            for (OceanConfig config : new OceanConfig[]{OceanConfig.DEFAULT.withWidthScale(0.7),
                    OceanConfig.DEFAULT.withWidthScale(1.6).withSharpnessScale(3.0).withSpeedScale(1.3)}) {
                GerstnerOcean.setConfig(config);
                for (FoamSettings foam : new FoamSettings[]{FoamSettings.DEFAULT,
                        FoamSettings.DEFAULT.with("height", 2.5).with("concentration", 0.7).with("spacing", 6.0)}) {
                    FoamSettings.set(foam);
                    for (double intensity : new double[]{0.05, 0.5, 1.0, 1.85}) {
                        GerstnerOcean.setWeatherIntensity(intensity);
                        for (long tick : new long[]{0, 37, 10000, 16_777_217}) {
                            for (int x = -38; x <= 39; x += 7) {
                                for (int z = -29; z <= 32; z += 6) {
                                    var raw = GerstnerOcean.sampleWave(x, z, tick, 0.0f);
                                    for (float factor : new float[]{-0.1f, 0.0f, 0.05f, 0.5f, 1.0f, 1.25f}) {
                                        double expected = factor <= 0.0f ? 0.0 : GerstnerOcean.dampSample(raw, factor).foamFactor();
                                        assertEquals(expected, GerstnerOcean.sampleFoamFactor(x, z, tick, factor));
                                        if (factor == 1.0f) {
                                            if (expected > 0.0) visible++;
                                            else suppressed++;
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            assertTrue(visible > 0 && suppressed > 0, "The parity checks must include both visible and gated crests");
        } finally {
            FoamSettings.set(previous);
            GerstnerOcean.resetToDefaultOctaves();
        }
    }

    @Test
    void foamGridSourceTracksWholeTickInputsAndResamplesShoreDamping() {
        FoamSettings previous = FoamSettings.get();
        var cache = new GerstnerOcean.FoamGridSource();
        long tick = 100;
        try {
            FoamSettings.set(FoamSettings.DEFAULT);
            GerstnerOcean.setWeatherIntensity(1.85);
            int x = -120;
            while (x < 120 && GerstnerOcean.sampleFoamFactor(x, -10, tick, 1.0f) == 0.0) x++;
            double ambient = GerstnerOcean.sampleFoamFactor(x, -10, tick, 1.0f);
            assertTrue(ambient > 0.0);
            cache.prepare(tick);
            assertEquals(ambient, cache.sample(x, -10, 1.0f));
            assertEquals(ambient * 0.5, cache.sample(x, -10, 0.5f));
            assertEquals(0.0, cache.sample(x, -10, 0.0f));

            int alias = x + FoamField.GRID_SIZE;
            assertEquals(GerstnerOcean.sampleFoamFactor(alias, -10, tick, 1.0f), cache.sample(alias, -10, 1.0f));
            assertEquals(ambient, cache.sample(x, -10, 1.0f));

            FoamSettings.set(FoamSettings.DEFAULT.with("height", 0.0));
            cache.prepare(tick);
            assertEquals(0.0, cache.sample(x, -10, 1.0f));
            FoamSettings.set(FoamSettings.DEFAULT);
            cache.prepare(tick);
            assertEquals(ambient, cache.sample(x, -10, 1.0f));
            GerstnerOcean.setWeatherIntensity(0.0);
            cache.prepare(tick);
            assertEquals(0.0, cache.sample(x, -10, 1.0f));

            GerstnerOcean.setWeatherIntensity(1.85);
            cache.prepare(tick + 1);
            assertEquals(GerstnerOcean.sampleFoamFactor(x, -10, tick + 1, 1.0f), cache.sample(x, -10, 1.0f));
        } finally {
            FoamSettings.set(previous);
            GerstnerOcean.resetToDefaultOctaves();
        }
    }

    @Test
    void parallelFoamGridMatchesScalarSamplesAcrossTheSplit() {
        FoamSettings previous = FoamSettings.get();
        var cache = new GerstnerOcean.FoamGridSource();
        int size = FoamField.GRID_SIZE;
        float[][] factors = new float[size][size];
        int originX = -81, originZ = -33;
        long tick = 100;
        try {
            FoamSettings.set(FoamSettings.DEFAULT);
            GerstnerOcean.setWeatherIntensity(1.85);
            for (int row = 0; row < size; row++) {
                for (int col = 0; col < size; col++) {
                    factors[row][col] = (row + col) % 7 == 0 ? 0.0f : (row < 20 ? 0.45f : 1.0f);
                }
            }
            assertTrue(cache.prepare(tick));
            cache.fillCurrentTick(originX, originZ, factors);
            assertFalse(cache.prepare(tick));

            int crests = 0;
            for (int row = 0; row < size; row++) {
                for (int col = 0; col < size; col++) {
                    int x = originX + row, z = originZ + col;
                    float factor = factors[row][col];
                    double scalar = GerstnerOcean.sampleFoamFactor(x, z, tick, factor);
                    assertEquals(scalar, cache.sample(x, z, factor));
                    if (scalar > 0.025) crests++;
                }
            }
            assertTrue(crests > 0);

            GerstnerOcean.setWeatherIntensity(0.0);
            assertTrue(cache.prepare(tick));
            cache.fillCurrentTick(originX + size, originZ, factors);
            assertEquals(0.0, cache.sample(originX + size + 21, originZ + 15, 1.0f));
        } finally {
            FoamSettings.set(previous);
            GerstnerOcean.resetToDefaultOctaves();
        }
    }

    @Test
    void nearMeshSpectrumMatchesScalarAndKeepsItsCapturedInputs() {
        FoamSettings previous = FoamSettings.get();
        var scalar = new GerstnerOcean.MeshSample();
        var parallel = new GerstnerOcean.MeshSample();
        double[] rest = new double[2];
        try {
            GerstnerOcean.setConfig(OceanConfig.DEFAULT.withWidthScale(1.8).withSharpnessScale(1.4).withSpeedScale(1.2));
            GerstnerOcean.setWeatherIntensity(1.7);
            GerstnerOcean.setSeaLevel(-12);
            FoamSettings.set(FoamSettings.DEFAULT.with("strength", 1.4));
            int octaves = GerstnerOcean.getActiveOctaveCount();
            var spectrum = new GerstnerOcean.MeshSpectrum();
            assertTrue(spectrum.isCurrent(octaves));
            int crests = 0;
            for (int x = -70; x <= 70; x += 2) {
                for (int z = -51; z <= 51; z += 2) {
                    GerstnerOcean.sampleNearMesh(x, z, 123.75, octaves, rest, scalar);
                    spectrum.sample(x, z, 123.75, rest, parallel);
                    assertEquals(scalar.height(), parallel.height());
                    assertEquals(scalar.crestFoam(), parallel.crestFoam());
                    if (scalar.crestFoam() > 0.0f) crests++;
                }
            }
            assertTrue(crests > 0);

            GerstnerOcean.resetToDefaultOctaves();
            FoamSettings.set(FoamSettings.DEFAULT);
            assertFalse(spectrum.isCurrent(octaves));
            spectrum.sample(70, 51, 123.75, rest, parallel);
            assertEquals(scalar.height(), parallel.height());
            assertEquals(scalar.crestFoam(), parallel.crestFoam());
        } finally {
            FoamSettings.set(previous);
            GerstnerOcean.resetToDefaultOctaves();
        }
    }

    @Test
    @DisplayName("Wave height is bounded by the total sum of octave amplitudes")
    public void testWaveHeightBounds() {
        WaveOctave[] octaves = GerstnerOcean.getActiveOctaves();
        double maxTheoreticalAmplitude = 0.0;
        for (WaveOctave oct : octaves) {
            maxTheoreticalAmplitude += oct.amplitude;
        }

        double seaLevel = GerstnerOcean.getSeaLevel();
        double minFound = Double.MAX_VALUE;
        double maxFound = -Double.MAX_VALUE;

        // Sample across a wide spatial and temporal domain
        for (double x = -100.0; x <= 100.0; x += 17.5) {
            for (double z = -100.0; z <= 100.0; z += 17.5) {
                for (long tick = 0; tick < 200; tick += 25) {
                    float height = GerstnerOcean.getWaveHeight(x, z, tick, 0.0f);
                    minFound = Math.min(minFound, height);
                    maxFound = Math.max(maxFound, height);

                    assertTrue(height <= seaLevel + maxTheoreticalAmplitude + EPSILON,
                            "Wave peak exceeded maximum theoretical amplitude: " + height);
                    assertTrue(height >= seaLevel - maxTheoreticalAmplitude - EPSILON,
                            "Wave trough exceeded minimum theoretical amplitude: " + height);
                }
            }
        }

        assertTrue(maxFound > seaLevel + 0.5, "Ocean should produce visible swells above sea level");
        assertTrue(minFound < seaLevel - 0.5, "Ocean should produce visible troughs below sea level");
    }

    @Test
    @DisplayName("Surface normal is unit length and points generally upwards")
    public void testSurfaceNormalProperties() {
        for (double x = -50.0; x <= 50.0; x += 13.0) {
            for (double z = -50.0; z <= 50.0; z += 13.0) {
                WaveVec3 normal = GerstnerOcean.getSurfaceNormal(x, z, 42, 0.5f);

                // Check unit length: ||N|| == 1.0
                assertEquals(1.0, normal.length(), 1e-5, "Normal vector must be unit length");

                // Check upward orientation: N_y > 0 (ocean surface cannot fold completely upside down)
                assertTrue(normal.y() > 0.3, "Normal must have a dominant positive upward component: " + normal.y());
            }
        }
    }

    @Test
    @DisplayName("Surface normal is strictly orthogonal to both Tangent and Binormal")
    public void testNormalOrthogonality() {
        double t = 12.34;
        for (double x = -30.0; x <= 30.0; x += 15.0) {
            for (double z = -30.0; z <= 30.0; z += 15.0) {
                GerstnerOcean.WaveSample sample = GerstnerOcean.sampleRest(x, z, t);

                WaveVec3 N = sample.normal();
                WaveVec3 T = sample.tangent();
                WaveVec3 B = sample.binormal();

                // N dot T == 0
                double dotNT = N.dot(T);
                assertEquals(0.0, dotNT, 1e-4, "Normal must be orthogonal to Tangent (N dot T = 0)");

                // N dot B == 0
                double dotNB = N.dot(B);
                assertEquals(0.0, dotNB, 1e-4, "Normal must be orthogonal to Binormal (N dot B = 0)");
            }
        }
    }

    @Test
    @DisplayName("Fixed-point inverse solver converges to sub-millimeter accuracy within 3 iterations")
    public void testInverseSolverConvergence() {
        double time = 5.67;

        for (double targetX = -45.0; targetX <= 45.0; targetX += 15.0) {
            for (double targetZ = -45.0; targetZ <= 45.0; targetZ += 15.0) {
                // Solve for rest coordinate (x0, z0) corresponding to target (targetX, targetZ)
                double[] rest = GerstnerOcean.solveRestCoordinates(targetX, targetZ, time);

                // Forward evaluate displaced position from rest coordinate
                GerstnerOcean.WaveSample sample = GerstnerOcean.sampleRest(rest[0], rest[1], time);

                double errX = Math.abs(sample.displacedX() - targetX);
                double errZ = Math.abs(sample.displacedZ() - targetZ);

                assertTrue(errX < 1e-3, "Inverse solver X residual must be < 1mm, got: " + errX);
                assertTrue(errZ < 1e-3, "Inverse solver Z residual must be < 1mm, got: " + errZ);
            }
        }
    }

    @Test
    void inverseSolverMatchesOriginalNewtonStepsAtAndBeyondTheBoundedDomain() {
        var wave = new WaveOctave(0.8, 27.0, 1.0, 0.0, 0.25, 1.2);
        GerstnerOcean.setActiveOctaves(new WaveOctave[]{wave});

        for (double time : new double[]{12.25, 131071.0, 131073.0}) {
            for (double target : new double[]{-131073.0, -131070.0, -12.5, 0.25, 13.75, 131070.0, 131073.0}) {
                double expectedX = target;
                for (int iteration = 0; iteration < GerstnerOcean.INVERSE_ITERATIONS; iteration++) {
                    double angle = wave.waveNumber * expectedX + wave.frequency * time + wave.phaseOffset;
                    double displacement = -wave.qA * Math.sin(angle);
                    double residual = expectedX + displacement - target;
                    if (Math.abs(residual) < 1e-4) break;
                    double jacobian = 1.0 - wave.kQA * Math.cos(angle);
                    expectedX += -residual * (1.0 / jacobian);
                }
                double[] actual = GerstnerOcean.solveRestCoordinates(target, 2.0, time);
                assertEquals(Double.doubleToRawLongBits(expectedX), Double.doubleToRawLongBits(actual[0]));
                assertEquals(2.0, actual[1]);
            }
        }
    }

    @Test
    @DisplayName("Fluid orbital velocity corresponds to physical wave motion")
    public void testFluidOrbitalVelocity() {
        WaveVec3 vel = GerstnerOcean.getWaterFlowVelocity(10.0, 20.0, 100, 0.0f);
        assertNotNull(vel);

        // Flow velocities in ocean swell should be realistic (0.1 - 4.0 m/s)
        double speed = vel.length();
        assertTrue(speed > 0.0, "Fluid orbital speed should be non-zero during wave propagation");
        assertTrue(speed < 10.0, "Fluid orbital speed should remain physical and bounded (< 10 m/s)");
    }

    @Test
    @DisplayName("Weather intensity modulates wave elevation dynamically")
    public void testWeatherIntensityScaling() {
        GerstnerOcean.setWeatherIntensity(1.0);
        GerstnerOcean.WaveSample normalSample = GerstnerOcean.sampleRest(0.0, 0.0, 0.0);

        GerstnerOcean.setWeatherIntensity(2.0);
        GerstnerOcean.WaveSample stormySample = GerstnerOcean.sampleRest(0.0, 0.0, 0.0);

        double seaLevel = GerstnerOcean.getSeaLevel();
        double normalOffset = Math.abs(normalSample.displacedY() - seaLevel);
        double stormyOffset = Math.abs(stormySample.displacedY() - seaLevel);

        // At rest coordinate, y' - seaLevel = intensity * sum(A_i * cos(theta_i))
        // Hence stormy offset must scale exactly 2x with weather intensity
        assertEquals(normalOffset * 2.0, stormyOffset, 1e-4,
                "Stormy wave elevation offset should scale proportionally with weather intensity");
    }

    @Test
    @DisplayName("Octave directional spreading produces varied wave directions")
    public void testDirectionalSpreading() {
        WaveOctave[] octaves = GerstnerOcean.getActiveOctaves();
        assertEquals(8, octaves.length, "Should have 8 spectrum octaves");

        // Verify all direction vectors are unit length
        for (WaveOctave oct : octaves) {
            double len = Math.hypot(oct.dirX, oct.dirZ);
            assertEquals(1.0, len, 1e-4, "Octave direction must be normalized");
        }

        // Verify directions are not all identical (spread across angles)
        boolean hasVariation = false;
        double firstDirX = octaves[0].dirX;
        double firstDirZ = octaves[0].dirZ;
        for (int i = 1; i < octaves.length; i++) {
            if (Math.abs(octaves[i].dirX - firstDirX) > 0.05 || Math.abs(octaves[i].dirZ - firstDirZ) > 0.05) {
                hasVariation = true;
                break;
            }
        }
        assertTrue(hasVariation, "Wave octaves must possess varied directional spreading");
    }

    @Test
    @DisplayName("Steepness sum budget ceiling is strictly bounded below 1.0 to prevent self-intersection")
    public void testSteepnessSumBudgetCeiling() {
        WaveOctave[] octaves = GerstnerOcean.getActiveOctaves();
        double steepnessSum = 0.0;
        for (WaveOctave oct : octaves) {
            steepnessSum += oct.kQA;
        }

        // Must stay <= 0.40 < 1.0 to guarantee Banach contraction and gentle rounded crests without sharp spikes
        assertTrue(steepnessSum <= 0.40, "Total steepness budget sum must not exceed 0.40, got: " + steepnessSum);
        assertTrue(steepnessSum >= 0.10, "Total steepness budget should be positive for gentle rolling crests, got: " + steepnessSum);
    }

    @Test
    @DisplayName("Octaves possess randomized phase offsets eliminating origin symmetry")
    public void testPhaseOffsets() {
        WaveOctave[] octaves = GerstnerOcean.getActiveOctaves();
        boolean hasNonZeroPhase = false;
        for (WaveOctave oct : octaves) {
            if (Math.abs(oct.phaseOffset) > 1e-3) {
                hasNonZeroPhase = true;
            }
            assertTrue(oct.phaseOffset >= 0.0 && oct.phaseOffset <= 2.0 * Math.PI + 1e-4,
                    "Phase offset must be in [0, 2pi), got: " + oct.phaseOffset);
        }
        assertTrue(hasNonZeroPhase, "At least some octaves must have non-zero phase offsets");
    }

    @Test
    @DisplayName("Wind direction dynamically modulates active octave directional distribution")
    public void testWindModulation() {
        // Change wind to blow purely in -X direction
        GerstnerOcean.setWind(-1.0, 0.0);
        WaveOctave[] octaves = GerstnerOcean.getActiveOctaves();

        // Primary swell (index 0) must align closely with wind (-1, 0)
        WaveOctave primary = octaves[0];
        assertTrue(primary.dirX < -0.8, "Primary swell should align with wind direction (-1, 0), got: " + primary.dirX);

        // Reset to default
        GerstnerOcean.resetToDefaultOctaves();
    }

    @Test
    @DisplayName("Domain warping produces smooth bounded spatial coordinate perturbation")
    public void testDomainWarping() {
        double x = 42.0;
        double z = -17.0;

        double wx = GerstnerOcean.getWarpedX(x, z);
        double wz = GerstnerOcean.getWarpedZ(x, z);

        // Perturbation should be non-zero
        assertNotEquals(x, wx);
        assertNotEquals(z, wz);

        // Perturbation must be bounded by WARP_STRENGTH (8.0m)
        assertTrue(Math.abs(wx - x) <= 8.01, "Warped X deviation must be <= WARP_STRENGTH");
        assertTrue(Math.abs(wz - z) <= 8.01, "Warped Z deviation must be <= WARP_STRENGTH");
    }

    @Test
    @DisplayName("Shoreline attenuation smoothly transitions surface height to rest level without bulges")
    public void testShorelineAttenuationAndRestLevel() {
        double rest = GerstnerOcean.getRestSurfaceHeight();
        assertEquals(62.0 + 8.0 / 9.0, rest, EPSILON, "Rest surface height must equal vanilla water surface (62.889)");

        // At factor 0.0 (land / inland water), visual surface is exactly flat rest height
        double peakRaw = 65.5;
        double troughRaw = 61.2;
        assertEquals(rest, GerstnerOcean.toVisualSurfaceHeight(peakRaw, 0.0), EPSILON);
        assertEquals(rest, GerstnerOcean.toVisualSurfaceHeight(troughRaw, 0.0), EPSILON);

        // Continuous monotonic falloff: as factor drops from 1.0 to 0.0, wave displacement scales down cleanly
        float prevHeight = GerstnerOcean.toVisualSurfaceHeight(peakRaw, 1.0);
        for (double f = 0.9; f >= 0.0; f -= 0.1) {
            float h = GerstnerOcean.toVisualSurfaceHeight(peakRaw, f);
            assertTrue(h <= prevHeight + EPSILON, "Peak height must monotonically decrease towards rest level");
            assertTrue(h >= rest - EPSILON, "Wave height should not dip below rest level for positive swell");
            prevHeight = h;
        }
    }

    @Test
    @DisplayName("Damped sample returns flat water physics when factor is 0")
    public void testDampedSampleFlatAtZeroFactor() {
        GerstnerOcean.WaveSample raw = GerstnerOcean.sampleWave(100.0, -50.0, 42L, 0.0f);
        GerstnerOcean.WaveSample damped = GerstnerOcean.dampSample(raw, 0.0);

        assertEquals(GerstnerOcean.getRestSurfaceHeight(), damped.displacedY(), EPSILON);
        assertEquals(0.0, damped.normal().x(), EPSILON);
        assertEquals(1.0, damped.normal().y(), EPSILON);
        assertEquals(0.0, damped.normal().z(), EPSILON);
        assertEquals(0.0, damped.velocity().length(), EPSILON);
        assertEquals(0.0, damped.foamFactor(), EPSILON);
    }

    @Test
    @DisplayName("Fast wave height with octave limit produces stable bounded elevations")
    public void testFastHeightWithOctaveLimit() {
        assertEquals(8, GerstnerOcean.getActiveOctaveCount(), "Default active octaves count must be 8");

        double seaLevel = GerstnerOcean.getSeaLevel();
        double time = 10.0;
        long tick = 200L;
        float partial = 0.0f;

        for (double x = -60.0; x <= 60.0; x += 30.0) {
            for (double z = -60.0; z <= 60.0; z += 30.0) {
                float hFull = GerstnerOcean.getHeightFast(x, z, time, 8);
                float hTickFull = GerstnerOcean.getWaveHeightFast(x, z, tick, partial, 8);
                assertEquals(hFull, hTickFull, 1e-4, "Time and tick-based overloads must yield identical values");

                // Evaluate with varying octave limits (e.g. 1, 3, 4, 6, 8)
                float h1 = GerstnerOcean.getHeightFast(x, z, time, 1);
                float h3 = GerstnerOcean.getHeightFast(x, z, time, 3);
                float h6 = GerstnerOcean.getHeightFast(x, z, time, 6);

                // Heights should stay reasonably close to sea level within valid ocean bounds
                assertTrue(Math.abs(h1 - seaLevel) < 20.0, "Octave limit 1 must stay bounded");
                assertTrue(Math.abs(h3 - seaLevel) < 20.0, "Octave limit 3 must stay bounded");
                assertTrue(Math.abs(h6 - seaLevel) < 20.0, "Octave limit 6 must stay bounded");

                // Edge cases: 0 / negative clamped to 1, large number clamped to active octaves length
                assertEquals(h1, GerstnerOcean.getHeightFast(x, z, time, 0), EPSILON);
                assertEquals(h1, GerstnerOcean.getHeightFast(x, z, time, -5), EPSILON);
                assertEquals(hFull, GerstnerOcean.getHeightFast(x, z, time, 100), EPSILON);
            }
        }
    }

    @Test
    @DisplayName("Selective wave sharpness assigns peaked profile to primary and cross swells")
    public void testSelectiveWaveSharpness() {
        WaveOctave[] octaves = GerstnerOcean.getActiveOctaves();
        assertTrue(octaves.length >= 4, "Should have at least 4 spectrum octaves");

        // Primary swell (index 0) and cross swell (index 2) have sharpness 1.8
        assertEquals(1.8, octaves[0].sharpness, 1e-4, "Primary swell (index 0) must have sharpness 1.8");
        assertEquals(1.8, octaves[2].sharpness, 1e-4, "Cross swell (index 2) must have sharpness 1.8");

        // Secondary swell (index 1) and higher ripple octaves (index >= 3) have smooth sharpness 1.0
        assertEquals(1.0, octaves[1].sharpness, 1e-4, "Octave 1 must have smooth sharpness 1.0");
        for (int i = 3; i < octaves.length; i++) {
            assertEquals(1.0, octaves[i].sharpness, 1e-4, "Octave " + i + " must have smooth sharpness 1.0");
        }
    }

    @Test
    @DisplayName("Wave height fast evaluates peaked profiles matching sampleRest parity")
    public void testSharpWaveHeightParity() {
        double time = 15.0;
        for (double x = -30.0; x <= 30.0; x += 15.0) {
            for (double z = -30.0; z <= 30.0; z += 15.0) {
                double wx = GerstnerOcean.getWarpedX(x, z);
                double wz = GerstnerOcean.getWarpedZ(x, z);
                GerstnerOcean.WaveSample sample = GerstnerOcean.sampleRest(wx, wz, time);
                float hFast = GerstnerOcean.getHeightFast(x, z, time, 8);
                assertEquals((float) sample.displacedY(), hFast, 1e-4,
                        "sampleRest and getHeightFast must match exactly with selective sharpness");
            }
        }
    }
}
