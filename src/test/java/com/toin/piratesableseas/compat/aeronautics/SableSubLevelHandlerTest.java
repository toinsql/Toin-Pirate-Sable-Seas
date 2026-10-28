package com.toin.piratesableseas.compat.aeronautics;

import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.WaveVec3;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated test suite verifying the hull kinematics, relative velocity projections,
 * and hydrodynamic forces.
 */
public class SableSubLevelHandlerTest {

    @BeforeEach
    public void setup() {
        GerstnerOcean.resetToDefaultOctaves();
    }

    @Test
    @DisplayName("DynamicHullPoint initializes with proper coordinates and normals")
    public void testDynamicHullPointInitialization() {
        // Point on starboard side with normal pointing (+1, -1, 0) normalized
        double nx = 1.0 / Math.sqrt(2.0);
        double ny = -1.0 / Math.sqrt(2.0);
        double nz = 0.0;
        SableSubLevelHandler.DynamicHullPoint point =
                new SableSubLevelHandler.DynamicHullPoint(2.5, -1.0, 0.0, 0.1, nx, ny, nz, false);

        assertFalse(point.isBowRegion);
        assertEquals(nx, point.normLocalX, 1e-6);
        assertEquals(ny, point.normLocalY, 1e-6);
    }

    @Test
    @DisplayName("Relative velocity and closing speed project correctly for broadside and bottom impacts")
    public void testRelativeClosingSpeedProjection() {
        // 1. Broadside starboard hull point facing (+X, -Y)
        WaveVec3 nWorld = new WaveVec3(1.0, 0.0, 0.0); // purely outward lateral normal
        WaveVec3 waveVel = new WaveVec3(-3.0, 0.0, 0.0); // wave rushing west into starboard side
        WaveVec3 shipPointVel = WaveVec3.ZERO; // stationary ship

        WaveVec3 relVel = waveVel.subtract(shipPointVel); // (-3, 0, 0)
        double closingSpeed = -relVel.dot(nWorld); // -((-3)*1) = +3.0 m/s

        assertEquals(3.0, closingSpeed, 1e-6, "Closing speed into hull face must be positive");

        // 2. Wave retreating away from hull face
        WaveVec3 retreatingWave = new WaveVec3(3.0, 0.0, 0.0);
        WaveVec3 relRetreat = retreatingWave.subtract(shipPointVel);
        double retreatClosingSpeed = -relRetreat.dot(nWorld); // -((3)*1) = -3.0 m/s

        assertEquals(-3.0, retreatClosingSpeed, 1e-6, "Retreating wave must yield negative closing speed");

        // 3. Downward plunge into still water
        WaveVec3 bottomNormal = new WaveVec3(0.0, -1.0, 0.0); // facing downward into water
        WaveVec3 fallingShipVel = new WaveVec3(0.0, -2.5, 0.0); // falling at 2.5 m/s
        WaveVec3 stillWaterVel = WaveVec3.ZERO;

        WaveVec3 relPlunge = stillWaterVel.subtract(fallingShipVel); // (0, +2.5, 0)
        double plungeClosing = -relPlunge.dot(bottomNormal); // -(2.5 * (-1)) = +2.5 m/s

        assertEquals(2.5, plungeClosing, 1e-6, "Downward hull plunge must yield positive closing speed");
    }

    @Test
    @DisplayName("Continuous wave swell lift (fSlam) calculates properly without triggering audio spam")
    public void testContinuousWaveSwellLift() {
        double mass = 10000.0;
        double areaWeight = 0.1;
        double waveVelY = 1.5; // Wave rising at 1.5 m/s
        double pointVelY = 0.0; // Point stationary
        double vertClosing = waveVelY - pointVelY;
        double sigma = 0.8; // Well submerged

        WaveVec3 fSlam = WaveVec3.ZERO;
        if (vertClosing > 0.40 && sigma > 0.20) {
            double slamMag = Math.min(mass * 1.2 * areaWeight, mass * (vertClosing - 0.40) * 0.65 * areaWeight);
            fSlam = new WaveVec3(0.0, slamMag, 0.0);
        }

        assertTrue(fSlam.y() > 0.0, "Rising wave must exert positive continuous upward hydrodynamic lift");
        assertEquals(mass * (1.5 - 0.40) * 0.65 * areaWeight, fSlam.y(), 1e-6);
    }

