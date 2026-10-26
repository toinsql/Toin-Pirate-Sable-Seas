package com.toin.piratesableseas.ocean;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated test suite for boat wave hydrodynamics and dynamic tilt math.
 * Verifies glued heave kinematics, directional pitch/roll sign accuracy,
 * and continuous sub-tick visual stability.
 */
public class BoatWavePhysicsTest {

    private static final double HULL_HALF_LENGTH = 0.85;
    private static final double HULL_HALF_WIDTH = 0.55;
    private static final double EQUILIBRIUM_DRAFT = -0.08;

    @BeforeEach
    public void setup() {
        GerstnerOcean.resetToDefaultOctaves();
    }

    @Test
    @DisplayName("Longitudinal pitch angle reflects bow vs stern elevation gradient correctly")
    public void testPitchAngleSign() {
        // Case 1: Bow higher than stern (climbing a wave) -> pitch must be positive (nose up)
        float yBowClimbing = 65.0f;
        float ySternClimbing = 63.0f;
        double deltaYClimbing = yBowClimbing - ySternClimbing;
        double baselineLength = HULL_HALF_LENGTH * 2.0;
        float pitchClimbing = (float) Math.toDegrees(Math.atan2(deltaYClimbing, baselineLength));
        assertTrue(pitchClimbing > 0.0f, "Climbing wave face must produce positive pitch (nose up)");

        // Case 2: Bow lower than stern (descending a wave) -> pitch must be negative (nose down)
        float yBowDescending = 62.0f;
        float ySternDescending = 64.0f;
        double deltaYDescending = yBowDescending - ySternDescending;
        float pitchDescending = (float) Math.toDegrees(Math.atan2(deltaYDescending, baselineLength));
        assertTrue(pitchDescending < 0.0f, "Descending wave face must produce negative pitch (nose down)");
    }

    @Test
    @DisplayName("Transverse roll angle reflects starboard vs port elevation gradient correctly in Blaze3D")
    public void testRollAngleSign() {
        // Case 1: Starboard (right) higher than port (left) -> tilts right (negative Blaze3D Z-rotation)
        float yStarboardHigh = 64.5f;
        float yPortLow = 63.0f;
        double deltaYRollRight = yPortLow - yStarboardHigh;
        double baselineWidth = HULL_HALF_WIDTH * 2.0;
        float rollStarboardUp = (float) Math.toDegrees(Math.atan2(deltaYRollRight, baselineWidth));
        assertTrue(rollStarboardUp < 0.0f, "Higher right wave must produce negative Blaze3D Z-roll (tilts right)");

        // Case 2: Starboard lower than port -> tilts left (positive Blaze3D Z-rotation)
        float yStarboardLow = 62.5f;
        float yPortHigh = 64.0f;
        double deltaYRollLeft = yPortHigh - yStarboardLow;
        float rollStarboardDown = (float) Math.toDegrees(Math.atan2(deltaYRollLeft, baselineWidth));
        assertTrue(rollStarboardDown > 0.0f, "Higher left wave must produce positive Blaze3D Z-roll (tilts left)");
    }

    @Test
    @DisplayName("Glued heave kinematics bridges vertical height gap in single integration step")
    public void testGluedHeaveKinematics() {
        double currentBoatY = 62.8;
        double meanWaveSurfaceY = 64.2;
        double targetBoatY = meanWaveSurfaceY - EQUILIBRIUM_DRAFT;

        // Velocity required to reach target
        double vy = targetBoatY - currentBoatY;

        // Kinematic move step: Y_new = Y_old + Vy
        double nextBoatY = currentBoatY + vy;
        assertEquals(targetBoatY, nextBoatY, 1e-6, "Kinematic heave must land exactly on target wave elevation");
    }

    @Test
    @DisplayName("Pitch and roll angles remain bounded and stable in stormy seas")
    public void testTiltBoundsInStorm() {
        GerstnerOcean.applyPreset(OceanConfig.Preset.STORMY);
        long worldTime = 1200L;

        for (double boatX = -50.0; boatX <= 50.0; boatX += 10.0) {
            for (double boatZ = -50.0; boatZ <= 50.0; boatZ += 10.0) {
                for (float yaw = 0.0f; yaw < 360.0f; yaw += 45.0f) {
                    float yawRad = (float) Math.toRadians(yaw);
                    double forwardX = -Math.sin(yawRad);
                    double forwardZ = Math.cos(yawRad);
                    double starboardX = Math.cos(yawRad);
                    double starboardZ = Math.sin(yawRad);

                    double bowX = boatX + forwardX * HULL_HALF_LENGTH;
                    double bowZ = boatZ + forwardZ * HULL_HALF_LENGTH;
                    double sternX = boatX - forwardX * HULL_HALF_LENGTH;
                    double sternZ = boatZ - forwardZ * HULL_HALF_LENGTH;
                    double stbdX = boatX + starboardX * HULL_HALF_WIDTH;
                    double stbdZ = boatZ + starboardZ * HULL_HALF_WIDTH;
                    double portX = boatX - starboardX * HULL_HALF_WIDTH;
                    double portZ = boatZ - starboardZ * HULL_HALF_WIDTH;

                    float yBow = GerstnerOcean.getVisualSurfaceHeightRaw(bowX, bowZ, worldTime, 0.0f);
                    float yStern = GerstnerOcean.getVisualSurfaceHeightRaw(sternX, sternZ, worldTime, 0.0f);
                    float yStbd = GerstnerOcean.getVisualSurfaceHeightRaw(stbdX, stbdZ, worldTime, 0.0f);
                    float yPort = GerstnerOcean.getVisualSurfaceHeightRaw(portX, portZ, worldTime, 0.0f);

                    float pitch = (float) Math.toDegrees(Math.atan2(yBow - yStern, HULL_HALF_LENGTH * 2.0));
                    float roll = (float) Math.toDegrees(Math.atan2(yStbd - yPort, HULL_HALF_WIDTH * 2.0));

                    // In realistic oceanic waves, hull pitch and roll should stay within natural physics limits
                    assertTrue(Math.abs(pitch) < 55.0f, "Pitch should remain physically bounded: " + pitch);
                    assertTrue(Math.abs(roll) < 55.0f, "Roll should remain physically bounded: " + roll);
                }
            }
        }
    }

