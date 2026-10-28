package com.toin.piratesableseas.compat.aeronautics;

import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.OceanCurrents;
import com.toin.piratesableseas.ocean.WaveVec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Hydrodynamic multi-point hull force and torque accumulator for Create: Aeronautics rigid contraptions.
 * <p>
 * Evaluates Archimedean buoyancy, hydrostatic pressure gradients, and wave orbital hydrodynamic drag
 * across an arbitrary 3D grid of hull contact points, accumulating net 3D force and 3D torque vectors
 * into the Aeronautics rigid-body physics simulation step.
 * <p>
 * Compatible with Create: Aeronautics contraption physics engines and Valkyrien Skies 2 rigid bodies.
 */
public final class AeronauticsHydrodynamicsHandler {

    // Physical Constants
    public static final double WATER_DENSITY = 1000.0;     // rho: kg/m^3
    public static final double GRAVITY = 9.81;              // g: m/s^2
    public static final double DEFAULT_DRAG_COEFF = 0.85;   // C_d (blunt / ship hull form drag)
    public static final double VISCOUS_DAMPING = 120.0;     // Linear skin friction damping (N / (m/s))

    /**
     * Represents a single hull interaction element relative to the contraption's local center of mass.
     */
    public record HullContactPoint(
            WaveVec3 localOffset,     // Vector r_local from COM to contact point (meters)
            double surfaceArea,       // Area of hull cell in m^2 (e.g., 1.0 m^2 for standard block face)
            double cellHeight,        // Vertical depth dimension of the voxel cell (meters)
            WaveVec3 localNormal      // Outward facing local normal vector
    ) {}

    /**
     * Snapshot of the rigid contraption's spatial and dynamic state at the current physics tick.
     */
    public record ContraptionBodyState(
            WaveVec3 centerOfMass,       // P_com in world space
            double[][] rotationMatrix,   // 3x3 orientation matrix R (transforms local -> world)
            WaveVec3 linearVelocity,     // v_com (m/s) in world space
            WaveVec3 angularVelocity,    // omega (rad/s) in world space
            double massKg                // Total contraption mass (kg)
    ) {}

    /**
     * Accumulated hydrodynamic net forces and torques to be applied to the rigid body.
     */
    public record HydrodynamicResult(
            WaveVec3 totalForce,         // Net 3D force (Newtons) in world space
            WaveVec3 totalTorque,        // Net 3D torque (Newton-meters) about COM in world space
            int submergedPointsCount,    // Number of submerged hull points
            double totalSubmergedVolume  // Total displaced water volume in m^3
    ) {
        public static final HydrodynamicResult ZERO =
                new HydrodynamicResult(WaveVec3.ZERO, WaveVec3.ZERO, 0, 0.0);
    }

    private AeronauticsHydrodynamicsHandler() {
        // Utility class
    }