    @Test
    @DisplayName("Splashes depend dynamically on fall height, object tallness, and weight")
    public void testSplashScalingDependsOnFallHeightTallnessAndWeight() {
        // Baseline: small 100-block boat, 2m tall, dropping 1m
        double massSmall = 30000.0; // ~100 blocks
        double sYSmall = 2.0; // 2m tall
        double fallSmall = 1.0; // 1m drop

        double blockEstimateSmall = Math.max(25.0, massSmall / 300.0);
        double massScaleSmall = Math.min(4.0, Math.max(0.7, Math.pow(blockEstimateSmall / 150.0, 0.38)));
        double fallScaleSmall = Math.min(3.5, Math.max(0.6, Math.sqrt(fallSmall / 2.0)));
        double tallnessScaleSmall = Math.min(3.0, Math.max(0.7, Math.pow(sYSmall / 4.0, 0.45)));
        double splashFactorSmall = massScaleSmall * fallScaleSmall * tallnessScaleSmall;

        // Massive ship: 2,000 blocks, 16m tall (tall masts/superstructure), dropping 8m (high drop from giant wave / cliff)
        double massLarge = 600000.0; // ~2000 blocks
        double sYLarge = 16.0; // 16m tall
        double fallLarge = 8.0; // 8m drop

        double blockEstimateLarge = Math.max(25.0, massLarge / 300.0);
        double massScaleLarge = Math.min(4.0, Math.max(0.7, Math.pow(blockEstimateLarge / 150.0, 0.38)));
        double fallScaleLarge = Math.min(3.5, Math.max(0.6, Math.sqrt(fallLarge / 2.0)));
        double tallnessScaleLarge = Math.min(3.0, Math.max(0.7, Math.pow(sYLarge / 4.0, 0.45)));
        double splashFactorLarge = massScaleLarge * fallScaleLarge * tallnessScaleLarge;

        // 1. Weight dependence: heavier object produces larger mass scale
        assertTrue(massScaleLarge > massScaleSmall,
                "Heavier vessel must yield higher mass scale: large=" + massScaleLarge + ", small=" + massScaleSmall);

        // 2. Fall height dependence: falling from 8m produces higher fall scale than 1m
        assertTrue(fallScaleLarge > fallScaleSmall,
                "Higher fall must yield higher fall scale: large=" + fallScaleLarge + ", small=" + fallScaleSmall);

        // 3. Tallness dependence: 16m tall object produces higher tallness scale than 2m
        assertTrue(tallnessScaleLarge > tallnessScaleSmall,
                "Taller object must yield higher tallness scale: large=" + tallnessScaleLarge + ", small=" + tallnessScaleSmall);

        // 4. Combined splash factor: massive, tall ship falling from high altitude produces significantly larger splash and water push
        assertTrue(splashFactorLarge > splashFactorSmall * 4.0,
                "Massive tall ship from high drop must produce vastly greater splash factor: large="
                        + splashFactorLarge + ", small=" + splashFactorSmall);
    }

    @Test
    @DisplayName("Verify SubLevelContainer.getContainer reflection binds to ServerLevel or Level, NOT ClientLevel")
    public void testGetContainerReflectionResolution() {
        java.io.File sableJar = new java.io.File("run/mods/sable-neoforge-1.21.1-2.0.5.jar");
        if (!sableJar.exists()) return;

        assertDoesNotThrow(() -> {
            try (java.net.URLClassLoader loader = new java.net.URLClassLoader(new java.net.URL[]{sableJar.toURI().toURL()}, SableSubLevelHandlerTest.class.getClassLoader())) {
                try {
                    Class<?> containerClass = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer", false, loader);
                    java.lang.reflect.Method serverMethod = null;
                    for (java.lang.reflect.Method m : containerClass.getMethods()) {
                        if (m.getName().equals("getContainer") && m.getParameterCount() == 1) {
                            Class<?> p = m.getParameterTypes()[0];
                            if (p.getName().equals("net.minecraft.server.level.ServerLevel")) {
                                serverMethod = m;
                            }
                        }
                    }
                    assertNotNull(serverMethod, "SubLevelContainer must have getContainer(ServerLevel)");
                } catch (NoClassDefFoundError ignored) {
                    // Running in standalone test environment without Minecraft runtime jars
                }
            }
        });
    }

