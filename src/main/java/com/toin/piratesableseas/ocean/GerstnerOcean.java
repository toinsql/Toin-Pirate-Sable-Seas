package com.toin.piratesableseas.ocean;

import com.toin.piratesableseas.surf.SurfForces;
import com.toin.piratesableseas.surf.SurfWater;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Production-grade analytical Gerstner wave simulation core.
 * <p>
 * Provides mathematical single source of truth shared deterministically between
 * CPU physics (entities, boats, rigid bodies) and GPU shaders (Sodium/Iris/Vanilla).
 * <p>
 * Features:
 * <ul>
 *   <li>8-octave multi-directional Gerstner wave spectrum with realistic directional spreading.</li>
 *   <li>Deep-water dispersion relation automatically coupling wave speed to wavelength.</li>
 *   <li>Strict steepness budget ceiling preventing inverted crest loops while forming sharp peaks.</li>
 *   <li>Randomized phase offsets eliminating origin symmetry and repetitive pulse seams.</li>
 *   <li>Low-frequency 2D Simplex domain warping breaking artificial rectilinear periodicity.</li>
 *   <li>Exact analytical partial derivatives yielding exact surface normals.</li>
 *   <li>Fluid orbital flow velocities for wave drag and momentum.</li>
 *   <li>Fixed-point inverse coordinate solver for sub-millimeter visual-physical parity.</li>
 *   <li>Zero external dependencies (pure Java 21, standalone testable).</li>
 * </ul>
 */
public final class GerstnerOcean {

    public static final double DEFAULT_SEA_LEVEL = 63.0;
    public static final double WATER_SURFACE_OFFSET = 8.0 / 9.0;
    /** Exact top of a vanilla source-water block at the default sea level (water fills up to y = seaLevel - 1). */
    public static final double REST_SURFACE_LEVEL = (DEFAULT_SEA_LEVEL - 1.0) + WATER_SURFACE_OFFSET;
    public static final double TICKS_PER_SECOND = 20.0;
    public static final int INVERSE_ITERATIONS = 4;

    // Domain warping parameters
    public static final double WARP_FREQUENCY = 0.003;
    public static final double WARP_STRENGTH = 8.0;

    // Multi-directional spectrum configuration
    // Multi-directional spectrum configuration
    public static final double DEFAULT_WIND_DIR_X = Math.cos(Math.toRadians(OceanConfig.DEFAULT_WIND_ANGLE));
    public static final double DEFAULT_WIND_DIR_Z = Math.sin(Math.toRadians(OceanConfig.DEFAULT_WIND_ANGLE));
    public static final long SPECTRUM_SEED = OceanConfig.DEFAULT_SEED;
    public static final int OCTAVE_COUNT = OceanConfig.DEFAULT_OCTAVES;

    private static volatile OceanConfig currentConfig = OceanConfig.DEFAULT;

    // Physically-based multi-directional spectrum
    private static final WaveOctave[] DEFAULT_OCTAVES =
            generateOctavesFromConfig(OceanConfig.DEFAULT, 1.0);

    private static volatile WaveOctave[] activeOctaves = DEFAULT_OCTAVES;
    private static volatile double seaLevel = DEFAULT_SEA_LEVEL;
    private static volatile double weatherIntensity = 1.0; // Scales wave amplitudes during rain/storms
    private static volatile long currentWorldTime = 0L;
    private static volatile float currentPartialTick = 0.0f;

    public static long getCurrentWorldTime() {
        return currentWorldTime;
    }

    public static void setCurrentWorldTime(long time) {
        currentWorldTime = time;
    }

    public static float getCurrentPartialTick() {
        return currentPartialTick;
    }

    public static void setCurrentPartialTick(float partialTick) {
        currentPartialTick = partialTick;
    }

    private GerstnerOcean() {
        // Static utility class
    }

    /* =========================================================================
     * Configuration & Spectrum API
     * ========================================================================= */

    public static OceanConfig getConfig() {
        return currentConfig;
    }

    public static void setConfig(OceanConfig config) {
        if (config == null) return;
        currentConfig = config;
        activeOctaves = generateOctavesFromConfig(config, weatherIntensity);
    }

    public static void applyPreset(OceanConfig.Preset preset) {
        if (preset == null) return;
        setConfig(preset.applyTo(currentConfig));
    }

    public static double getSeaLevel() {
        return seaLevel;
    }

    public static void setSeaLevel(double newSeaLevel) {
        seaLevel = newSeaLevel;
    }

    public static double getWeatherIntensity() {
        return weatherIntensity;
    }

    public static void setWeatherIntensity(double intensity) {
        weatherIntensity = Math.max(0.0, intensity);
    }

    public static WaveOctave[] getActiveOctaves() {
        return activeOctaves.clone();
    }

    public static int getActiveOctaveCount() {
        return activeOctaves.length;
    }

    public static void setActiveOctaves(WaveOctave[] octaves) {
        if (octaves == null || octaves.length == 0) {
            throw new IllegalArgumentException("Octaves array cannot be null or empty");
        }
        activeOctaves = Arrays.copyOf(octaves, octaves.length);
    }

    public static void resetToDefaultOctaves() {
        currentConfig = OceanConfig.DEFAULT;
        activeOctaves = generateOctavesFromConfig(OceanConfig.DEFAULT, 1.0);
        weatherIntensity = 1.0;
        seaLevel = DEFAULT_SEA_LEVEL;
    }

    /**
     * Dynamically modulates ocean spectrum direction aligned to wind.
     */
    public static void setWind(double windDirX, double windDirZ) {
        double angleDeg = Math.toDegrees(Math.atan2(windDirZ, windDirX));
        setConfig(currentConfig.withWindAngle(angleDeg));
    }

    /**
     * Legacy adapter for octave generation.
     */
    public static WaveOctave[] generateOctaves(
            double windDirX, double windDirZ,
            double intensity,
            long seed,
            int count
    ) {
        double angleDeg = Math.toDegrees(Math.atan2(windDirZ, windDirX));
        OceanConfig cfg = currentConfig
                .withWindAngle(angleDeg)
                .withOctaves(count)
                .withSeed(seed);
        return generateOctavesFromConfig(cfg, intensity);
    }