    /**
     * Core hydrodynamic integration loop. Evaluates buoyant forces, surface normals, and fluid flow drag
     * across all hull points and accumulates net rigid-body force and torque.
     *
     * @param bodyState       Current spatial and velocity state of the Aeronautics contraption
     * @param hullPoints      List of local hull contact points
     * @param worldTimeTicks  Minecraft world time in ticks
     * @param partialTick     Partial tick for smooth sub-tick rendering/physics
     * @return Accumulated force, torque, and immersion metrics
     */
    public static HydrodynamicResult computeHydrodynamics(
            ContraptionBodyState bodyState,
            List<HullContactPoint> hullPoints,
            long worldTimeTicks,
            float partialTick
    ) {
        if (hullPoints == null || hullPoints.isEmpty()) {
            return HydrodynamicResult.ZERO;
        }

        WaveVec3 com = bodyState.centerOfMass();
        double[][] rMat = bodyState.rotationMatrix();
        WaveVec3 vCom = bodyState.linearVelocity();
        WaveVec3 omega = bodyState.angularVelocity();

        WaveVec3 netForce = WaveVec3.ZERO;
        WaveVec3 netTorque = WaveVec3.ZERO;
        int submergedCount = 0;
        double totalVolume = 0.0;

        for (int i = 0; i < hullPoints.size(); i++) {
            HullContactPoint hp = hullPoints.get(i);

            // 1. Transform local offset r_local to world offset r_world via rotation matrix R:
            // r_world = R * r_local
            WaveVec3 rWorld = transformVector(rMat, hp.localOffset());

            // 2. Compute absolute world position x_i = P_com + r_world
            WaveVec3 worldPos = com.add(rWorld);

            // 3. Compute local point velocity v_i = v_com + (omega x r_world)
            WaveVec3 rotationalVelocity = omega.cross(rWorld);
            WaveVec3 pointVelocity = vCom.add(rotationalVelocity);

            // 4. Sample analytical Gerstner wave surface at world position (x_i, z_i)
            float waveHeight = GerstnerOcean.getVisualSurfaceHeight(worldPos.x(), worldPos.z(), worldTimeTicks, partialTick);

            // 5. Immersion Depth Check: d_i = y_wave - y_point
            double immersionDepth = waveHeight - worldPos.y();

            if (immersionDepth > 0.0) {
                submergedCount++;

                // Submerged volume fraction: V_i = Area * min(depth, cellHeight)
                double effectiveSubmersion = Math.min(immersionDepth, hp.cellHeight());
                double displacedVolume = hp.surfaceArea() * effectiveSubmersion;
                totalVolume += displacedVolume;

                // 6. Archimedean Buoyancy Force: F_buoyant = rho * V * g * n_surface
                WaveVec3 waveNormal = GerstnerOcean.getSurfaceNormal(worldPos.x(), worldPos.z(), worldTimeTicks, partialTick);
                double buoyancyMagnitude = WATER_DENSITY * displacedVolume * GRAVITY;
                WaveVec3 buoyantForce = waveNormal.scale(buoyancyMagnitude);

                // 7. Hydrodynamic Relative Velocity & Drag
                // Wave orbital flow velocity v_flow at surface
                WaveVec3 waveVelocity = GerstnerOcean.getWaterFlowVelocity(worldPos.x(), worldPos.z(), worldTimeTicks, partialTick);

                // Ocean macro current velocity (converted from blocks/tick to m/s: 20 ticks/sec)
                long seed = GerstnerOcean.getConfig().seed();
                OceanCurrents.Current current = OceanCurrents.sampleWithShore(seed, worldPos.x(), worldPos.z(), worldTimeTicks, 1.0f);
                WaveVec3 currentVelocity = new WaveVec3(
                        current.vx() * GerstnerOcean.TICKS_PER_SECOND,
                        0.0,
                        current.vz() * GerstnerOcean.TICKS_PER_SECOND
                );
                WaveVec3 effectivePointVelocity = pointVelocity.subtract(currentVelocity);

                // Relative velocity between fluid and hull point: v_rel = v_wave - (v_point - v_current)
                WaveVec3 relativeVelocity = waveVelocity.subtract(effectivePointVelocity);
                double relSpeed = relativeVelocity.length();

                // Quadratic Form Drag: F_drag = 0.5 * rho * C_d * A * |v_rel| * v_rel + C_viscous * v_rel
                double dynamicPressure = 0.5 * WATER_DENSITY * DEFAULT_DRAG_COEFF * hp.surfaceArea();
                double dragMagnitude = (dynamicPressure * relSpeed) + VISCOUS_DAMPING;
                WaveVec3 dragForce = relativeVelocity.scale(dragMagnitude);

                // 8. Net Force on this hull element
                WaveVec3 pointForce = buoyantForce.add(dragForce);

                // 9. Torque about Center of Mass: tau_i = r_world x F_i
                WaveVec3 pointTorque = rWorld.cross(pointForce);

                // 10. Accumulate
                netForce = netForce.add(pointForce);
                netTorque = netTorque.add(pointTorque);
            }
        }

        return new HydrodynamicResult(netForce, netTorque, submergedCount, totalVolume);
    }

    /**
     * Utility generator: discretizes a rectangular contraption hull bottom into a uniform grid of contact points.
     *
     * @param minX        Local minimum X relative to COM
     * @param maxX        Local maximum X relative to COM
     * @param minZ        Local minimum Z relative to COM
     * @param maxZ        Local maximum Z relative to COM
     * @param localY      Local Y coordinate of the hull bottom relative to COM
     * @param resolution  Grid step size (meters, e.g. 1.0 for block-by-block resolution)
     * @param cellHeight  Effective thickness of the hull layer (e.g. 1.0 m)
     * @return List of generated HullContactPoints
     */
    public static List<HullContactPoint> generateHullGrid(
            double minX, double maxX,
            double minZ, double maxZ,
            double localY,
            double resolution,
            double cellHeight
    ) {
        List<HullContactPoint> points = new ArrayList<>();
        double cellArea = resolution * resolution;
        WaveVec3 outwardNormal = new WaveVec3(0.0, -1.0, 0.0);

        for (double x = minX + resolution * 0.5; x <= maxX; x += resolution) {
            for (double z = minZ + resolution * 0.5; z <= maxZ; z += resolution) {
                points.add(new HullContactPoint(
                        new WaveVec3(x, localY, z),
                        cellArea,
                        cellHeight,
                        outwardNormal
                ));
            }
        }

        return points;
    }

    /**
     * Transforms a vector by a 3x3 rotation matrix: result = R * v.
     */
    public static WaveVec3 transformVector(double[][] r, WaveVec3 v) {
        double x = r[0][0] * v.x() + r[0][1] * v.y() + r[0][2] * v.z();
        double y = r[1][0] * v.x() + r[1][1] * v.y() + r[1][2] * v.z();
        double z = r[2][0] * v.x() + r[2][1] * v.y() + r[2][2] * v.z();
        return new WaveVec3(x, y, z);
    }

    /**
     * Helper to build a 3x3 rotation matrix from Euler angles (Yaw, Pitch, Roll in radians).
     */
    public static double[][] createRotationMatrix(double yaw, double pitch, double roll) {
        double cy = Math.cos(yaw);
        double sy = Math.sin(yaw);
        double cp = Math.cos(pitch);
        double sp = Math.sin(pitch);
        double cr = Math.cos(roll);
        double sr = Math.sin(roll);

        // Standard Z-Y-X Tait-Bryan rotation matrix
        return new double[][] {
                { cy * cp, cy * sp * sr - sy * cr, cy * sp * cr + sy * sr },
                { sy * cp, sy * sp * sr + cy * cr, sy * sp * cr - cy * sr },
                { -sp,     cp * sr,                cp * cr }
        };
    }
}
