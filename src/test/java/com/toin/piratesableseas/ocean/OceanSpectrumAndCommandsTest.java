package com.toin.piratesableseas.ocean;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated test suite for physical ocean spectrum modeling, atmospheric presets,
 * spatial distance modulation, unbounded randomness, and dispersion relation verification.
 */
public class OceanSpectrumAndCommandsTest {

    private static final double EPSILON = 1e-4;

    @BeforeEach
    public void setup() {
        GerstnerOcean.resetToDefaultOctaves();
    }

    @Test
    @DisplayName("OceanConfig builder clamps parameters to safe bounds while allowing unbounded randomness")
    public void testConfigClampingAndValidation() {
        // Test lower bounds clamping
        OceanConfig clampedLow = new OceanConfig(
                -2.0,   // heightScale -> clamp to 0.0
                -0.5,   // speedScale -> clamp to 0.1
                -1.0,   // steepnessScale -> clamp to 0.0
                -90.0,  // windAngle -> wrap to 270.0
                -10.0,  // windSpeed -> clamp to 1.0
                1,      // octaves -> clamp to 4
                -0.5,   // randomness -> clamp to 0.0 (no negative randomness)
                -10.0,  // distance -> clamp to 2.0
                12345L
        );

        assertEquals(0.0, clampedLow.heightScale(), EPSILON);
        assertEquals(0.1, clampedLow.speedScale(), EPSILON);
        assertEquals(0.0, clampedLow.steepnessScale(), EPSILON);
        assertEquals(270.0, clampedLow.windAngle(), EPSILON);
        assertEquals(1.0, clampedLow.windSpeed(), EPSILON);
        assertEquals(4, clampedLow.octaves());
        assertEquals(0.0, clampedLow.randomness(), EPSILON);
        assertEquals(2.0, clampedLow.distance(), EPSILON);

        // Test upper bounds clamping (randomness is UNBOUNDED, distance clamped to 500.0)
        OceanConfig clampedHigh = new OceanConfig(
                10.0,   // heightScale -> clamp to 5.0
                10.0,   // speedScale -> clamp to 4.0
                5.0,    // steepnessScale -> clamp to 1.5
                450.0,  // windAngle -> wrap to 90.0
                100.0,  // windSpeed -> clamp to 50.0
                32,     // octaves -> clamp to 16
                8.5,    // randomness -> PRESERVED without upper bound!
                999.0,  // distance -> clamp to 500.0
                99999L
        );

        assertEquals(5.0, clampedHigh.heightScale(), EPSILON);
        assertEquals(4.0, clampedHigh.speedScale(), EPSILON);
        assertEquals(1.5, clampedHigh.steepnessScale(), EPSILON);
        assertEquals(90.0, clampedHigh.windAngle(), EPSILON);
        assertEquals(50.0, clampedHigh.windSpeed(), EPSILON);
        assertEquals(16, clampedHigh.octaves());
        assertEquals(8.5, clampedHigh.randomness(), EPSILON, "Randomness must have no upper limit");
        assertEquals(500.0, clampedHigh.distance(), EPSILON);

        // Test sharpness scale clamping [0.5, 3.0]
        OceanConfig sharpLow = OceanConfig.DEFAULT.withSharpnessScale(0.1);
        assertEquals(0.5, sharpLow.sharpnessScale(), EPSILON, "Sharpness scale must be clamped to min 0.5");

        OceanConfig sharpHigh = OceanConfig.DEFAULT.withSharpnessScale(5.0);
        assertEquals(3.0, sharpHigh.sharpnessScale(), EPSILON, "Sharpness scale must be clamped to max 3.0");
    }