    /**
     * Physically generates a multi-directional Gerstner wave spectrum grounded in
     * Pierson-Moskowitz spectral energy, deep-water dispersion (omega^2 = g*k),
     * frequency-dependent directional spreading, non-harmonic frequency dithering,
     * cross-swell interference, and Stokes steepness budgeting.
     */
    public static WaveOctave[] generateOctavesFromConfig(OceanConfig config, double weatherIntensity) {
        int count = config.octaves();
        long seed = config.seed();
        Random rng = new Random(seed);

        double baseAngle = Math.toRadians(config.windAngle());
        double windSpeed = config.windSpeed(); // m/s
        double randomness = config.randomness();

        // Physical Pierson-Moskowitz peak frequency: omega_p = 0.877 * g / U_10
        double g = WaveOctave.GRAVITY;
        double omegaP = Math.max(0.20, (0.877 * g) / Math.max(2.0, windSpeed));

        // Spectrum bounds: from dominant swell through wind chop down to rolling surface swells
        double minOmega = Math.max(0.20, omegaP * 0.70);
        double maxOmega = Math.min(2.45, Math.max(minOmega * 2.2, 1.8));

        // Directional spreading exponent narrows as wind speed increases (oceanography)
        double spreadNarrowing = Math.max(0.35, 1.0 - Math.min(0.65, (windSpeed - 5.0) / 40.0));

        // Spatial wavelength scale modulated smoothly by the distance setting
        double distanceScale = Math.max(0.2, config.distance() / OceanConfig.DEFAULT_DISTANCE);

        // Total steepness budget scaled by user config (capped to avoid topological fold-overs and needle spikes)
        double totalSteepnessBudget = Math.min(0.35, 0.20 * config.steepnessScale());

        double[] amplitudes = new double[count];
        double[] wavelengths = new double[count];
        double[] dirXs = new double[count];
        double[] dirZs = new double[count];
        double[] phaseOffsets = new double[count];

        for (int i = 0; i < count; i++) {
            // Fraction [0.0, 1.0] across frequency range with non-harmonic dithering
            double f = (count == 1) ? 0.0 : ((double) i / (count - 1));
            double dither = ((rng.nextDouble() - 0.5) * 0.16 * randomness);
            double fPerturbed = Math.max(0.0, Math.min(1.0, f + dither));

            // Logarithmic frequency progression: denser near peak swell, spanning to capillary ripples
            double omega = minOmega * Math.pow(maxOmega / minOmega, fPerturbed);
            double kBase = (omega * omega) / g; // deep-water dispersion relation
            double baseWavelength = (2.0 * Math.PI) / kBase;
            double wavelength = baseWavelength * distanceScale;
            // Minimum 10m wavelength prevents 1-meter grid Nyquist aliasing (eliminates horizon sawtooth spikes)
            wavelengths[i] = Math.max(10.0, wavelength);

            // Pierson-Moskowitz spectral energy density S(omega)
            // S(omega) = (alpha * g^2 / omega^5) * exp(-0.74 * (omegaP / omega)^4)
            double alpha = 0.0081;
            double expTerm = Math.exp(-0.74 * Math.pow(omegaP / omega, 4));
            double sOmega = (alpha * g * g / Math.pow(omega, 5)) * expTerm;

            // Frequency bin width dOmega
            double dOmega = (maxOmega - minOmega) / (double) count;
            double rawAmp = Math.sqrt(Math.max(1e-6, 2.0 * sOmega * dOmega));

            // Scale raw energy amplitude to game scale with user height multiplier
            double normFactor = 0.38 * (1.0 + 0.08 * (windSpeed - 10.0));
            amplitudes[i] = Math.max(0.015, rawAmp * normFactor * config.heightScale() * (0.85 + rng.nextDouble() * 0.30 * randomness));

            // Directional spreading: long swells tightly collimated, shorter waves moderately spread
            double k = (2.0 * Math.PI) / wavelengths[i];
            double spreadDeg = (6.0 + (1.0 - Math.exp(-k * 1.5)) * 24.0) * spreadNarrowing * randomness;

            // Secondary cross-swell injection: octave index 2 or 3 models distant cross-sea
            double angleOffsetDeg;
            if (i == 2 && count >= 6 && rng.nextDouble() < 0.65) {
                angleOffsetDeg = 24.0 * (rng.nextBoolean() ? 1.0 : -1.0) * randomness;
            } else if (i == 3 && count >= 8 && rng.nextDouble() < 0.40) {
                angleOffsetDeg = -20.0 * randomness;
            } else {
                angleOffsetDeg = (rng.nextDouble() - 0.5) * 2.0 * spreadDeg;
            }

            double octaveAngle = baseAngle + Math.toRadians(angleOffsetDeg);
            dirXs[i] = Math.cos(octaveAngle);
            dirZs[i] = Math.sin(octaveAngle);

            // Stochastic phase offset in [0, 2*PI)
            phaseOffsets[i] = rng.nextDouble() * Math.PI * 2.0;
        }

        // Distribute steepness budget: dominant swells sharper, ripples softer
        double weightSum = 0.0;
        double[] weights = new double[count];
        for (int i = 0; i < count; i++) {
            weights[i] = Math.max(0.15, 1.0 - (i * 0.055));
            weightSum += weights[i];
        }

        WaveOctave[] result = new WaveOctave[count];
        double widthBeta = WaveOctave.calculateWidthBeta(config.widthScale());
        for (int i = 0; i < count; i++) {
            double octaveBudget = totalSteepnessBudget * (weights[i] / weightSum);
            double k = (2.0 * Math.PI) / wavelengths[i];
            // Q = octaveBudget / (k * A) ensures k * Q * A == octaveBudget exactly
            double q = octaveBudget / Math.max(1e-4, k * amplitudes[i]);

            // Selective wave sharpness: primary swell (i=0) and cross swell (i=2) are peaked; others smooth
            double sharpness;
            if (i == 0 || i == 2) {
                double rawSharpness = 1.8 * config.sharpnessScale();
                sharpness = Math.min(2.8, Math.max(1.0, rawSharpness));
            } else {
                sharpness = 1.0;
            }

            result[i] = new WaveOctave(amplitudes[i], wavelengths[i], dirXs[i], dirZs[i], q, phaseOffsets[i], widthBeta, sharpness);
        }

        return result;
    }

    /**
     * Warps world X coordinate using low-frequency 2D noise to break artificial rectilinear periodicity.
     */
    public static double getWarpedX(double x, double z) {
        return x + OceanNoise.noise2D(x * WARP_FREQUENCY, z * WARP_FREQUENCY) * WARP_STRENGTH;
    }

    /**
     * Warps world Z coordinate using low-frequency 2D noise with offset origin.
     */
    public static double getWarpedZ(double x, double z) {
        return z + OceanNoise.noise2D(x * WARP_FREQUENCY + 100.0, z * WARP_FREQUENCY + 100.0) * WARP_STRENGTH;
    }

    /* =========================================================================
     * Core Mathematical Evaluation (Direct Rest Coordinates)
     * ========================================================================= */

    /**
     * Internal container for displaced position, derivatives, and orbital velocity.
     */
    /**
     * Internal container for displaced position, derivatives, orbital velocity, and foam factor.
     */
    public record WaveSample(
            double displacedX,
            double displacedY,
            double displacedZ,
            WaveVec3 normal,
            WaveVec3 tangent,
            WaveVec3 binormal,
            WaveVec3 velocity,
            double jacobian,
            double foamFactor
    ) {
        public WaveSample(
                double displacedX,
                double displacedY,
                double displacedZ,
                WaveVec3 normal,
                WaveVec3 tangent,
                WaveVec3 binormal,
                WaveVec3 velocity
        ) {
            this(displacedX, displacedY, displacedZ, normal, tangent, binormal, velocity, 1.0, 0.0);
        }

        public WaveSample withAddedHeight(double addedY) {
            return new WaveSample(
                    displacedX,
                    displacedY + addedY,
                    displacedZ,
                    normal,
                    tangent,
                    binormal,
                    velocity,
                    jacobian,
                    foamFactor
            );
        }
    }

    /**
     * Evaluates Gerstner wave displacement, normal, velocity, and foam factor directly at rest coordinate (x, z).
     *
     * @param x Rest coordinate X
     * @param z Rest coordinate Z
     * @param t Time in seconds
     * @return Full wave sample data at (x, z)
     */
    public static WaveSample sampleRest(double x, double z, double t) {
        return sampleRest(x,z,t,RegionalSea.at(x,z));
    }

