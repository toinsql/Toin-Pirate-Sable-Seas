package com.toin.piratesableseas.hull;

/** Quaternion-based world-to-local conversion for a unit orientation quaternion. */
public final class HullTransformMath {
    private HullTransformMath() {}

    public static void worldToLocal(double px, double py, double pz, double ox, double oy, double oz,
            double qx, double qy, double qz, double qw, double[] out) {
        double x = px - ox, y = py - oy, z = pz - oz;
        double tx = 2.0 * (-qy * z + qz * y);
        double ty = 2.0 * (-qz * x + qx * z);
        double tz = 2.0 * (-qx * y + qy * x);
        out[0] = x + qw * tx - qy * tz + qz * ty;
        out[1] = y + qw * ty - qz * tx + qx * tz;
        out[2] = z + qw * tz - qx * ty + qy * tx;
    }

    /** Applies the unit orientation and transformed plot origin to a local point. */
    public static void localToWorld(double x, double y, double z, double ox, double oy, double oz,
            double qx, double qy, double qz, double qw, double[] out) {
        double tx = 2.0 * (qy * z - qz * y);
        double ty = 2.0 * (qz * x - qx * z);
        double tz = 2.0 * (qx * y - qy * x);
        out[0] = ox + x + qw * tx + qy * tz - qz * ty;
        out[1] = oy + y + qw * ty + qz * tx - qx * tz;
        out[2] = oz + z + qw * tz + qx * ty - qy * tx;
    }
}