    @Test
    @DisplayName("Atmospheric presets scale in height, wind, distance, and roughness hierarchy")
    public void testAtmosphericPresets() {
        OceanConfig.Preset calm = OceanConfig.Preset.CALM;
        OceanConfig.Preset gentle = OceanConfig.Preset.GENTLE;
        OceanConfig.Preset normal = OceanConfig.Preset.NORMAL;
        OceanConfig.Preset rough = OceanConfig.Preset.ROUGH;
        OceanConfig.Preset stormy = OceanConfig.Preset.STORMY;
        OceanConfig.Preset hurricane = OceanConfig.Preset.HURRICANE;

        // Verify height progression: CALM < GENTLE < NORMAL < ROUGH < STORMY < HURRICANE
        assertTrue(calm.heightScale < gentle.heightScale);
        assertTrue(gentle.heightScale < normal.heightScale);
        assertTrue(normal.heightScale < rough.heightScale);
        assertTrue(rough.heightScale < stormy.heightScale);
        assertTrue(stormy.heightScale < hurricane.heightScale);

        // Verify wind speed progression
        assertTrue(calm.windSpeed < normal.windSpeed);
        assertTrue(normal.windSpeed < stormy.windSpeed);
        assertTrue(stormy.windSpeed < hurricane.windSpeed);

        // Verify distance progression: calmer seas have tighter waves, storm seas have broad swell distances
        assertTrue(calm.distance < normal.distance);
        assertTrue(normal.distance < hurricane.distance);

        // Verify steepness progression
        assertTrue(calm.steepnessScale < hurricane.steepnessScale);
    }

    @Test
    @DisplayName("Dispersion relation c = sqrt(g / k) holds strictly for all generated octaves")
    public void testDispersionRelationPhysics() {
        WaveOctave[] octaves = GerstnerOcean.generateOctavesFromConfig(OceanConfig.DEFAULT, 1.0);
        double g = WaveOctave.GRAVITY;

        for (int i = 0; i < octaves.length; i++) {
            WaveOctave oct = octaves[i];
            double k = (2.0 * Math.PI) / oct.wavelength;
            double expectedSpeed = Math.sqrt(g / k);

            assertEquals(expectedSpeed, oct.speed, 1e-4,
                    "Octave " + i + " phase speed must satisfy linear Airy dispersion c = sqrt(g/k)");
        }
    }

    @Test
    @DisplayName("Stokes steepness sum ceiling stays strictly below 1.0 even with high randomness")
    public void testStokesSteepnessLimitingAcrossPresetsAndHighRandomness() {
        // Check all presets
        for (OceanConfig.Preset preset : OceanConfig.Preset.values()) {
            OceanConfig cfg = preset.applyTo(OceanConfig.DEFAULT);
            WaveOctave[] octaves = GerstnerOcean.generateOctavesFromConfig(cfg, 1.0);
            double steepnessSum = 0.0;
            for (WaveOctave oct : octaves) {
                steepnessSum += oct.kQA;
            }

            assertTrue(steepnessSum < 1.0,
                    "Total steepness sum for preset " + preset + " must be strictly < 1.0, got: " + steepnessSum);
            assertTrue(steepnessSum <= 0.85,
                    "Total steepness sum should not exceed safety threshold 0.85, got: " + steepnessSum);
            assertTrue(steepnessSum >= 0.05,
                    "Total steepness sum should remain non-zero, got: " + steepnessSum);
        }

        // Check extreme unbounded randomness (e.g. randomness = 10.0)
        OceanConfig extremeRandom = OceanConfig.DEFAULT.withRandomness(10.0);
        WaveOctave[] extremeOctaves = GerstnerOcean.generateOctavesFromConfig(extremeRandom, 1.0);
        double extremeSteepness = 0.0;
        for (WaveOctave oct : extremeOctaves) {
            extremeSteepness += oct.kQA;
        }
        assertTrue(extremeSteepness < 1.0, "Steepness with extreme randomness must still be < 1.0");
    }

    @Test
    @DisplayName("Distance setting modulates the dominant swell wavelength and spectrum peak")
    public void testDistanceSettingModulatesWavelength() {
        OceanConfig shortDist = OceanConfig.DEFAULT.withDistance(16.0);
        OceanConfig longDist = OceanConfig.DEFAULT.withDistance(64.0);

        WaveOctave[] shortOctaves = GerstnerOcean.generateOctavesFromConfig(shortDist, 1.0);
        WaveOctave[] longOctaves = GerstnerOcean.generateOctavesFromConfig(longDist, 1.0);

        // Dominant swell wavelength must scale proportionally with distance
        assertTrue(shortOctaves[0].wavelength < longOctaves[0].wavelength,
                "Dominant swell wavelength should increase with distance setting");
        assertEquals(4.0, longOctaves[0].wavelength / shortOctaves[0].wavelength, 1e-2,
                "Wavelength must scale proportionally with distance (64 / 16 = 4.0x)");
    }