    private static WaveSample sampleRest(double x,double z,double t,RegionalSea.Band region) {
        WaveOctave[] octaves = region==null?activeOctaves:region.waves;
        double intensity = weatherIntensity;
        double speedMultiplier = (region==null?currentConfig:region.config).speedScale();
        double effT = t * speedMultiplier;

        double dispX = 0.0;
        double dispZ = 0.0;
        double dispY = seaLevel;

        // Partial derivative sums:
        // dX/dx, dX/dz, dZ/dx, dZ/dz, dY/dx, dY/dz
        double dX_dx_sum = 0.0;
        double dX_dz_sum = 0.0;
        double dZ_dz_sum = 0.0;
        double dY_dx_sum = 0.0;
        double dY_dz_sum = 0.0;

        // Orbital flow velocities (dP/dt)
        double velX = 0.0;
        double velY = 0.0;
        double velZ = 0.0;

        for (int i = 0; i < octaves.length; i++) {
            WaveOctave oct = octaves[i];
            double a = oct.amplitude * intensity;
            double qa = oct.qA * intensity;
            double ka = oct.kA * intensity;
            double kqa = oct.kQA * intensity;
            double aW = oct.aOmega * intensity;
            double qaW = oct.qaOmega * intensity;

            // Phase theta = k * (D dot P) + omega * (t * speedScale) + phaseOffset
            double theta = oct.waveNumber * (oct.dirX * x + oct.dirZ * z) + oct.frequency * effT + oct.phaseOffset;
            double sinTheta, cosTheta, mFactor;
            if (Math.abs(oct.widthBeta) > 1e-5) {
                double sinRaw = Math.sin(theta);
                double cosRaw = Math.cos(theta);
                // Asymmetric phase warping: widens base/trough without altering crest curvature or peak
                double thetaStar = theta + oct.widthBeta * sinRaw * (1.0 - cosRaw);
                sinTheta = Math.sin(thetaStar);
                cosTheta = Math.cos(thetaStar);
                // Exact analytical phase derivative d(theta*)/d(theta) via cos(2*theta) = 2*cos^2(theta) - 1
                double cos2Theta = 2.0 * cosRaw * cosRaw - 1.0;
                mFactor = 1.0 + oct.widthBeta * (cosRaw - cos2Theta);
            } else {
                sinTheta = Math.sin(theta);
                cosTheta = Math.cos(theta);
                mFactor = 1.0;
            }

            double cosSharp;
            double sharpDeriv;
            if (oct.sharpness > 1.001) {
                cosSharp = WaveProfileMath.peakedCos(cosTheta, oct.sharpness);
                sharpDeriv = WaveProfileMath.peakedDerivativeFactor(cosTheta, oct.sharpness);
            } else {
                cosSharp = cosTheta;
                sharpDeriv = 1.0;
            }

            // Gerstner displacements:
            // x' = x - sum(Q * A * D_x * sin(theta*))
            // z' = z - sum(Q * A * D_z * sin(theta*))
            // y' = seaLevel + sum(A * cosSharp)
            dispX -= qa * oct.dirX * sinTheta;
            dispZ -= qa * oct.dirZ * sinTheta;
            dispY += a * cosSharp;

            // Partial derivatives scaled by phase derivative mFactor
            double cosFactor = kqa * cosTheta * mFactor;
            dX_dx_sum += cosFactor * oct.dirX * oct.dirX;
            dX_dz_sum += cosFactor * oct.dirX * oct.dirZ; // same as dZ/dx
            dZ_dz_sum += cosFactor * oct.dirZ * oct.dirZ;

            double sinFactor = ka * sinTheta * mFactor * sharpDeriv;
            dY_dx_sum += sinFactor * oct.dirX;
            dY_dz_sum += sinFactor * oct.dirZ;

            // Fluid orbital velocity (dP/dt) scaled by mFactor
            velX -= qaW * oct.dirX * cosTheta * mFactor * speedMultiplier;
            velZ -= qaW * oct.dirZ * cosTheta * mFactor * speedMultiplier;
            velY -= aW * sinTheta * mFactor * speedMultiplier * sharpDeriv;
        }

        // Tangent vector T = dP/dx
        double tx = 1.0 - dX_dx_sum;
        double ty = -dY_dx_sum;
        double tz = -dX_dz_sum;
        WaveVec3 tangent = new WaveVec3(tx, ty, tz);

        // Binormal vector B = dP/dz
        double bx = -dX_dz_sum;
        double by = -dY_dz_sum;
        double bz = 1.0 - dZ_dz_sum;
        WaveVec3 binormal = new WaveVec3(bx, by, bz);

        // Surface normal N = B x T (unnormalized, pointing upward)
        // (B_y * T_z - B_z * T_y, B_z * T_x - B_x * T_z, B_x * T_y - B_y * T_x)
        double nx = by * tz - bz * ty;
        double ny = bz * tx - bx * tz;
        double nz = bx * ty - by * tx;

        double nLen = Math.sqrt(nx * nx + ny * ny + nz * nz);
        WaveVec3 normal;
        if (nLen < 1e-9) {
            normal = WaveVec3.UP;
        } else {
            double inv = 1.0 / nLen;
            normal = new WaveVec3(nx * inv, ny * inv, nz * inv);
        }

        // Analytical Jacobian determinant of horizontal displacement mapping:
        // J = (1 - dX/dx) * (1 - dZ/dz) - (dX/dz)^2
        double jXX = 1.0 - dX_dx_sum;
        double jZZ = 1.0 - dZ_dz_sum;
        double jXZ = -dX_dz_sum;
        double jacobian = jXX * jZZ - (jXZ * jXZ);

        double foamFactor = crestFoamFactor(x, z, t, dispY, jacobian, intensity);

        return new WaveSample(
                x + dispX,
                dispY,
                z + dispZ,
                normal,
                tangent.normalize(),
                binormal.normalize(),
                new WaveVec3(velX, velY, velZ),
                jacobian,
                foamFactor
        );
    }

    private static double crestFoamFactor(double x, double z, double t, double dispY, double jacobian, double intensity) {
        FoamSettings settings = FoamSettings.get();
        return crestFoamFactor(x, z, t, dispY, jacobian, intensity, seaLevel, settings);
    }

    private static double crestFoamFactor(double x, double z, double t, double dispY, double jacobian,
            double intensity, double waterLevel, FoamSettings fs) {
        // Realistic breaking crest foam factor:
        // Foam forms on elevated, compressed wave crests, modulated by 2D simplex noise clumps
        // so it appears and disappears randomly on specific places, increasing when waves are high or strong.
        double heightAboveSea = dispY - waterLevel;
        double minCrestHeight = 0.08 * Math.max(0.5, intensity);

        if (heightAboveSea > minCrestHeight && jacobian < 0.985 && intensity > 0.05) {
            double comp = Math.min(1.0, (0.985 - jacobian) / 0.10);
            // Foam quantity per wave height (heightGain scales how fast foam builds with crest height)
            double hFactor = Math.min(2.0, fs.heightGain() * (heightAboveSea - minCrestHeight) / (0.45 * Math.max(0.5, intensity)));
            // Stochastic clump mask: creates organic, wandering whitecap patches instead of uniform ridges.
            // spacing = distance between patches; concentration raises the cutoff so foam gathers in fewer, denser patches.
            double freq = 1.0 / fs.spacing();
            double clump = OceanNoise.noise2D(x * freq, z * freq + t * 0.03);
            double threshold = -0.10 + 0.70 * fs.concentration();
            if (clump > threshold) {
                double clumpFactor = Math.min(1.0, (clump - threshold) / (0.80 - threshold));
                return Math.min(1.0, comp * hFactor * clumpFactor * (0.90 + 0.40 * intensity));
            }
        }
        return 0.0;
    }

    /* =========================================================================
     * Inverse Coordinate Mapping (World -> Rest Coordinates)
     * ========================================================================= */

    /**
     * Solves for the rest coordinate (x0, z0) corresponding to a world horizontal coordinate (worldX, worldZ)
     * using fixed-point iteration: P_0 = P_world - DeltaP(P_0).
     * <p>
     * Because Gerstner steepness is bounded (sum(Q * k * A) < 1.0), this mapping is a strict
     * Banach contraction that converges exponentially in 2-3 iterations with error &lt; 0.1 mm.
     */
    public static double[] solveRestCoordinates(double worldX, double worldZ, double t) {
        double[] out = new double[2];
        solveRestCoordinates(worldX, worldZ, t, out);
        return out;
    }

    /** Allocation-free inverse mapping for render sampling. */
    public static void solveRestCoordinates(double worldX, double worldZ, double t, double[] out) {
        solveRestCoordinates(worldX, worldZ, t, out, null, 0);
    }

    private static void solveRestCoordinates(double worldX, double worldZ, double t, double[] out,
            MeshSample sample, int foamOctaves) {
        solveRestCoordinates(worldX, worldZ, t, out, sample, foamOctaves,
                activeOctaves, weatherIntensity, currentConfig.speedScale(), null);
    }

    private static final ThreadLocal<NewtonResidualBound> NEWTON_BOUND =
            ThreadLocal.withInitial(NewtonResidualBound::new);
    private static final double NEWTON_COORDINATE_LIMIT = 131072.0;
    private static final double NEWTON_TIME_LIMIT = 131072.0;

    private static final class NewtonResidualBound {
        private WaveOctave[] octaves;
        private double curvature;

        double forOctaves(WaveOctave[] current) {
            if (octaves == current) return curvature;
            octaves = current;
            double weight = 0.0, secondDerivative = 0.0;
            for (WaveOctave wave : current) {
                if (!(Math.abs(wave.widthBeta) <= 1e-5 && Math.abs(wave.waveNumber) <= 8
                        && Math.abs(wave.frequency) <= 32 && Math.abs(wave.phaseOffset) <= 16
                        && Math.abs(wave.dirX) <= 1 && Math.abs(wave.dirZ) <= 1)) {
                    return curvature = Double.POSITIVE_INFINITY;
                }
                double amplitude = Math.abs(wave.qA);
                weight += amplitude;
                secondDerivative += amplitude * wave.waveNumber * wave.waveNumber;
            }
            return curvature = weight <= 32 ? secondDerivative : Double.POSITIVE_INFINITY;
        }
    }