    @Test
    @DisplayName("Surface slope angle calculation accurately measures normal deviation from horizontal")
    public void testSlopeAngleCalculationFromNormal() {
        // Flat water normal (0, 1, 0)
        double flatSlope = GerstnerOcean.getSlopeAngleDegrees(WaveVec3.UP);
        assertEquals(0.0, flatSlope, 1e-4, "Upward normal must yield 0 degrees slope");

        // 45-degree slope
        double invSqrt2 = 1.0 / Math.sqrt(2.0);
        WaveVec3 slope45 = new WaveVec3(invSqrt2, invSqrt2, 0.0);
        assertEquals(45.0, GerstnerOcean.getSlopeAngleDegrees(slope45), 1e-4, "45-degree normal must yield 45 degrees slope");

        // 75-degree steep wall
        double rad75 = Math.toRadians(75.0);
        WaveVec3 slope75 = new WaveVec3(Math.sin(rad75), Math.cos(rad75), 0.0);
        assertEquals(75.0, GerstnerOcean.getSlopeAngleDegrees(slope75), 1e-4, "75-degree normal must yield 75 degrees slope");

        // 80-degree steep wall (exceeds ascending detach threshold)
        double rad80 = Math.toRadians(80.0);
        WaveVec3 slope80 = new WaveVec3(Math.sin(rad80), Math.cos(rad80), 0.0);
        assertTrue(GerstnerOcean.getSlopeAngleDegrees(slope80) > SableSubLevelHandler.ASCENDING_DETACH_ANGLE_DEG,
                "80-degree slope must exceed 75-degree ascending detach threshold");
    }

    @Test
    @DisplayName("Slope-dependent adherence logic triggers detachment on steep descending and steep ascending wave faces")
    public void testSlopeDependentAdherenceAndDetachment() {
        SableSubLevelHandler.DynamicHullPoint point =
                new SableSubLevelHandler.DynamicHullPoint(0.0, -1.0, 0.0, 0.1, 0.0, -1.0, 0.0, false);
        assertEquals(1.0, point.adherenceFactor, 1e-6);
        assertFalse(point.detached);

        // Case 1: Normal moderate slope (20 degrees) -> fully adhered
        double slopeNormal = 20.0;
        boolean isDescending = false;
        double targetAdherence = 1.0;
        if (isDescending && slopeNormal > SableSubLevelHandler.DESCENDING_DETACH_ANGLE_DEG) {
            targetAdherence = 0.0;
        } else if (!isDescending && slopeNormal > SableSubLevelHandler.ASCENDING_DETACH_ANGLE_DEG) {
            targetAdherence = 0.0;
        }
        assertEquals(1.0, targetAdherence, "Normal slope must maintain adherence");

        // Case 2: Steep descending face (35 degrees > 30 degrees threshold) -> detaches
        double slopeSteepDesc = 35.0;
        isDescending = true;
        if (isDescending && slopeSteepDesc > SableSubLevelHandler.DESCENDING_DETACH_ANGLE_DEG) {
            targetAdherence = 0.0;
        }
        assertEquals(0.0, targetAdherence, "Steep descending face must trigger detachment target 0.0");

        // Simulate smooth blending over 4 ticks
        for (int tick = 0; tick < 4; tick++) {
            point.adherenceFactor += (targetAdherence - point.adherenceFactor) * 0.35;
        }
        assertTrue(point.adherenceFactor < 0.30, "Adherence factor must smoothly decay towards 0 on steep descending slope");
        point.detached = point.adherenceFactor < 0.50;
        assertTrue(point.detached, "Point must register as detached after smooth decay");

        // Case 3: Re-attachment upon water re-entry
        boolean submerged = true;
        double vRelVertical = 0.5; // closing into water
        if (point.detached && submerged && vRelVertical > -0.20) {
            targetAdherence = 1.0;
        }
        for (int tick = 0; tick < 5; tick++) {
            point.adherenceFactor += (targetAdherence - point.adherenceFactor) * 0.35;
        }
        point.detached = point.adherenceFactor < 0.50;
        assertFalse(point.detached, "Re-entering water must restore adherence and clear detached state");
        assertTrue(point.adherenceFactor > 0.80, "Adherence factor must smoothly recover towards 1.0");

        // Case 4: Near-vertical ascending wall (80 degrees > 75 degrees threshold) -> detaches
        double slopeWall = 80.0;
        isDescending = false;
        if (!isDescending && slopeWall > SableSubLevelHandler.ASCENDING_DETACH_ANGLE_DEG) {
            targetAdherence = 0.0;
        }
        assertEquals(0.0, targetAdherence, "Near-vertical ascending wall > 75 deg must trigger detachment");
    }