    @Test
    @DisplayName("Octave generation is deterministic for identical seed and varies for distinct seeds")
    public void testSeedDeterminismAndVariation() {
        OceanConfig cfgA = OceanConfig.DEFAULT.withSeed(424242L);
        OceanConfig cfgB = OceanConfig.DEFAULT.withSeed(424242L);
        OceanConfig cfgC = OceanConfig.DEFAULT.withSeed(999999L);

        WaveOctave[] octavesA = GerstnerOcean.generateOctavesFromConfig(cfgA, 1.0);
        WaveOctave[] octavesB = GerstnerOcean.generateOctavesFromConfig(cfgB, 1.0);
        WaveOctave[] octavesC = GerstnerOcean.generateOctavesFromConfig(cfgC, 1.0);

        assertEquals(octavesA.length, octavesB.length);
        for (int i = 0; i < octavesA.length; i++) {
            assertEquals(octavesA[i].amplitude, octavesB[i].amplitude, 1e-6);
            assertEquals(octavesA[i].wavelength, octavesB[i].wavelength, 1e-6);
            assertEquals(octavesA[i].phaseOffset, octavesB[i].phaseOffset, 1e-6);
            assertEquals(octavesA[i].dirX, octavesB[i].dirX, 1e-6);
            assertEquals(octavesA[i].dirZ, octavesB[i].dirZ, 1e-6);
        }

        boolean foundDifference = false;
        for (int i = 0; i < octavesA.length; i++) {
            if (Math.abs(octavesA[i].phaseOffset - octavesC[i].phaseOffset) > 1e-3) {
                foundDifference = true;
                break;
            }
        }
        assertTrue(foundDifference, "Different seeds must generate distinct stochastic phases and angles");
    }

    @Test
    @DisplayName("GerstnerOcean applyPreset and reset updates active configuration and octaves")
    public void testPresetApplicationAndReset() {
        GerstnerOcean.applyPreset(OceanConfig.Preset.STORMY);
        assertEquals(OceanConfig.Preset.STORMY.heightScale, GerstnerOcean.getConfig().heightScale(), EPSILON);
        assertEquals(OceanConfig.Preset.STORMY.windSpeed, GerstnerOcean.getConfig().windSpeed(), EPSILON);
        assertEquals(OceanConfig.Preset.STORMY.distance, GerstnerOcean.getConfig().distance(), EPSILON);

        GerstnerOcean.resetToDefaultOctaves();
        assertEquals(OceanConfig.DEFAULT.heightScale(), GerstnerOcean.getConfig().heightScale(), EPSILON);
        assertEquals(OceanConfig.DEFAULT.octaves(), GerstnerOcean.getActiveOctaves().length);
    }

    @Test
    @DisplayName("OceanConfig clamps widthScale to [0.5, 3.0] and presets provide tailored width scales")
    public void testWidthScaleClampingAndPresets() {
        OceanConfig lowWidth = OceanConfig.DEFAULT.withWidthScale(0.1);
        assertEquals(0.5, lowWidth.widthScale(), EPSILON, "widthScale must clamp to min 0.5");

        OceanConfig highWidth = OceanConfig.DEFAULT.withWidthScale(10.0);
        assertEquals(3.0, highWidth.widthScale(), EPSILON, "widthScale must clamp to max 3.0");

        // Verify presets have distinct, physically appropriate widthScale values
        assertTrue(OceanConfig.Preset.CALM.widthScale > OceanConfig.Preset.NORMAL.widthScale,
                "Calm seas must have wider base profiles than normal");
        assertTrue(OceanConfig.Preset.HURRICANE.widthScale < OceanConfig.Preset.NORMAL.widthScale,
                "Hurricane seas must have narrower base profiles (denser wave walls) than normal");
    }