    private static void solveRestCoordinates(double worldX, double worldZ, double t, double[] out,
            MeshSample sample, int foamOctaves, WaveOctave[] octaves, double intensity, double speedMultiplier,
            MeshSpectrum spectrum) {
        double x0 = worldX;
        double z0 = worldZ;

        double effT = t * speedMultiplier;
        double curvature = Math.abs(effT) <= NEWTON_TIME_LIMIT && intensity >= 0 && intensity <= 2
                ? NEWTON_BOUND.get().forOctaves(octaves) * intensity : Double.POSITIVE_INFINITY;
        var crestConfig=spectrum==null?currentConfig:spectrum.config;
        if(sample!=null && octaves!=(spectrum==null?activeOctaves:spectrum.octaves)) {
            var region=RegionalSea.at(worldX,worldZ);
            if(region!=null) crestConfig=region.config;
        }
        double crestHeightScale = sample == null ? 0.0 : crestConfig.heightScale();
        boolean sampleCrest = crestHeightScale > 1e-5 && intensity > 0.05;
        if (sampleCrest && foamOctaves < octaves.length) {
            double j = sampleForwardMesh(worldX, worldZ, t, foamOctaves, 0, null,octaves,intensity,speedMultiplier,seaLevel);
            sample.crestFoam = crestFoamFromJacobian(j, crestHeightScale);
            sampleCrest = false;
        }

        for (int iter = 0; iter < INVERSE_ITERATIONS; iter++) {
            double dispX = 0.0;
            double dispZ = 0.0;
            double dX_dx = 0.0;
            double dX_dz = 0.0;
            double dZ_dz = 0.0;

            for (int i = 0; i < octaves.length; i++) {
                WaveOctave oct = octaves[i];
                double qa = oct.qA * intensity;
                double kqa = oct.kQA * intensity;
                double theta = oct.waveNumber * (oct.dirX * x0 + oct.dirZ * z0) + oct.frequency * effT + oct.phaseOffset;

                double sinTheta, cosTheta, mFactor;
                if (Math.abs(oct.widthBeta) > 1e-5) {
                    double sinRaw = Math.sin(theta);
                    double cosRaw = Math.cos(theta);
                    double thetaStar = theta + oct.widthBeta * sinRaw * (1.0 - cosRaw);
                    sinTheta = Math.sin(thetaStar);
                    cosTheta = Math.cos(thetaStar);
                    double cos2Theta = 2.0 * cosRaw * cosRaw - 1.0;
                    mFactor = 1.0 + oct.widthBeta * (cosRaw - cos2Theta);
                } else {
                    sinTheta = Math.sin(theta);
                    cosTheta = Math.cos(theta);
                    mFactor = 1.0;
                }

                dispX -= qa * oct.dirX * sinTheta;
                dispZ -= qa * oct.dirZ * sinTheta;

                double cosFactor = kqa * cosTheta * mFactor;
                dX_dx -= cosFactor * oct.dirX * oct.dirX;
                dX_dz -= cosFactor * oct.dirX * oct.dirZ;
                dZ_dz -= cosFactor * oct.dirZ * oct.dirZ;
            }

            // The first pass already evaluates the display foam's Jacobian before inverse displacement.
            if (iter == 0 && sampleCrest) {
                double j = (1.0 + dX_dx) * (1.0 + dZ_dz) - (dX_dz * dX_dz);
                sample.crestFoam = crestFoamFromJacobian(j, crestHeightScale, spectrum,crestConfig);
            }

            // Residual F = P0 + disp(P0) - Pworld
            double rx = x0 + dispX - worldX;
            double rz = z0 + dispZ - worldZ;

            if (Math.abs(rx) < 1e-4 && Math.abs(rz) < 1e-4) {
                break;
            }

            // Jacobian matrix J = dF/dP0:
            // J_11 = 1 + d(dispX)/dx0 = 1 + dX_dx
            // J_12 = d(dispX)/dz0 = dX_dz
            // J_21 = d(dispZ)/dx0 = dX_dz
            // J_22 = 1 + d(dispZ)/dz0 = 1 + dZ_dz
            double j11 = 1.0 + dX_dx;
            double j12 = dX_dz;
            double j22 = 1.0 + dZ_dz;
            double det = j11 * j22 - j12 * j12;

            if (Math.abs(det) > 1e-6) {
                // Newton-Raphson 2x2 step: delta = - J^{-1} * R
                double invDet = 1.0 / det;
                double deltaX = -(j22 * rx - j12 * rz) * invDet;
                double deltaZ = -(-j12 * rx + j11 * rz) * invDet;
                x0 += deltaX;
                z0 += deltaZ;

                double step = Math.abs(deltaX) + Math.abs(deltaZ);
                if (Double.isFinite(curvature) && iter + 1 < INVERSE_ITERATIONS && step < 0.125
                        && Math.max(Math.abs(x0), Math.abs(z0)) <= NEWTON_COORDINATE_LIMIT - 1
                        && Math.max(Math.abs(worldX), Math.abs(worldZ)) <= NEWTON_COORDINATE_LIMIT - 1) {
                    // Bound the next original residual using the same displacement Jacobian and a
                    // uniform bound on the second derivative along the step. Reserve 1e-5 for the
                    // roundoff of both evaluations on the bounded domain above.
                    double remainder = 0.5 * curvature * step * step;
                    double linearX = rx + j11 * deltaX + j12 * deltaZ;
                    double linearZ = rz + j12 * deltaX + j22 * deltaZ;
                    if (Math.max(Math.abs(linearX), Math.abs(linearZ)) + remainder < 9e-5) {
                        break;
                    }
                }
            } else {
                // Picard fixed-point fallback
                x0 = worldX - dispX;
                z0 = worldZ - dispZ;
            }
        }

        out[0] = x0;
        out[1] = z0;
    }

    /* =========================================================================
     * Public Required API Methods
     * ========================================================================= */

    /**
     * Evaluates sea surface wave elevation at world position (x, z).
     *
     * @param x           World X coordinate
     * @param z           World Z coordinate
     * @param worldTime   Minecraft world time in ticks
     * @param partialTick Sub-tick interpolation factor [0.0, 1.0]
     * @return Wave elevation y' at world coordinate (x, z)
     */
    public static float getWaveHeight(double x, double z, long worldTime, float partialTick) {
        return getWaveHeightNoAlloc(x, z, worldTime, partialTick, SCALAR_REST.get());
    }

    /**
     * Convenience overload for integer game tick queries.
     */
    public static double getWaveHeight(double x, double z, long worldTime) {
        return getWaveHeight(x, z, worldTime, currentPartialTick);
    }

    /** Upper bound for waves from every octave, including the strongest possible crest. */
    public static double maxVisualSwell() {
        double amplitude = 0.0;
        for (WaveOctave octave : activeOctaves) amplitude += octave.amplitude;
        double intensity = weatherIntensity;
        return smoothSwell(amplitude * intensity, intensity);
    }

    /**
     * Smoothly computes wave swell elevation above base water level.
     * Replaces hard trough clipping with a C^1 continuous soft curve, completely eliminating
     * flattened bottom kinks, derivative discontinuities, and spiky residual peaks.
     */
    public static double smoothSwell(double rawHeightAboveSea, double intensity) {
        double val = rawHeightAboveSea + 0.6 * intensity;
        double eps = 0.25;
        return 0.5 * (val + Math.sqrt(val * val + eps * eps));
    }

    /**
     * Unified visual surface elevation: guarantees wave troughs rest cleanly at sea level
     * and crests undulate smoothly upwards. Shared identically across renderer, boat physics,
     * and player hydrodynamic checks to guarantee zero phase delay or desync.
     */
    public static float getVisualSurfaceHeight(double x, double z, long worldTime, float partialTick) {
        return getVisualSurfaceHeight(getClientLevelSafely(), x, z, worldTime, partialTick);
    }

    /**
     * Convenience overload for visual surface elevation using current client partialTick.
     */
    public static float getVisualSurfaceHeight(double x, double z, long worldTime) {
        return getVisualSurfaceHeight(x, z, worldTime, currentPartialTick);
    }

    /**
     * Physics Mod depth attenuation factor [0.0, 1.0].
     * Adapts ProxyOceanLayer warpFunction: surface wave influence tapers to zero with depth,
     * so that deep water is calm and realistic.
     */
    public static double getDepthWarp(double y) {
        double distance = y - seaLevel;
        double halfHeight = Math.max(1.0, currentConfig.heightScale() * 4.0);
        return 1.0 - Math.max(0.0, Math.min(1.0, (Math.abs(distance) - 1.0) / halfHeight));
    }

    /**
     * Adapts Physics Mod calculateWaveNormal and calculateWaveForce with depth attenuation.
     * Evaluates the 3D surface normal and horizontal wave force acting on a body at (x, y, z).
     */
    public static WaveVec3 getWaveForce(double x, double y, double z, long worldTime, float partialTick) {
        WaveVec3 normal = getSurfaceNormal(x, z, worldTime, partialTick);
        double depthWarp = getDepthWarp(y);
        return new WaveVec3(normal.x() * depthWarp * 3.5, normal.y(), normal.z() * depthWarp * 3.5);
    }

    public static WaveVec3 getWaveForce(double x, double y, double z, long worldTime) {
        return getWaveForce(x, y, z, worldTime, 0.0f);
    }

    /**
     * Ultra-fast visual surface elevation query for server physics calculations and multi-point probes.
     * Evaluates wave elevation without multi-step Newton-Raphson inverse iteration to eliminate server lag.
     */
    public static float getVisualSurfaceHeightFast(double x, double z, long worldTime, float partialTick) {
        return getVisualSurfaceHeightFast(getClientLevelSafely(), x, z, worldTime, partialTick);
    }

    public static float getVisualSurfaceHeightFast(double x, double z, long worldTime) {
        return getVisualSurfaceHeightFast(x, z, worldTime, currentPartialTick);
    }