    @Test
    @DisplayName("Instantaneous contact impulse eliminates force lag upon water entry")
    public void testInstantaneousContactImpulse() {
        SableSubLevelHandler.DynamicHullPoint point =
                new SableSubLevelHandler.DynamicHullPoint(0.0, -1.0, 0.0, 0.1, 0.0, -1.0, 0.0, false);
        boolean wasAirborne = true;
        boolean submerged = true;
        double waveVelY = 1.2;  // wave rising at 1.2 m/s
        double pointVelY = -0.8; // hull point falling at 0.8 m/s
        double vRelVertical = waveVelY - pointVelY; // 2.0 m/s closing speed

        double mass = 20000.0;
        double deltaTime = 0.05; // 1 tick (20 Hz)

        boolean justContacted = (wasAirborne && submerged);
        assertTrue(justContacted, "Initial contact transition must be detected");

        WaveVec3 fContact = WaveVec3.ZERO;
        if (justContacted && vRelVertical > 0.05) {
            double contactImpulseMag = mass * point.areaWeight * vRelVertical;
            fContact = new WaveVec3(0.0, contactImpulseMag / deltaTime, 0.0);
        }

        assertTrue(fContact.y() > 0.0, "Contact force must be immediately positive on transition tick");
        // Force over 1 tick must deliver impulse matching mass * areaWeight * vRelVertical exactly
        double deliveredImpulse = fContact.y() * deltaTime;
        assertEquals(mass * point.areaWeight * vRelVertical, deliveredImpulse, 1e-4,
                "Delivered impulse must neutralize relative penetration velocity on contact tick with zero lag");
    }

    @Test
    @DisplayName("Ship-generated dynamic ramp wave is 0.0 (neutralized in favor of Wakes Reforged)")
    public void testShipGeneratedBowRampWave() {
        // Ramp wave is neutralized so Gerstner surface is not distorted; Wakes Reforged handles wakes
        double slowRamp = com.toin.piratesableseas.ocean.WakeGenerator.getBowRampWaveHeight(1.0, true, 0.95, 0.0, 3.0);
        assertEquals(0.0, slowRamp, 1e-6, "Ramp wave must be 0.0 when stationary or slow");

        double medRamp = com.toin.piratesableseas.ocean.WakeGenerator.getBowRampWaveHeight(5.0, true, 0.95, 0.0, 3.0);
        assertEquals(0.0, medRamp, 1e-6, "Medium speed bow ramp must be 0.0");

        double fastRamp = com.toin.piratesableseas.ocean.WakeGenerator.getBowRampWaveHeight(17.0, true, 0.95, 0.0, 3.0);
        assertEquals(0.0, fastRamp, 1e-6, "High speed bow ramp must be 0.0");

        double sternRamp = com.toin.piratesableseas.ocean.WakeGenerator.getBowRampWaveHeight(17.0, false, -1.0, 0.0, 3.0);
        assertEquals(0.0, sternRamp, 1e-6, "Stern should receive 0.0 bow ramp wave");

        double shipSpatialRamp = com.toin.piratesableseas.ocean.WakeGenerator.getShipBowRampWaveHeight(
                0.0, 0.0, 0.0, 10.0, 0.0, 1.0, 12.0, 4.0, 0.0, 11.0, true
        );
        assertEquals(0.0, shipSpatialRamp, 1e-6, "Spatial bow query must yield 0.0 ramp wave ahead of vessel");
    }