    @Test
    @DisplayName("Width scaling widens the trough basin while keeping crest peak elevation and curvature invariant")
    public void testWidthScaleDecouplesBaseWidthFromCrestSharpness() {
        // Setup a single clean octave along X: A = 1.0m, L = 40m, dir = (1, 0), phaseOffset = 0
        double amp = 1.0;
        double wavelength = 40.0;
        double k = (2.0 * Math.PI) / wavelength;
        double q = 0.25 / (k * amp);

        WaveOctave octStd = new WaveOctave(amp, wavelength, 1.0, 0.0, q, 0.0, WaveOctave.calculateWidthBeta(1.0));
        WaveOctave octWide = new WaveOctave(amp, wavelength, 1.0, 0.0, q, 0.0, WaveOctave.calculateWidthBeta(2.5));

        GerstnerOcean.setSeaLevel(63.0);
        GerstnerOcean.setWeatherIntensity(1.0);

        // 1. Invariance of Crest Peak Height: at x = 0 (crest, theta = 0)
        GerstnerOcean.setActiveOctaves(new WaveOctave[] { octStd });
        double yCrestStd = GerstnerOcean.sampleRest(0.0, 0.0, 0.0).displacedY();

        GerstnerOcean.setActiveOctaves(new WaveOctave[] { octWide });
        double yCrestWide = GerstnerOcean.sampleRest(0.0, 0.0, 0.0).displacedY();

        assertEquals(63.0 + amp, yCrestStd, 1e-5, "Standard Gerstner crest must be at seaLevel + A");
        assertEquals(yCrestStd, yCrestWide, 1e-5, "Width-scaled crest peak height must be 100% identical to standard");

        // 2. Invariance of Crest Curvature: d^2 y / dx^2 at x = 0
        double dx = 0.05; // 5 cm step
        GerstnerOcean.setActiveOctaves(new WaveOctave[] { octStd });
        double yP_std = GerstnerOcean.sampleRest(dx, 0.0, 0.0).displacedY();
        double yM_std = GerstnerOcean.sampleRest(-dx, 0.0, 0.0).displacedY();
        double curvStd = (yP_std - 2.0 * yCrestStd + yM_std) / (dx * dx);

        GerstnerOcean.setActiveOctaves(new WaveOctave[] { octWide });
        double yP_wide = GerstnerOcean.sampleRest(dx, 0.0, 0.0).displacedY();
        double yM_wide = GerstnerOcean.sampleRest(-dx, 0.0, 0.0).displacedY();
        double curvWide = (yP_wide - 2.0 * yCrestWide + yM_wide) / (dx * dx);

        assertEquals(curvStd, curvWide, 0.01,
                "Crest curvature (sharpness) must remain invariant between widthScale=1.0 and widthScale=2.5");

        // 3. Widened Trough: measure horizontal span where wave elevation is in the lower 40% of the trough (y < seaLevel - 0.4*A)
        int stdTroughSamples = 0;
        int wideTroughSamples = 0;
        int totalScan = 400; // 0.1m step across one 40m wavelength
        for (int i = 0; i < totalScan; i++) {
            double x = i * 0.1;
            GerstnerOcean.setActiveOctaves(new WaveOctave[] { octStd });
            if (GerstnerOcean.sampleRest(x, 0.0, 0.0).displacedY() < 63.0 - 0.40 * amp) {
                stdTroughSamples++;
            }
            GerstnerOcean.setActiveOctaves(new WaveOctave[] { octWide });
            if (GerstnerOcean.sampleRest(x, 0.0, 0.0).displacedY() < 63.0 - 0.40 * amp) {
                wideTroughSamples++;
            }
        }

        assertTrue(wideTroughSamples > stdTroughSamples,
                "Wide wave must spend significantly more horizontal distance in the trough base (wide="
                        + wideTroughSamples + " > std=" + stdTroughSamples + ")");
    }

    @Test
    @DisplayName("Inverse rest-coordinate solver converges robustly across all valid widthScale settings")
    public void testInverseRestSolverConvergenceWithWidthScale() {
        double[] testWidths = { 0.5, 1.0, 1.8, 3.0 };

        for (double w : testWidths) {
            OceanConfig cfg = OceanConfig.DEFAULT.withWidthScale(w);
            GerstnerOcean.setConfig(cfg);

            // Test grid of world positions
            for (double wx = -60.0; wx <= 60.0; wx += 30.0) {
                for (double wz = -60.0; wz <= 60.0; wz += 30.0) {
                    double[] rest = GerstnerOcean.solveRestCoordinates(wx, wz, 12.5);
                    GerstnerOcean.WaveSample sample = GerstnerOcean.sampleRest(rest[0], rest[1], 12.5);

                    double errX = Math.abs(sample.displacedX() - wx);
                    double errZ = Math.abs(sample.displacedZ() - wz);

                    assertTrue(errX < 1e-4, "Inverse solver X residual must be < 0.1mm for width=" + w + " at " + wx + ", " + wz);
                    assertTrue(errZ < 1e-4, "Inverse solver Z residual must be < 0.1mm for width=" + w + " at " + wx + ", " + wz);
                }
            }
        }
    }
}