    /**
     * Converts a raw displaced Y elevation directly into final visual surface elevation
     * using the unified swell function (full open-ocean amplitude).
     */
    public static float toVisualSurfaceHeight(double rawDisplacedY) {
        return toVisualSurfaceHeight(rawDisplacedY, 1.0);
    }


    /**
     * Fast approximation of wave height without inverse iteration.
     * Suitable for non-critical ambient queries (e.g. ambient particles, far LOD).
     */
    public static float getWaveHeightFast(double x, double z, long worldTime, float partialTick) {
        double t = (worldTime + partialTick) / TICKS_PER_SECOND;
        return getHeightFast(x, z, t, Integer.MAX_VALUE);
    }

    /**
     * Fast approximation of wave height evaluating only the first {@code octaveLimit} octaves
     * (the largest wavelengths / primary swells).
     * Distant visual LOD optimization: avoids inverse iteration solver and derivative sums.
     */
    public static float getHeightFast(double x, double z, double time, int octaveLimit) {
        double wx = getWarpedX(x, z);
        double wz = getWarpedZ(x, z);
        var region=RegionalSea.at(x,z);
        return (float) (region==null?getHeightAtRest(wx,wz,time,octaveLimit):
                getHeightAtRest(wx,wz,time,octaveLimit,region.waves,weatherIntensity,region.config.speedScale(),seaLevel));
    }

    /** Full inverse-mapped height without allocating a WaveSample, vectors or rest array. */
    public static float getWaveHeightNoAlloc(double x, double z, long worldTime, float partialTick, double[] rest) {
        return (float) getInverseHeight(x, z, worldTime, partialTick, rest);
    }

    private static double getInverseHeight(double x, double z, long worldTime, float partialTick, double[] rest) {
        double time = (worldTime + partialTick) / TICKS_PER_SECOND;
        var region=RegionalSea.at(x,z);
        if(region!=null) {
            solveRestCoordinates(getWarpedX(x,z),getWarpedZ(x,z),time,rest,null,0,
                    region.waves,weatherIntensity,region.config.speedScale(),null);
            return getHeightAtRest(rest[0],rest[1],time,Integer.MAX_VALUE,region.waves,weatherIntensity,region.config.speedScale(),seaLevel);
        }
        solveRestCoordinates(getWarpedX(x, z), getWarpedZ(x, z), time, rest);
        return getHeightAtRest(rest[0], rest[1], time, Integer.MAX_VALUE);
    }

    private static double getHeightAtRest(double wx, double wz, double time, int octaveLimit) {
        return getHeightAtRest(wx, wz, time, octaveLimit, activeOctaves, weatherIntensity, currentConfig.speedScale(), seaLevel);
    }

    private static double getHeightAtRest(double wx, double wz, double time, int octaveLimit, WaveOctave[] octaves,
            double intensity, double speedMultiplier, double waterLevel) {
        double effT = time * speedMultiplier;

        double dispY = waterLevel;
        int limit = Math.min(octaves.length, Math.max(1, octaveLimit));
        for (int i = 0; i < limit; i++) {
            WaveOctave oct = octaves[i];
            double a = oct.amplitude * intensity;
            double theta = oct.waveNumber * (oct.dirX * wx + oct.dirZ * wz) + oct.frequency * effT + oct.phaseOffset;
            double cosTheta;
            if (Math.abs(oct.widthBeta) > 1e-5) {
                double sinRaw = Math.sin(theta);
                double cosRaw = Math.cos(theta);
                double thetaStar = theta + oct.widthBeta * sinRaw * (1.0 - cosRaw);
                cosTheta = Math.cos(thetaStar);
            } else {
                cosTheta = Math.cos(theta);
            }
            if (oct.sharpness > 1.001) {
                cosTheta = WaveProfileMath.peakedCos(cosTheta, oct.sharpness);
            }
            dispY += a * cosTheta;
        }
        return dispY;
    }

    /**
     * Fast approximation of wave height with an octave limit for game tick / partial tick queries.
     */
    public static float getWaveHeightFast(double x, double z, long worldTime, float partialTick, int octaveLimit) {
        double t = (worldTime + partialTick) / TICKS_PER_SECOND;
        return getHeightFast(x, z, t, octaveLimit);
    }

    /**
     * Evaluates the horizontal-displacement Jacobian determinant J of the Gerstner sum over the first
     * {@code octaveLimit} octaves at world position (x, z) and time {@code time}.
     * Returns 1.0 on flat/calm water; values &lt; 1.0 indicate fluid compression / surface folding.
     */
    public static double getJacobianFast(double x, double z, double time, int octaveLimit) {
        return computeJacobianFast(x, z, time, octaveLimit);
    }

    private static double computeJacobianFast(double x, double z, double time, int octaveLimit) {
        if (weatherIntensity <= 1e-5) {
            return 1.0;
        }
        return sampleForwardMesh(getWarpedX(x, z), getWarpedZ(x, z), time, octaveLimit, 0, null);
    }

    /** A render-thread scratch result for a vertex height and its analytic crest foam. */
    public static final class MeshSample {
        private float height;
        private float crestFoam;

        public float height() { return height; }
        public float crestFoam() { return crestFoam; }

        public void set(float nextHeight, float nextCrestFoam) {
            height = nextHeight;
            crestFoam = nextCrestFoam;
        }
    }

    /** Immutable ambient inputs for independent samples of the near mesh. */
    public static final class MeshSpectrum {
        private final WaveOctave[] octaves = activeOctaves;
        private final Object regions = RegionalSea.snapshot();
        private final OceanConfig config = currentConfig;
        private final FoamSettings foam = FoamSettings.get();
        private final double intensity = weatherIntensity;
        private final double waterLevel = seaLevel;

        public boolean isCurrent(int foamOctaves) {
            return regions == RegionalSea.snapshot() && foamOctaves == octaves.length && octaves == activeOctaves && config == currentConfig
                    && foam == FoamSettings.get() && intensity == weatherIntensity && waterLevel == seaLevel;
        }

        public void sampleOuter(double x, double z, double time, int heightOctaves, int foamOctaves, MeshSample out) {
            var region=RegionalSea.at(x,z);
            var config=region==null?this.config:region.config;
            var octaves=region==null?this.octaves:region.waves;
            double wx = getWarpedX(x, z), wz = getWarpedZ(x, z);
            double heightScale = config.heightScale();
            if (heightScale <= 1e-5 || intensity <= 0.05) {
                out.height = (float) getHeightAtRest(wx, wz, time, heightOctaves, octaves, intensity,
                        config.speedScale(), waterLevel);
                out.crestFoam = 0.0f;
                return;
            }
            double j = sampleForwardMesh(wx, wz, time, region==null?foamOctaves:octaves.length, Math.max(1, heightOctaves), out,
                    octaves, intensity, config.speedScale(), waterLevel);
            out.crestFoam = crestFoamFromJacobian(j, heightScale, this,config);
        }

        public void sample(double x, double z, double time, double[] rest, MeshSample out) {
            var region=RegionalSea.at(x,z);
            var config=region==null?this.config:region.config;
            var octaves=region==null?this.octaves:region.waves;
            out.crestFoam = 0.0f;
            solveRestCoordinates(getWarpedX(x, z), getWarpedZ(x, z), time, rest, out, octaves.length,
                    octaves, intensity, config.speedScale(), this);
            out.height = (float) getHeightAtRest(rest[0], rest[1], time, Integer.MAX_VALUE,
                    octaves, intensity, config.speedScale(), waterLevel);
        }
    }

    public static void sampleNearMesh(double x, double z, double time, int foamOctaves,
            double[] rest, MeshSample sample) {
        double wx = getWarpedX(x, z), wz = getWarpedZ(x, z);
        sample.crestFoam = 0.0f;
        var region=RegionalSea.at(x,z);
        if(region!=null) {
            solveRestCoordinates(wx,wz,time,rest,sample,region.waves.length,region.waves,weatherIntensity,region.config.speedScale(),null);
            sample.height=(float)getHeightAtRest(rest[0],rest[1],time,Integer.MAX_VALUE,region.waves,weatherIntensity,region.config.speedScale(),seaLevel);
            return;
        }
        solveRestCoordinates(wx, wz, time, rest, sample, foamOctaves);
        sample.height = (float) getHeightAtRest(rest[0], rest[1], time, Integer.MAX_VALUE);
    }