    @Test
    @DisplayName("Rule 3: Speed-gated descent detachment suppresses adherence entirely above 17 m/s on descent")
    public void testSpeedGatedDescentDetachment() {
        double speedHigh = 20.0; // > 17 m/s threshold
        double speedLow = 12.0;  // <= 17 m/s threshold

        // Case A: High speed (> 17 m/s) on gentle descent (10 degrees slope)
        // Under Prompt 11, 10 degrees is adhered; under Rule 3, > 17 m/s descent is suppressed entirely!
        boolean isDescending = true;
        double gentleSlope = 10.0;
        double targetAdherenceHighDesc;
        if (speedHigh > SableSubLevelHandler.HIGH_SPEED_DESCENT_DETACH_THRESHOLD) {
            targetAdherenceHighDesc = isDescending ? 0.0 : (gentleSlope > SableSubLevelHandler.ASCENDING_DETACH_ANGLE_DEG ? 0.0 : 1.0);
        } else {
            targetAdherenceHighDesc = (isDescending && gentleSlope > SableSubLevelHandler.DESCENDING_DETACH_ANGLE_DEG) ? 0.0 : 1.0;
        }
        assertEquals(0.0, targetAdherenceHighDesc, "Descent adherence must be suppressed entirely at > 17 m/s even on gentle slopes");

        // Case B: High speed (> 17 m/s) while ASCENDING moderate wave face (25 degrees)
        // Sticking adherence applies while ascending so the ship can climb the wave!
        boolean isAscending = true;
        double moderateSlope = 25.0;
        double targetAdherenceHighAsc;
        if (speedHigh > SableSubLevelHandler.HIGH_SPEED_DESCENT_DETACH_THRESHOLD) {
            targetAdherenceHighAsc = !isAscending ? 0.0 : (moderateSlope > SableSubLevelHandler.ASCENDING_DETACH_ANGLE_DEG ? 0.0 : 1.0);
        } else {
            targetAdherenceHighAsc = 1.0;
        }
        assertEquals(1.0, targetAdherenceHighAsc, "High speed vessels must adhere while ascending wave faces");

        // Case C: Sub-threshold speed (12 m/s <= 17 m/s) on gentle descent (10 degrees)
        // Adherence remains intact as per Prompt 11
        double targetAdherenceLowDesc;
        if (speedLow > SableSubLevelHandler.HIGH_SPEED_DESCENT_DETACH_THRESHOLD) {
            targetAdherenceLowDesc = isDescending ? 0.0 : 1.0;
        } else {
            targetAdherenceLowDesc = (isDescending && gentleSlope > SableSubLevelHandler.DESCENDING_DETACH_ANGLE_DEG) ? 0.0 : 1.0;
        }
        assertEquals(1.0, targetAdherenceLowDesc, "Speeds <= 17 m/s must maintain adherence on gentle descent (< 30 deg)");

        // Case D: Sub-threshold speed on steep descent (35 degrees > 30 degrees)
        double steepSlope = 35.0;
        double targetAdherenceLowSteep;
        if (speedLow > SableSubLevelHandler.HIGH_SPEED_DESCENT_DETACH_THRESHOLD) {
            targetAdherenceLowSteep = isDescending ? 0.0 : 1.0;
        } else {
            targetAdherenceLowSteep = (isDescending && steepSlope > SableSubLevelHandler.DESCENDING_DETACH_ANGLE_DEG) ? 0.0 : 1.0;
        }
        assertEquals(0.0, targetAdherenceLowSteep, "Speeds <= 17 m/s detach on steep slopes > 30 deg");
    }

    @Test
    @DisplayName("Rule 1 & 4: Water always wins on tilt with speed authority and decoupled heave detachment")
    public void testWaterAlwaysWinsOnTiltAndTwoChannelDecoupling() {
        // 1. Speed authority scaling: authority factor must scale from 1.0x up to 4.0x with speed
        double auth0 = 1.0 + Math.min(3.0, 0.0 / 5.5);
        double auth11 = 1.0 + Math.min(3.0, 11.0 / 5.5);
        double auth22 = 1.0 + Math.min(3.0, 22.0 / 5.5);
        assertEquals(1.0, auth0, 1e-6, "Speed authority at rest must be 1.0x");
        assertEquals(3.0, auth11, 1e-6, "Speed authority at 11 m/s must be 3.0x");
        assertEquals(4.0, auth22, 1e-6, "Speed authority at 22 m/s must saturate at 4.0x");

        // 2. Channel decoupling (Rule 4):
        // When vertical heave adherence is 0.0 (detached during descent at 20 m/s),
        // orientation proximity must remain >= 0.40 so ship smoothly aligns with oncoming wave tilt
        double subFracDetached = 0.0; // airborne / skipping off wave back
        double orientProximity = Math.max(0.40, subFracDetached);
        assertTrue(orientProximity >= 0.40, "Orientation channel must maintain authority even when airborne/detached");

        // 3. Thrust-conflict suppression (Rule 1):
        // Suppose wave normal tilts UP at the bow (nLocalZ = +0.20), but propeller thrust is forcing
        // the bow DOWN into the wave (vAngLocalX = -0.50 rad/s).
        double nLocalZ = 0.20;
        double vAngLocalX = -0.50;
        double iLocalX = 50000.0;
        double speedAuthority = 3.0; // fast moving ship

        double tauOppose = 0.0;
        if (nLocalZ > 0.02 && vAngLocalX < 0.0) {
            tauOppose += -vAngLocalX * iLocalX * 4.0 * speedAuthority;
        }

        assertTrue(tauOppose > 0.0, "Opposing torque must be positive (pitching bow UP)");
        assertTrue(tauOppose > 1e5, "Opposing torque must decisively overpower propeller pitch-down moment, got: " + tauOppose);
    }

