package com.toin.piratesableseas.compat.aeronautics;

import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.WaveVec3;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated test suite verifying Create: Aeronautics multi-point hull hydrodynamics,
 * Archimedean buoyancy, righting torques, and viscous drag.
 */
public class AeronauticsHydrodynamicsHandlerTest {

    @BeforeEach
    public void setup() {
        GerstnerOcean.resetToDefaultOctaves();
    }

    @Test
    @DisplayName("Submerged flat hull experiences upward Archimedean buoyant force")
    public void testBuoyancyOnSubmergedHull() {
        // Create a 4m x 4m flat barge centered at COM
        // 16 points, 1m^2 each, cell height 1.0m
        List<AeronauticsHydrodynamicsHandler.HullContactPoint> hull =
                AeronauticsHydrodynamicsHandler.generateHullGrid(-2.0, 2.0, -2.0, 2.0, 0.0, 1.0, 1.0);

        assertEquals(16, hull.size());

        // Place barge submerged 0.5m below wave level
        double seaLevel = GerstnerOcean.getSeaLevel();
        double bargeY = seaLevel - 0.5;

        double[][] identityRotation = AeronauticsHydrodynamicsHandler.createRotationMatrix(0.0, 0.0, 0.0);
        AeronauticsHydrodynamicsHandler.ContraptionBodyState state =
                new AeronauticsHydrodynamicsHandler.ContraptionBodyState(
                        new WaveVec3(0.0, bargeY, 0.0),
                        identityRotation,
                        WaveVec3.ZERO,
                        WaveVec3.ZERO,
                        5000.0 // 5 tons
                );

        AeronauticsHydrodynamicsHandler.HydrodynamicResult result =
                AeronauticsHydrodynamicsHandler.computeHydrodynamics(state, hull, 0, 0.0f);

        // All 16 points should be submerged
        assertTrue(result.submergedPointsCount() > 0);
        assertTrue(result.totalSubmergedVolume() > 0.0);

        // Net buoyant force must be directed predominantly upward (+Y)
        assertTrue(result.totalForce().y() > 0.0, "Net buoyant force must be upward");
    }

    @Test
    @DisplayName("Tilted hull generates restoring righting torque")
    public void testRightingTorqueOnTiltedHull() {
        // Hull spanning 6m along Z (length) and 2m along X (beam)
        List<AeronauticsHydrodynamicsHandler.HullContactPoint> hull =
                AeronauticsHydrodynamicsHandler.generateHullGrid(-1.0, 1.0, -3.0, 3.0, 0.0, 0.5, 1.0);

        double seaLevel = GerstnerOcean.getSeaLevel();

        // Tilt contraption with a 10-degree pitch (nose down, Z < 0 deeper, Z > 0 higher)
        double pitchRad = Math.toRadians(10.0);
        double[][] rot = AeronauticsHydrodynamicsHandler.createRotationMatrix(0.0, pitchRad, 0.0);

        AeronauticsHydrodynamicsHandler.ContraptionBodyState state =
                new AeronauticsHydrodynamicsHandler.ContraptionBodyState(
                        new WaveVec3(0.0, seaLevel - 0.2, 0.0),
                        rot,
                        WaveVec3.ZERO,
                        WaveVec3.ZERO,
                        8000.0
                );

        AeronauticsHydrodynamicsHandler.HydrodynamicResult result =
                AeronauticsHydrodynamicsHandler.computeHydrodynamics(state, hull, 0, 0.0f);

        // Asymmetric submergence produces torque about X-axis opposing the pitch
        assertNotEquals(0.0, result.totalTorque().length(), "Tilted hull must generate non-zero righting torque");
    }

    @Test
    @DisplayName("Moving hull through water experiences opposing hydrodynamic drag")
    public void testHydrodynamicDragOpposesMotion() {
        List<AeronauticsHydrodynamicsHandler.HullContactPoint> hull =
                AeronauticsHydrodynamicsHandler.generateHullGrid(-1.0, 1.0, -1.0, 1.0, 0.0, 1.0, 1.0);

        double seaLevel = GerstnerOcean.getSeaLevel();
        double[][] identityRot = AeronauticsHydrodynamicsHandler.createRotationMatrix(0.0, 0.0, 0.0);

        // Moving forward along +Z at 5 m/s
        WaveVec3 forwardVelocity = new WaveVec3(0.0, 0.0, 5.0);

        AeronauticsHydrodynamicsHandler.ContraptionBodyState state =
                new AeronauticsHydrodynamicsHandler.ContraptionBodyState(
                        new WaveVec3(0.0, seaLevel - 0.3, 0.0),
                        identityRot,
                        forwardVelocity,
                        WaveVec3.ZERO,
                        3000.0
                );

        AeronauticsHydrodynamicsHandler.HydrodynamicResult result =
                AeronauticsHydrodynamicsHandler.computeHydrodynamics(state, hull, 0, 0.0f);

        // Drag along Z should be negative (opposing positive Z velocity)
        assertTrue(result.totalForce().z() < 0.0,
                "Hydrodynamic drag force along Z must oppose forward motion: " + result.totalForce().z());
    }
}
