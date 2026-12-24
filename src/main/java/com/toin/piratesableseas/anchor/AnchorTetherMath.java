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

    /** Release once the rope lifts against the joint, or the strand reaches its minimum length. */
    static boolean canLiftGroundedHead(double upwardJointImpulse, double current, double max, double reelAmount) {
        return upwardJointImpulse > 1.0e-4 || nextRopeLength(current, max, reelAmount, false) <= 1.0;
    }

    /** Rope laid out when the head bites, so the pull stays low instead of straight down through the hull. */
    static double scope(double depth, double current, double max) {
        return Math.min(Math.max(0.0, max), Math.max(current, depth * 1.6 + 2.0));
    }

    /** Slide per tick of a head that has not bitten yet, once the ship is outside the circle its rope allows. */
    static double slip(double horizontal, double depth, double length) {
        return Math.clamp((horizontal - Math.sqrt(Math.max(0.0, length * length - depth * depth))) * 0.25, 0.0, 0.5);
    }

    /** How far the dragged head climbs or drops. Positive infinity is a wall, negative infinity a cliff. */
    static double step(double ground) {
        return ground < -1.05 ? Double.NEGATIVE_INFINITY : ground > 1.05 ? Double.POSITIVE_INFINITY : ground;
    }

    /** Length a grounded anchor needs so that a rising wave can lift the hull freely. */
    static double slackFor(double depth, double current, double max) {
        return depth + 1.0 <= current ? current : Math.min(Math.max(0.0, max), depth + 2.0);
    }

    /** Horizontal speed that returns a hull to its swinging circle before the rope has to drag it down. */
    static double restrain(double horizontal, double depth, double length, double outwardSpeed) {
        double radius = Math.sqrt(Math.max(0.0, length * length - depth * depth)) - 0.5;
        double excess = horizontal - Math.max(0.0, radius);
        return excess <= 0 ? 0 : Math.min(0.35, Math.max(0.0, outwardSpeed) * 0.5 + excess * 0.08);
    }

    /** Share of a falling head's sideways speed to keep. The ship's own way carries it along, a knock from the cable does not. */
    static double sideways(double speed, double shipSpeed) {
        double allowed = Math.max(1.0, shipSpeed);
        return speed <= allowed ? 1.0 : allowed / speed;
    }

    /** Fastest fall, in blocks per second, that the last of the cable can still stop without a jerk on the bow. */
    static double fastestFall(double cableLeft) {
        return 2.0 + 3.0 * Math.max(0.0, cableLeft);
    }

    /** Pays out enough slack for the current separation and the next physics tick. */
    public static double freeFallLength(double current, double max, double distance, double outwardSpeed) {
        double required = distance + Math.max(0.0, outwardSpeed) / 20.0 + 0.35;
        return Math.min(Math.max(0.0, max), Math.max(current, required));
    }
}