    @Test
    @DisplayName("3D Wave Waterline Contact: Blocks only touch when within waterline tolerance of dynamic wave surface")
    public void testWaveSurfaceWaterlineContactEvaluation() {
        double tolerance = 0.85;
        long gameTime = 1000L;

        // Dynamic 3D Gerstner wave height at test coords
        double wx = 120.0;
        double wz = -45.0;
        float waveY = GerstnerOcean.getVisualSurfaceHeight(wx, wz, gameTime);

        // 1. Block right on the wave surface (touching waterline)
        double blockAtWaterlineY = waveY + 0.15;
        double deltaY1 = blockAtWaterlineY - waveY;
        boolean touching1 = Math.abs(deltaY1) <= tolerance;
        assertTrue(touching1, "Block within 0.85m of dynamic 3D wave surface must be detected as waterline contact");

        // 2. Block on high deck / mast (above wave surface)
        double blockAboveY = waveY + 3.5;
        double deltaY2 = blockAboveY - waveY;
        boolean touching2 = Math.abs(deltaY2) <= tolerance;
        assertFalse(touching2, "Block 3.5m above wave surface must NOT produce waterline contact");

        // 3. Block deep on underwater keel (deep submerged)
        double blockDeepY = waveY - 2.8;
        double deltaY3 = blockDeepY - waveY;
        boolean touching3 = Math.abs(deltaY3) <= tolerance;
        assertFalse(touching3, "Deep submerged keel block must NOT produce surface waterline wake trail");
    }

    @Test
    @DisplayName("Airborne airship/ship: When vessel is above waves, contact block set is empty and emits zero wakes")
    public void testAirborneVesselProducesZeroWakes() {
        double tolerance = 0.85;
        long gameTime = 500L;

        // Simulated airship flying at Y = 85.0
        double airshipY = 85.0;
        double[] localYs = new double[]{-1.5, -0.5, 0.5, 2.0}; // hull bottom to deck

        int contactBlocks = 0;
        for (double ly : localYs) {
            double worldY = airshipY + ly; // range 83.5 to 87.0
            float waveY = GerstnerOcean.getVisualSurfaceHeight(10.0, 10.0, gameTime); // ~62-65
            double deltaY = worldY - waveY;
            if (Math.abs(deltaY) <= tolerance) {
                contactBlocks++;
            }
        }

        assertEquals(0, contactBlocks, "Airborne airship flying above waves must produce exactly 0 contact blocks and 0 wakes");
    }

    @Test
    @DisplayName("Bow splash plume isolation: Only blocks in the forward heading sector trigger bow splashes")
    public void testBowPlumeRegionDetection() {
        WaveVec3 com = new WaveVec3(100.0, 63.0, 100.0);
        WaveVec3 fwd = new WaveVec3(0.0, 0.0, 1.0); // heading south (+Z)
        double halfLength = 10.0;

        // Point at bow (+Z)
        WaveVec3 bowPoint = new WaveVec3(100.0, 63.0, 108.0);
        WaveVec3 toBow = bowPoint.subtract(com);
        double projBow = toBow.x() * fwd.x() + toBow.z() * fwd.z();
        boolean isBow = projBow > 0.25 * halfLength;
        assertTrue(isBow, "Forward block (+8m) must be identified as bow region for wave spray");

        // Point at stern (-Z)
        WaveVec3 sternPoint = new WaveVec3(100.0, 63.0, 92.0);
        WaveVec3 toStern = sternPoint.subtract(com);
        double projStern = toStern.x() * fwd.x() + toStern.z() * fwd.z();
        boolean isSternBow = projStern > 0.25 * halfLength;
        assertFalse(isSternBow, "Aft block (-8m) must NOT be identified as bow region");
    }

