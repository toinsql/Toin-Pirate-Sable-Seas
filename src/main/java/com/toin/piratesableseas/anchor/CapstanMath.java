package com.toin.piratesableseas.anchor;

/** Small, coordinate-independent calculations for the four capstan handles. */
final class CapstanMath {
    static final int HANDLES = 4;

    private CapstanMath() {}

    static double handleAngle(double ropeLength, int slot) {
        return ropeLength * Math.PI / 4.0 + slot * Math.PI / 2.0;
    }

    static double angleDifference(double to, double from) {
        return Math.atan2(Math.sin(to - from), Math.cos(to - from));
    }

    static int nearestFreeSlot(boolean[] occupied, double ropeLength, double playerAngle) {
        int nearest = -1;
        double smallestTurn = Double.POSITIVE_INFINITY;
        for (int i = 0; i < HANDLES; i++) {
            if (occupied[i]) continue;
            double turn = Math.abs(angleDifference(handleAngle(ropeLength, i), playerAngle));
            if (turn < smallestTurn) { smallestTurn = turn; nearest = i; }
        }
        return nearest;
    }

    static double forwardWork(double previousAngle, double angle) {
        return Math.min(0.2, Math.max(0.0, -angleDifference(angle, previousAngle)));
    }

    static double ropeReeledForWork(double angularWork) {
        return angularWork / (Math.PI / 4.0);
    }

    static double smoothVisualLength(double current, double target) {
        double difference = target - current;
        return Math.abs(difference) < 1.0e-4 ? target : current + difference * 0.45;
    }

    static double approachAngle(double currentAngle, double targetAngle, double radius) {
        double turn = angleDifference(targetAngle, currentAngle);
        if (radius > 0.9 && Math.abs(turn) > Math.PI / 3.0) {
            return currentAngle + Math.copySign(Math.min(Math.abs(turn), 0.15), turn);
        }
        return targetAngle;
    }
}
