package com.toin.piratesableseas.anchor;

public final class AnchorTetherMath {
    private AnchorTetherMath() {}

    /**
     * Computes a one-sided tether force. When stretched, the force is
     * {@code d * (stretch * stiffness + damping * max(0, V dot (-d)))}, where d
     * points from the ship attachment toward the anchor. Damping therefore
     * opposes only motion away from the anchor and never pushes the ship away.
     */
    public static double[] tetherForce(
            double ax, double ay, double az,
            double px, double py, double pz,
            double vx, double vy, double vz,
            double ropeLength, double stiffness, double damping
    ) {
        double dx = ax - px;
        double dy = ay - py;
        double dz = az - pz;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (distance <= ropeLength || distance == 0.0) {
            return new double[] {0.0, 0.0, 0.0};
        }

        double nx = dx / distance;
        double ny = dy / distance;
        double nz = dz / distance;
        double spring = (distance - ropeLength) * stiffness;
        double awaySpeed = Math.max(0.0, vx * -nx + vy * -ny + vz * -nz);
        double magnitude = spring + damping * awaySpeed;
        return new double[] {nx * magnitude, ny * magnitude, nz * magnitude};
    }

    public static double[] horizontalDrag(double vx, double vz, double coefficient) {
        return new double[] {-vx * coefficient, -vz * coefficient};
    }

    public static double nextRopeLength(double current, double max, double speed, boolean lowering) {
        double upperBound = Math.max(0.0, max);
        double next = current + (lowering ? speed : -speed);
        return Math.max(0.0, Math.min(upperBound, next));
    }

    /** Pays out enough slack for the current separation and the next physics tick. */
    public static double freeFallLength(double current, double max, double distance, double outwardSpeed) {
        double required = distance + Math.max(0.0, outwardSpeed) / 20.0 + 0.35;
        return Math.min(Math.max(0.0, max), Math.max(current, required));
    }
}