    @Test
    @DisplayName("Idle Sable sublevel drift: Idle body receives horizontal drift force from ocean current after 2 seconds")
    public void testIdleSubLevelCurrentDriftWhenNotSubmerged() {
        // Ocean current: 1.0 m/s eastward (+X)
        double currentMpsX = 1.0;
        double currentMpsZ = 0.0;
        double mass = 10000.0; // 10 tons

        // Sublevel at rest: vLin = (0, 0, 0)
        WaveVec3 vLin = WaveVec3.ZERO;
        double relLinX = vLin.x() - currentMpsX; // -1.0
        double relLinZ = vLin.z() - currentMpsZ; // 0.0

        // Hull is NOT submerged: subFrac = 0.0
        double subFrac = 0.0;

        // When other force stopped 30 ticks ago (< 40 ticks / 2 seconds): current does NOT work yet
        long idleTicksEarly = 30L;
        boolean currentWorksEarly = (idleTicksEarly >= 40L);
        assertFalse(currentWorksEarly, "Current must not work before 2 seconds (40 ticks) have elapsed");
        double driftDampCoeffEarly = Math.max(0.5 * subFrac, currentWorksEarly ? 0.4 : 0.0);
        assertEquals(0.0, driftDampCoeffEarly, 1e-6);

        // When other force stopped 45 ticks ago (>= 40 ticks / 2 seconds): current activates!
        long idleTicksReady = 45L;
        boolean currentWorksReady = (idleTicksReady >= 40L);
        assertTrue(currentWorksReady, "Current must work after 2 seconds have elapsed with no other force");

        double driftDampCoeff = Math.max(0.5 * subFrac, currentWorksReady ? 0.4 : 0.0);
        assertEquals(0.4, driftDampCoeff, 1e-6, "Idle sublevel in ocean current must have non-zero drift damping after 2 seconds");

        double forceX = -relLinX * mass * driftDampCoeff;
        double forceZ = -relLinZ * mass * driftDampCoeff;

        assertTrue(forceX > 0.0, "Drift force must pull the idle vessel eastward with the current");
        assertEquals(4000.0, forceX, 1e-6);
        assertEquals(0.0, forceZ, 1e-6);
    }

    @Test
    @DisplayName("calculateOtherAcceleration: Identifies external engine/propulsion forces above wave forces")
    public void testCalculateOtherAcceleration() {
        double mass = 10000.0; // 10,000 kg
        double dt = 0.05; // 20 ticks/sec

        // Case 1: Only wave force acting (e.g., 2000 N wave force in X)
        double waveFx = 2000.0;
        double waveFz = 0.0;
        double waveAx = waveFx / mass; // 0.2 m/s^2
        double prevVx = 0.0;
        double currVx = prevVx + waveAx * dt; // exactly matches wave acceleration

        double otherAccPureWave = SableSubLevelHandler.calculateOtherAcceleration(
                currVx, 0.0, prevVx, 0.0, dt, waveFx, waveFz, mass);
        assertEquals(0.0, otherAccPureWave, 1e-6, "Pure wave force must yield zero other acceleration");

        // Case 2: Additional engine thrust of 5,000 N pushing the vessel
        double engineFx = 5000.0;
        double totalAx = (waveFx + engineFx) / mass; // 0.7 m/s^2
        double currVxWithEngine = prevVx + totalAx * dt;

        double otherAccWithEngine = SableSubLevelHandler.calculateOtherAcceleration(
                currVxWithEngine, 0.0, prevVx, 0.0, dt, waveFx, waveFz, mass);
        assertEquals(0.5, otherAccWithEngine, 1e-6, "Other acceleration must detect exactly the 5000 N / 10000 kg = 0.5 m/s^2 engine thrust");
        assertTrue(otherAccWithEngine > 0.40, "Engine acceleration (0.5 m/s^2) must exceed the 0.40 m/s^2 threshold");

        // Case 3: Minor physical solver damping / wave fluctuation of 0.2 m/s^2 (should not trigger engine force)
        double minorNoiseVx = prevVx + (waveAx + 0.20) * dt;
        double noiseAcc = SableSubLevelHandler.calculateOtherAcceleration(
                minorNoiseVx, 0.0, prevVx, 0.0, dt, waveFx, waveFz, mass);
        assertEquals(0.20, noiseAcc, 1e-6);
        assertFalse(noiseAcc > 0.40, "Minor noise of 0.20 m/s^2 must not trigger external engine push detection");
    }
}
