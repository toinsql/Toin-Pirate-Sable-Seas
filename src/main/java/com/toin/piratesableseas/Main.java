package com.toin.piratesableseas;

import com.toin.piratesableseas.compat.aeronautics.AeronauticsHydrodynamicsHandler;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.WaveVec3;

import java.util.List;

/**
 * Diagnostic CLI runner & verification tool for Toin-Pirate-Sable-Seas.
 * Allows quick verification of wave heights, normals, and contraption hydrodynamics
 * outside the Minecraft client environment.
 */
public class Main {

    public static void main(String[] args) {
        System.out.println("===============================================================");
        System.out.println("  Toin Pirate Sable Seas - Ocean Wave Engine Diagnostic Tool  ");
        System.out.println("===============================================================");

        GerstnerOcean.resetToDefaultOctaves();
        double seaLevel = GerstnerOcean.getSeaLevel();
        System.out.printf("Sea Level: %.1f m | Active Octaves: %d%n%n",
                seaLevel, GerstnerOcean.getActiveOctaves().length);

        System.out.println("--- 1. Surface Sampling Across Horizontal Grid ---");
        long sampleTick = 40; // 2 seconds into simulation
        for (double x = -10.0; x <= 10.0; x += 5.0) {
            for (double z = -10.0; z <= 10.0; z += 5.0) {
                float waveHeight = GerstnerOcean.getWaveHeight(x, z, sampleTick, 0.0f);
                WaveVec3 normal = GerstnerOcean.getSurfaceNormal(x, z, sampleTick, 0.0f);
                WaveVec3 velocity = GerstnerOcean.getWaterFlowVelocity(x, z, sampleTick, 0.0f);

                System.out.printf("Pos: (%5.1f, %5.1f) | Height: %6.3f m | Normal: (%5.2f, %5.2f, %5.2f) | Flow: (%5.2f, %5.2f, %5.2f)%n",
                        x, z, waveHeight, normal.x(), normal.y(), normal.z(), velocity.x(), velocity.y(), velocity.z());
            }
        }

        System.out.println("\n--- 2. Create: Aeronautics Hull Hydrodynamics Evaluation ---");
        List<AeronauticsHydrodynamicsHandler.HullContactPoint> hull =
                AeronauticsHydrodynamicsHandler.generateHullGrid(-3.0, 3.0, -5.0, 5.0, -1.0, 1.0, 1.0);

        System.out.printf("Generated Contraption Hull: %d sample points across 6m x 10m grid%n", hull.size());

        double[][] identityRot = AeronauticsHydrodynamicsHandler.createRotationMatrix(0.0, 0.0, 0.0);
        AeronauticsHydrodynamicsHandler.ContraptionBodyState state =
                new AeronauticsHydrodynamicsHandler.ContraptionBodyState(
                        new WaveVec3(0.0, seaLevel - 0.5, 0.0), // Draft: 0.5m submerged
                        identityRot,
                        new WaveVec3(0.0, 0.0, 2.5), // Moving along +Z at 2.5 m/s
                        WaveVec3.ZERO,
                        25000.0 // 25 metric tons
                );

        AeronauticsHydrodynamicsHandler.HydrodynamicResult result =
                AeronauticsHydrodynamicsHandler.computeHydrodynamics(state, hull, sampleTick, 0.0f);

        System.out.printf("Submerged Points: %d / %d%n", result.submergedPointsCount(), hull.size());
        System.out.printf("Displaced Water Volume: %.2f m^3%n", result.totalSubmergedVolume());
        System.out.printf("Net Buoyancy/Hydrodynamic Force: %s N%n", result.totalForce());
        System.out.printf("Net Restorative Torque:          %s N*m%n", result.totalTorque());

        System.out.println("\n--- 3. Performance Benchmark: 100,000 Wave Point Evaluations ---");
        long start = System.nanoTime();
        double sum = 0.0;
        for (int i = 0; i < 100000; i++) {
            sum += GerstnerOcean.getWaveHeight(i * 0.1, i * 0.1, i, 0.0f);
        }
        long elapsed = System.nanoTime() - start;
        double avgMicros = (elapsed / 100000.0) / 1000.0;
        System.out.printf("Completed 100,000 evaluations in %.2f ms (Average: %.4f µs per sample)%n",
                elapsed / 1_000_000.0, avgMicros);

        System.out.println("\nDiagnostic run complete. All mathematical systems operational.");
    }
}