    public static void sampleOuterMesh(double x, double z, double time, int heightOctaves,
            int foamOctaves, MeshSample sample) {
        double wx = getWarpedX(x, z), wz = getWarpedZ(x, z);
        var region=RegionalSea.at(x,z);
        if(region!=null) {
            double j=sampleForwardMesh(wx,wz,time,region.waves.length,Math.max(1,heightOctaves),sample,
                    region.waves,weatherIntensity,region.config.speedScale(),seaLevel);
            sample.crestFoam=crestFoamFromJacobian(j,region.config.heightScale(),null,region.config);
            return;
        }
        double heightScale = currentConfig.heightScale();
        if (heightScale <= 1e-5 || weatherIntensity <= 0.05) {
            sample.height = (float) getHeightAtRest(wx, wz, time, heightOctaves);
            sample.crestFoam = 0.0f;
            return;
        }
        double j = sampleForwardMesh(wx, wz, time, foamOctaves, Math.max(1, heightOctaves), sample);
        sample.crestFoam = crestFoamFromJacobian(j, heightScale);
    }

    private static double sampleForwardMesh(double wx, double wz, double time, int foamOctaves,
            int heightOctaves, MeshSample sample) {
        return sampleForwardMesh(wx, wz, time, foamOctaves, heightOctaves, sample,
                activeOctaves, weatherIntensity, currentConfig.speedScale(), seaLevel);
    }

    private static double sampleForwardMesh(double wx, double wz, double time, int foamOctaves,
            int heightOctaves, MeshSample sample, WaveOctave[] octaves, double intensity,
            double speedMultiplier, double waterLevel) {
        double effT = time * speedMultiplier;
        double height = waterLevel;
        double dX_dx_sum = 0.0;
        double dX_dz_sum = 0.0;
        double dZ_dz_sum = 0.0;

        int foamLimit = Math.min(octaves.length, Math.max(1, foamOctaves));
        int heightLimit = Math.min(octaves.length, heightOctaves);
        int limit = Math.max(foamLimit, heightLimit);
        for (int i = 0; i < limit; i++) {
            WaveOctave oct = octaves[i];
            double theta = oct.waveNumber * (oct.dirX * wx + oct.dirZ * wz) + oct.frequency * effT + oct.phaseOffset;
            double cosTheta, mFactor;
            if (Math.abs(oct.widthBeta) > 1e-5) {
                double sinRaw = Math.sin(theta);
                double cosRaw = Math.cos(theta);
                double thetaStar = theta + oct.widthBeta * sinRaw * (1.0 - cosRaw);
                cosTheta = Math.cos(thetaStar);
                double cos2Theta = 2.0 * cosRaw * cosRaw - 1.0;
                mFactor = 1.0 + oct.widthBeta * (cosRaw - cos2Theta);
            } else {
                cosTheta = Math.cos(theta);
                mFactor = 1.0;
            }

            if (i < heightLimit) {
                double crest = oct.sharpness > 1.001 ? WaveProfileMath.peakedCos(cosTheta, oct.sharpness) : cosTheta;
                height += (oct.amplitude * intensity) * crest;
            }
            if (i < foamLimit) {
                double cosFactor = (oct.kQA * intensity) * cosTheta * mFactor;
                dX_dx_sum += cosFactor * oct.dirX * oct.dirX;
                dX_dz_sum += cosFactor * oct.dirX * oct.dirZ;
                dZ_dz_sum += cosFactor * oct.dirZ * oct.dirZ;
            }
        }

        if (sample != null) sample.height = (float) height;
        double jXX = 1.0 - dX_dx_sum;
        double jZZ = 1.0 - dZ_dz_sum;
        double jXZ = -dX_dz_sum;
        return jXX * jZZ - (jXZ * jXZ);
    }

    private static double smoothstep(double edge0, double edge1, double x) {
        if (Math.abs(edge1 - edge0) < 1e-9) {
            return x <= edge1 ? 1.0 : 0.0;
        }
        double t = Math.max(0.0, Math.min(1.0, (x - edge0) / (edge1 - edge0)));
        return t * t * (3.0 - 2.0 * t);
    }

    /**
     * Evaluates analytic crest foam in [0.0, 1.0] independent of {@link FoamField}, suitable for
     * mid-to-far LOD rings (Rings 1 and 2) or particle spawning without spatial grid bounds.
     * <p>
     * Uses the horizontal-displacement Jacobian determinant J = (1 - dX/dx)(1 - dZ/dz) - (dX/dz)^2
     * over the first {@code octaveLimit} octaves, mapping compression to foam via smoothstep(jMax, jMin, J)
     * and scaling with weather intensity, steepness, and heightScale.
     *
     * @param x           World X coordinate
     * @param z           World Z coordinate
     * @param time        Time in seconds
     * @param octaveLimit Maximum number of octaves to evaluate
     * @return Foam intensity in [0.0, 1.0], zero on calm water or when heightScale = 0
     */
    public static float getCrestFoam(double x, double z, double time, int octaveLimit) {
        var region=RegionalSea.at(x,z);
        if(region!=null) {
            double j=sampleForwardMesh(getWarpedX(x,z),getWarpedZ(x,z),time,octaveLimit,0,null,
                    region.waves,weatherIntensity,region.config.speedScale(),seaLevel);
            return crestFoamFromJacobian(j,region.config.heightScale(),null,region.config);
        }
        double heightScale = currentConfig.heightScale();
        if (heightScale <= 1e-5 || weatherIntensity <= 0.05) {
            return 0.0f;
        }

        return crestFoamFromJacobian(computeJacobianFast(x, z, time, octaveLimit), heightScale);
    }

    private static float crestFoamFromJacobian(double j, double heightScale) {
        return crestFoamFromJacobian(j, heightScale, null);
    }

    private static float crestFoamFromJacobian(double j, double heightScale, MeshSpectrum spectrum) {
        return crestFoamFromJacobian(j,heightScale,spectrum,spectrum==null?currentConfig:spectrum.config);
    }

    private static float crestFoamFromJacobian(double j, double heightScale, MeshSpectrum spectrum,OceanConfig config) {
        double jMax = 0.985;
        double jMin = 0.850;
        double foam = smoothstep(jMax, jMin, j);
        if (foam <= 0.0) {
            return 0.0f;
        }

        // Weather, steepness, and height scaling so storms produce richer foam
        FoamSettings fs = spectrum == null ? FoamSettings.get() : spectrum.foam;
        double weather = spectrum == null ? weatherIntensity : spectrum.intensity;
        double steepness = config.steepnessScale();
        double stormScale = (0.90 + 0.40 * weather) * steepness
                * Math.min(2.0, heightScale) * fs.strength();
        return (float) Math.max(0.0, Math.min(1.0, foam * stormScale));
    }

    /**
     * Convenience overload for world time and partial tick queries.
     */
    public static float getCrestFoam(double x, double z, long worldTime, float partialTick, int octaveLimit) {
        double t = (worldTime + partialTick) / TICKS_PER_SECOND;
        return getCrestFoam(x, z, t, octaveLimit);
    }

    /**
     * Evaluates exact surface normal at world coordinate (x, z).
     *
     * @param x           World X coordinate
     * @param z           World Z coordinate
     * @param worldTime   Minecraft world time in ticks
     * @param partialTick Sub-tick interpolation factor [0.0, 1.0]
     * @return Normalized surface normal vector N = normalize(B x T)
     */
    public static WaveVec3 getSurfaceNormal(double x, double z, long worldTime, float partialTick) {
        return dampedSample(getClientLevelSafely(), x, z, worldTime, partialTick).normal();
    }

    /**
     * Convenience overload for integer game tick normal queries.
     */
    public static WaveVec3 getSurfaceNormal(double x, double z, long worldTime) {
        return getSurfaceNormal(x, z, worldTime, 0.0f);
    }

    /**
     * Computes the surface slope angle in degrees from horizontal (0° = flat, 90° = vertical wall)
     * from a normalized surface normal vector.
     *
     * @param normal Normalized surface normal vector
     * @return Slope angle in degrees [0.0, 90.0]
     */
    public static double getSlopeAngleDegrees(WaveVec3 normal) {
        if (normal == null) return 0.0;
        double ny = Math.max(-1.0, Math.min(1.0, normal.y()));
        return Math.toDegrees(Math.acos(ny));
    }


    /**
     * Evaluates fluid orbital flow velocity at world coordinate (x, z).
     *
     * @param x           World X coordinate
     * @param z           World Z coordinate
     * @param worldTime   Minecraft world time in ticks
     * @param partialTick Sub-tick interpolation factor [0.0, 1.0]
     * @return Water flow velocity vector in meters per second (blocks/sec)
     */
    public static WaveVec3 getWaterFlowVelocity(double x, double z, long worldTime, float partialTick) {
        return dampedSample(getClientLevelSafely(), x, z, worldTime, partialTick).velocity();
    }