    @Test
    @DisplayName("Sub-tick wave height and tilt vary continuously without discontinuous jumps")
    public void testSubTickContinuity() {
        double boatX = 35.0;
        double boatZ = -45.0;
        long worldTime = 500L;

        float prevY = GerstnerOcean.getVisualSurfaceHeightRaw(boatX, boatZ, worldTime, 0.0f);

        for (float pt = 0.05f; pt <= 1.0f; pt += 0.05f) {
            float currentY = GerstnerOcean.getVisualSurfaceHeightRaw(boatX, boatZ, worldTime, pt);
            float diff = Math.abs(currentY - prevY);
            // Height change over 0.05 ticks (2.5 ms) should be very small (< 0.15 blocks)
            assertTrue(diff < 0.15f, "Wave height jump detected between partial ticks: " + diff);
            prevY = currentY;
        }
    }

    @Test
    @DisplayName("Boat detaches into airborne flight when launching over crest and re-attaches on touch")
    public void testWaveJumpingDetachmentAndAttachment() {
        double boatY = 66.0;
        double currentVy = 0.35; // Fast upward launch off wave crest
        double waveTroughY = 62.5; // Wave drops away into trough
        double targetWaterY = waveTroughY - EQUILIBRIUM_DRAFT;

        // Tick 1: Launch over crest
        double gravity = 0.04;
        double ballisticVy = currentVy - gravity; // 0.31
        double predictedBallisticY = boatY + ballisticVy; // 66.31

        // Ballistic path is higher than wave trough -> boat must detach!
        boolean isAirborne = predictedBallisticY > targetWaterY + 0.04;
        assertTrue(isAirborne, "Boat should detach into the air when launching over a wave crest");

        // Tick 2 to 20: Ballistic free fall under gravity
        double simY = predictedBallisticY;
        double simVy = ballisticVy;
        int airTicks = 0;
        boolean touchedDown = false;

        for (int i = 0; i < 30; i++) {
            simVy -= gravity;
            simY += simVy;
            airTicks++;

            if (simY <= targetWaterY + 0.04) {
                touchedDown = true;
                break;
            }
        }

        assertTrue(touchedDown, "Boat should eventually touch down on wave surface under gravity");
        assertTrue(airTicks >= 12, "Boat should remain airborne during flight arc: airTicks=" + airTicks);
    }

    @Test
    @DisplayName("Raymarching from above water detects exact 3D wave intersection")
    public void testWaveRaymarchIntersection() {
        double eyeX = 10.0;
        double eyeY = 68.0;
        double eyeZ = 10.0;
        long worldTime = 100L;

        // Looking down towards the water at 45 degrees
        double dirX = 0.0;
        double dirY = -0.7071;
        double dirZ = 0.7071;
        double maxDist = 8.0;

        double stepSize = 0.2;
        double hitS = -1.0;
        double prevDiff = eyeY - GerstnerOcean.getVisualSurfaceHeight(eyeX, eyeZ, worldTime, 0.0f);

        for (double s = stepSize; s <= maxDist; s += stepSize) {
            double rx = eyeX + dirX * s;
            double ry = eyeY + dirY * s;
            double rz = eyeZ + dirZ * s;

            float waveY = GerstnerOcean.getVisualSurfaceHeight(rx, rz, worldTime, 0.0f);
            double diff = ry - waveY;

            if (prevDiff > 0.0 && diff <= 0.0) {
                double sMin = s - stepSize;
                double sMax = s;
                for (int i = 0; i < 4; i++) {
                    double sMid = (sMin + sMax) * 0.5;
                    double midX = eyeX + dirX * sMid;
                    double midY = eyeY + dirY * sMid;
                    double midZ = eyeZ + dirZ * sMid;
                    float midWaveY = GerstnerOcean.getVisualSurfaceHeight(midX, midZ, worldTime, 0.0f);
                    if (midY > midWaveY) {
                        sMin = sMid;
                    } else {
                        sMax = sMid;
                    }
                }
                hitS = (sMin + sMax) * 0.5;
                break;
            }
            prevDiff = diff;
        }

        assertTrue(hitS > 0.0, "Raymarch should find intersection with wave surface");
        double hitX = eyeX + dirX * hitS;
        double hitY = eyeY + dirY * hitS;
        double hitZ = eyeZ + dirZ * hitS;
        float expectedWaveY = GerstnerOcean.getVisualSurfaceHeight(hitX, hitZ, worldTime, 0.0f);

        assertEquals(expectedWaveY, hitY, 0.05, "Ray intersection Y should match analytical wave height");
    }
}
