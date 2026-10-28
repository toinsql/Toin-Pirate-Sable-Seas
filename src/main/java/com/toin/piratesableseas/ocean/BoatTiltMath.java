package com.toin.piratesableseas.ocean;

/**
 * Pure static mathematical helper for boat pitch and roll tilt holding,
 * blending upon water contact, and decay toward level ground.
 * Has zero Minecraft / NeoForge dependencies so it can be evaluated identically
 * across client rendering, server physics, and pure unit tests.
 */
public final class BoatTiltMath {

    private BoatTiltMath() {
        // Pure static utility class
    }

    /**
     * Holds current tilt unchanged.
     * Documented intent: preserves boat pitch/roll orientation with no decay
     * while airborne over ocean waves.
     *
     * @param current current tilt in degrees
     * @return unchanged current tilt
     */
    public static float holdTilt(float current) {
        return current;
    }

    /**
     * Decays a tilt angle toward zero (level) at a given rate.
     * Clamped so that |result| < 0.01 returns 0.0f.
     *
     * @param current current tilt in degrees
     * @param rate    decay rate per tick (e.g. 0.1f)
     * @return decayed tilt in degrees, or 0.0f when close to level
     */
    public static float decayToLevel(float current, float rate) {
        float result = current * (1.0f - rate);
        if (Math.abs(result) < 0.01f) {
            return 0.0f;
        }
        return result;
    }

    /**
     * Smoothly blends from a held airborne tilt to the target water tilt
     * using cubic smoothstep interpolation:
     * t = clamp(ticksSinceContact / (float) blendTicks, 0, 1)
     * s = t * t * (3 - 2 * t)
     * result = held + (target - held) * s
     *
     * @param held              tilt value captured when boat left water
     * @param target            target tilt value computed from wave surface
     * @param ticksSinceContact ticks elapsed since re-entering water
     * @param blendTicks        total duration of blending in ticks
     * @return interpolated tilt in degrees
     */
    public static float blendToTarget(float held, float target, int ticksSinceContact, int blendTicks) {
        if (blendTicks <= 0 || ticksSinceContact >= blendTicks) {
            return target;
        }
        if (ticksSinceContact <= 0) {
            return held;
        }
        float t = Math.max(0.0f, Math.min(1.0f, ticksSinceContact / (float) blendTicks));
        float s = t * t * (3.0f - 2.0f * t);
        return held + (target - held) * s;
    }

    /**
     * Clamps a tilt angle within [-maxDeg, maxDeg].
     *
     * @param deg    tilt angle in degrees
     * @param maxDeg maximum absolute tilt angle in degrees
     * @return clamped tilt angle in [-maxDeg, maxDeg]
     */
    public static float clampTilt(float deg, float maxDeg) {
        float max = Math.abs(maxDeg);
        if (deg > max) {
            return max;
        }
        if (deg < -max) {
            return -max;
        }
        return deg;
    }
}