    /**
     * Convenience method returning full wave state in a single call.
     * Evaluates domain warping (Part 5) and solves exact rest coordinates via fixed-point iteration.
     */
    public static WaveSample sampleWave(double x, double z, long worldTime, float partialTick) {
        double wx = getWarpedX(x, z);
        double wz = getWarpedZ(x, z);
        double t = (worldTime + partialTick) / TICKS_PER_SECOND;
        return regionalSample(x,z,wx,wz,t);
    }

    /**
     * Evaluates pure ambient Gerstner wave state WITHOUT Kelvin wake displacements.
     * Essential for physics integration (ships, boats) to prevent self-referential oscillations.
     */
    public static WaveSample sampleWaveRaw(double x, double z, long worldTime, float partialTick) {
        double wx = getWarpedX(x, z);
        double wz = getWarpedZ(x, z);
        double t = (worldTime + partialTick) / TICKS_PER_SECOND;
        return regionalSample(x,z,wx,wz,t);
    }

    /**
     * Evaluates pure ambient wave elevation without wake displacement.
     */
    public static float getWaveHeightRaw(double x, double z, long worldTime, float partialTick) {
        return getWaveHeight(x, z, worldTime, partialTick);
    }

    /**
     * Evaluates pure ambient visual surface elevation without wake displacement.
     */
    public static float getVisualSurfaceHeightRaw(double x, double z, long worldTime, float partialTick) {
        return getVisualSurfaceHeightRaw(getClientLevelSafely(), x, z, worldTime, partialTick);
    }

    /**
     * Evaluates full wave state without domain warping.
     */
    public static WaveSample sampleWaveUnwarped(double x, double z, long worldTime, float partialTick) {
        double t = (worldTime + partialTick) / TICKS_PER_SECOND;
        return regionalSample(x,z,x,z,t);
    }

    private static WaveSample regionalSample(double x,double z,double wx,double wz,double t) {
        var region=RegionalSea.at(x,z);
        double[] rest=SCALAR_REST.get();
        if(region==null) solveRestCoordinates(wx,wz,t,rest);
        else solveRestCoordinates(wx,wz,t,rest,null,0,region.waves,weatherIntensity,region.config.speedScale(),null);
        return sampleRest(rest[0],rest[1],t,region);
    }

    /**
     * Evaluates the wave foam factor [0.0, 1.0] derived from the Jacobian determinant
     * of the Gerstner horizontal displacement field at world coordinate (x, z).
     * Naturally peaks at sharp breaking crests where surface folding occurs.
     */
    public static double getFoamFactor(double x, double z, long worldTime) {
        return sampleFoamFactor(x, z, worldTime, getWaveFactor(getClientLevelSafely(), x, z));
    }

    private static final ThreadLocal<double[]> SCALAR_REST = ThreadLocal.withInitial(() -> new double[2]);

    static double sampleFoamFactor(double x, double z, long worldTime, float factor) {
        if (factor <= 0.0f) return 0.0;
        return sampleAmbientFoamFactor(x, z, worldTime) * Math.min(1.0, factor);
    }

    private static double sampleAmbientFoamFactor(double x, double z, long worldTime) {
        var region=RegionalSea.at(x,z);
        if(region!=null) return sampleAmbientFoamSnapshot(x,z,worldTime,region.waves,region.config,weatherIntensity,seaLevel,FoamSettings.get());
        // Match the partial-tick time conversion in sampleWave, including its float rounding.
        double t = (float) worldTime / TICKS_PER_SECOND;
        double[] rest = SCALAR_REST.get();
        solveRestCoordinates(getWarpedX(x, z), getWarpedZ(x, z), t, rest);
        return computeAmbientFoam(rest, t, activeOctaves, weatherIntensity, currentConfig.speedScale(), seaLevel, null);
    }

    private static double sampleAmbientFoamSnapshot(double x, double z, long worldTime, WaveOctave[] octaves,
            OceanConfig config, double intensity, double waterLevel, FoamSettings settings) {
        double t = (float) worldTime / TICKS_PER_SECOND;
        double[] rest = SCALAR_REST.get();
        var region=RegionalSea.at(x,z);
        if(region!=null) {octaves=region.waves;config=region.config;}
        solveRestCoordinates(getWarpedX(x, z), getWarpedZ(x, z), t, rest, null, 0,
                octaves, intensity, config.speedScale(), null);
        return computeAmbientFoam(rest, t, octaves, intensity, config.speedScale(), waterLevel, settings);
    }

    private static double computeAmbientFoam(double[] rest, double t, WaveOctave[] octaves, double intensity,
            double speedMultiplier, double waterLevel, FoamSettings settings) {
        // dampedSample retains the ambient foam factor even when a coastal contribution is present.
        // Only the elevation and horizontal Jacobian from sampleRest contribute to that scalar.
        double rx = rest[0];
        double rz = rest[1];
        double effT = t * speedMultiplier;
        double dispY = waterLevel;
        double dX_dx_sum = 0.0;
        double dX_dz_sum = 0.0;
        double dZ_dz_sum = 0.0;

        for (WaveOctave oct : octaves) {
            double theta = oct.waveNumber * (oct.dirX * rx + oct.dirZ * rz) + oct.frequency * effT + oct.phaseOffset;
            double cosTheta;
            double mFactor = 1.0;
            if (Math.abs(oct.widthBeta) > 1e-5) {
                double sinRaw = Math.sin(theta);
                double cosRaw = Math.cos(theta);
                double thetaStar = theta + oct.widthBeta * sinRaw * (1.0 - cosRaw);
                cosTheta = Math.cos(thetaStar);
                double cos2Theta = 2.0 * cosRaw * cosRaw - 1.0;
                mFactor = 1.0 + oct.widthBeta * (cosRaw - cos2Theta);
            } else {
                cosTheta = Math.cos(theta);
            }

            double cosSharp = oct.sharpness > 1.001 ? WaveProfileMath.peakedCos(cosTheta, oct.sharpness) : cosTheta;
            dispY += (oct.amplitude * intensity) * cosSharp;

            double cosFactor = (oct.kQA * intensity) * cosTheta * mFactor;
            dX_dx_sum += cosFactor * oct.dirX * oct.dirX;
            dX_dz_sum += cosFactor * oct.dirX * oct.dirZ;
            dZ_dz_sum += cosFactor * oct.dirZ * oct.dirZ;
        }

        double jXX = 1.0 - dX_dx_sum;
        double jZZ = 1.0 - dZ_dz_sum;
        double jXZ = -dX_dz_sum;
        double jacobian = jXX * jZZ - (jXZ * jXZ);
        return settings == null
                ? crestFoamFactor(rx, rz, t, dispY, jacobian, intensity)
                : crestFoamFactor(rx, rz, t, dispY, jacobian, intensity, waterLevel, settings);
    }

    /** Whole-tick spectrum samples, independent of the current frame's shoreline damping. */
    static final class FoamGridSource {
        private static final int SIZE = FoamField.GRID_SIZE;
        private static final int MIN_PARALLEL_SAMPLES = 1024;
        private final long[] positions = new long[SIZE * SIZE];
        private final double[] samples = new double[positions.length];
        private final int[] rowTotals = new int[SIZE];
        private long tick;
        private WaveOctave[] octaves;
        private OceanConfig config;
        private Object regions;
        private FoamSettings settings;
        private double intensity;
        private double waterLevel;
        boolean prepare(long worldTime) {
            WaveOctave[] currentOctaves = activeOctaves;
            OceanConfig oceanConfig = currentConfig;
            FoamSettings foamSettings = FoamSettings.get();
            double weather = weatherIntensity;
            double level = seaLevel;
            Object snapshot=RegionalSea.snapshot();
            boolean sameSpectrum = regions==snapshot && octaves == currentOctaves && config == oceanConfig
                    && settings == foamSettings && intensity == weather && waterLevel == level;
            if (sameSpectrum && worldTime == tick) return false;
            Arrays.fill(samples, Double.NaN);
            tick = worldTime;
            octaves = currentOctaves;
            regions=snapshot;
            config = oceanConfig;
            settings = foamSettings;
            intensity = weather;
            waterLevel = level;
            return true;
        }

        double sample(int x, int z, float factor) {
            if (factor <= 0.0f) return 0.0;
            int index = cacheIndex(x, z);
            long position = cachePosition(x, z);
            double foam = samples[index];
            if (positions[index] != position || Double.isNaN(foam)) {
                foam = sampleAmbientFoamFactor(x, z, tick);
                positions[index] = position;
                samples[index] = foam;
            }
            return foam * Math.min(1.0, factor);
        }

