package com.toin.piratesableseas.ocean;

/**
 * Immutable 3D vector for high-performance physics calculations.
 * Completely standalone with zero external dependencies.
 */
public record WaveVec3(double x, double y, double z) {

    public static final WaveVec3 ZERO = new WaveVec3(0.0, 0.0, 0.0);
    public static final WaveVec3 UP = new WaveVec3(0.0, 1.0, 0.0);

    public WaveVec3 add(double dx, double dy, double dz) {
        return new WaveVec3(this.x + dx, this.y + dy, this.z + dz);
    }

    public WaveVec3 add(WaveVec3 other) {
        return new WaveVec3(this.x + other.x, this.y + other.y, this.z + other.z);
    }

    public WaveVec3 subtract(WaveVec3 other) {
        return new WaveVec3(this.x - other.x, this.y - other.y, this.z - other.z);
    }

    public WaveVec3 scale(double scalar) {
        return new WaveVec3(this.x * scalar, this.y * scalar, this.z * scalar);
    }

    public double dot(WaveVec3 other) {
        return this.x * other.x + this.y * other.y + this.z * other.z;
    }

    public WaveVec3 cross(WaveVec3 other) {
        return new WaveVec3(
                this.y * other.z - this.z * other.y,
                this.z * other.x - this.x * other.z,
                this.x * other.y - this.y * other.x
        );
    }

    public double lengthSquared() {
        return this.x * this.x + this.y * this.y + this.z * this.z;
    }

    public double length() {
        return Math.sqrt(lengthSquared());
    }

    public WaveVec3 normalize() {
        double len = length();
        if (len < 1e-9) {
            return UP;
        }
        double inv = 1.0 / len;
        return new WaveVec3(this.x * inv, this.y * inv, this.z * inv);
    }

    @Override
    public String toString() {
        return String.format("WaveVec3(%.4f, %.4f, %.4f)", x, y, z);
    }
}