        void fillCurrentTick(int originX, int originZ, float[][] factors) {
            int total = 0;
            for (int row = 0; row < SIZE; row++) {
                for (float factor : factors[row]) if (!(factor <= 0.0f)) total++;
                rowTotals[row] = total;
            }
            if (total < MIN_PARALLEL_SAMPLES) return;
            int rows = 1;
            while (rowTotals[rows - 1] < total / 2) rows++;
            int split = rows;
            // Each grid row maps to a distinct cache row, even across negative coordinates.
            OceanSamplingWorker.runPair(() -> fillRows(originX, originZ, factors, 0, split),
                    () -> fillRows(originX, originZ, factors, split, SIZE));
            // A changed spectrum invalidates both halves before the renderer uses them.
            prepare(tick);
        }

        void fillRows(int originX, int originZ, float[][] factors, int start, int end) {
            for (int row = start; row < end; row++) {
                int x = originX + row;
                for (int col = 0; col < SIZE; col++) {
                    if (factors[row][col] <= 0.0f) continue;
                    int z = originZ + col;
                    int index = cacheIndex(x, z);
                    samples[index] = sampleAmbientFoamSnapshot(x, z, tick, octaves, config, intensity, waterLevel, settings);
                    positions[index] = cachePosition(x, z);
                }
            }
        }

        private static long cachePosition(int x, int z) {
            return ((long) x << 32) | (z & 0xFFFFFFFFL);
        }

        private static int cacheIndex(int x, int z) {
            return Math.floorMod(x, SIZE) * SIZE + Math.floorMod(z, SIZE);
        }
    }

    /**
     * Evaluates the Jacobian determinant of the Gerstner displacement field at world coordinate (x, z).
     * Values &lt; 1.0 indicate fluid compression / surface folding.
     */
    public static double getJacobian(double x, double z, long worldTime) {
        return dampedSample(getClientLevelSafely(), x, z, worldTime, 0.0f).jacobian();
    }

    /* =========================================================================
     * Environment-aware API (shoreline damping + inland-water filtering)
     * ========================================================================= */

    /** Wave activity below this factor is treated as "still vanilla water". */
    public static final double MIN_ACTIVE_FACTOR = 0.02;

    /** Shared final coastal contribution; geometry lookup only, with caller-owned output. */
    public static void sampleCoastalSurface(Level level, double x, double z, long worldTime, float partialTick, double[] out) {
        CoastalWaveField.sample(level, x, z, worldTime + (double) partialTick,
                0.75 * currentConfig.heightScale() * weatherIntensity, currentConfig.speedScale(), out);
    }

    /** Exact vertical position of a flat vanilla source-water surface at the configured sea level. */
    public static double getRestSurfaceHeight() {
        return (seaLevel - 1.0) + WATER_SURFACE_OFFSET;
    }

    /**
     * Wave amplitude factor in [0, 1] at (x, z): 1 = open ocean, smoothly fading to 0 towards land
     * and 0 in lakes, rivers, swamps and flooded caves. A null level means "unrestricted" (1.0).
     */
    public static float getWaveFactor(Level level, double x, double z) {
        if (level == null) {
            return 1.0f;
        }
        return OceanEnvironment.getWaveFactor(level, x, z);
    }

    /** True when real ocean waves exist at (x, z); false means plain vanilla (still) water or land. */
    public static boolean isWaveColumn(Level level, double x, double z) {
        return getSurfaceActivity(level, x, z) > MIN_ACTIVE_FACTOR;
    }

    public static float getSurfaceActivity(Level level, double x, double z) {
        return Math.max(getWaveFactor(level, x, z), SurfWater.activity(level, x, z));
    }

    /** Converts a raw Gerstner elevation into the final surface height, scaled by the shoreline factor. */
    public static float toVisualSurfaceHeight(double rawDisplacedY, double factor) {
        return toVisualSurfaceHeight(rawDisplacedY, factor, 0.0);
    }

    /** M1/M12 attenuate the ambient surface; coastal data already includes authoritative M12. */
    public static float toVisualSurfaceHeight(double rawDisplacedY, double factor, double coastalHeight) {
        if (factor <= 0.0) {
            return (float) (getRestSurfaceHeight() + coastalHeight);
        }
        double swell = smoothSwell(rawDisplacedY - seaLevel, weatherIntensity);
        return (float) (getRestSurfaceHeight() + swell * Math.min(1.0, factor) + coastalHeight);
    }

    public static float getVisualSurfaceHeight(Level level, double x, double z, long worldTime, float partialTick) {
        float factor = getWaveFactor(level, x, z);
        double raw = factor <= 0.0f ? seaLevel : getWaveHeight(x, z, worldTime, partialTick);
        return toVisualSurfaceHeight(raw, factor, SurfWater.height(level, x, z, worldTime, partialTick)) + (float) SeaSwell.height(level, x, z, worldTime + (double) partialTick) * factor;
    }

    public static float getVisualSurfaceHeightFast(Level level, double x, double z, long worldTime, float partialTick) {
        float factor = getWaveFactor(level, x, z);
        double raw = factor <= 0.0f ? seaLevel : getWaveHeightFast(x, z, worldTime, partialTick);
        return toVisualSurfaceHeight(raw, factor, SurfWater.height(level, x, z, worldTime, partialTick)) + (float) SeaSwell.height(level, x, z, worldTime + (double) partialTick) * factor;
    }

    public static float getVisualSurfaceHeightRaw(Level level, double x, double z, long worldTime, float partialTick) {
        return getVisualSurfaceHeight(level, x, z, worldTime, partialTick);
    }

    /** Height of the damped physics sample, including full precision before shoreline attenuation. */
    public static float getDampedHeight(double x, double z, long worldTime, float partialTick, double factor) {
        double raw = factor <= 0.0 ? seaLevel : getInverseHeight(x, z, worldTime, partialTick, SCALAR_REST.get());
        return toVisualSurfaceHeight(raw, factor);
    }

    public static WaveVec3 getSurfaceNormal(Level level, double x, double z, long worldTime, float partialTick) {
        return SurfForces.normal(level, x, z, worldTime, partialTick, dampedSample(level, x, z, worldTime, partialTick).normal());
    }

    public static WaveVec3 getWaterFlowVelocity(Level level, double x, double z, long worldTime, float partialTick) {
        return SurfForces.flow(level, x, z, worldTime, partialTick, dampedSample(level, x, z, worldTime, partialTick).velocity());
    }

    /**
     * Full physics sample at (x, z) with shoreline/inland damping applied. {@code displacedY()} of the
     * returned sample is already the FINAL height of the ocean surface, and normal/velocity/foam are scaled by
     * the same factor, so physics and rendering always agree. The surf of a beach comes on top: {@link SurfWater}.
     */
    public static WaveSample dampedSample(Level level, double x, double z, long worldTime, float partialTick) {
        return dampedSample(level, x, z, worldTime, partialTick, getWaveFactor(level, x, z));
    }

    /** The same for a caller that already knows how much of the waves gets there. */
    public static WaveSample dampedSample(Level level, double x, double z, long worldTime, float partialTick, float factor) {
        return factor <= 0.0f ? flatSample(x, z) : SeaSwell.lift(dampSample(sampleWave(x, z, worldTime, partialTick), factor), level, x, z, worldTime + (double) partialTick, factor);
    }

    /** Same as {@link #dampedSample} but evaluates the ambient wave at the supplied fractional time. */
    public static WaveSample dampSample(WaveSample raw, double factor) {
        double f = Math.max(0.0, Math.min(1.0, factor));
        double height = toVisualSurfaceHeight(raw.displacedY(), f);
        WaveVec3 n = raw.normal();
        double nx = n.x() * f;
        double nz = n.z() * f;
        double ny = 1.0 + (n.y() - 1.0) * f;
        double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
        WaveVec3 normal = len > 1e-9 ? new WaveVec3(nx / len, ny / len, nz / len) : WaveVec3.UP;
        return new WaveSample(
                raw.displacedX(),
                height,
                raw.displacedZ(),
                normal,
                raw.tangent(),
                raw.binormal(),
                raw.velocity().scale(f),
                1.0 + (raw.jacobian() - 1.0) * f,
                raw.foamFactor() * f
        );
    }

    /** A perfectly still vanilla water surface sample. */
    public static WaveSample flatSample(double x, double z) {
        return new WaveSample(
                x,
                getRestSurfaceHeight(),
                z,
                WaveVec3.UP,
                new WaveVec3(1.0, 0.0, 0.0),
                new WaveVec3(0.0, 0.0, 1.0),
                WaveVec3.ZERO,
                1.0,
                0.0
        );
    }

    static Level getClientLevelSafely() {
        return net.neoforged.fml.loading.FMLEnvironment.dist == net.neoforged.api.distmarker.Dist.CLIENT ? ClientLevelAccess.get() : null;
    }

    private static final class ClientLevelAccess {
        static Level get() {
            try {
                net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
                return (mc != null) ? mc.level : null;
            } catch (Throwable ignored) { return null; }
        }
    }
}
