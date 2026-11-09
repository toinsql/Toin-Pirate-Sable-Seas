package com.toin.piratesableseas.ocean;

import net.minecraft.world.level.Level;

/** Low-shore return current. The M17 transition extends to 30 blocks by explicit choice. */
public final class ReturnCurrentMath {
    public static final double MAX_SPEED = 0.018;
    private static final ThreadLocal<double[]> SAMPLE =
            ThreadLocal.withInitial(() -> new double[CoastalWaveMath.SAMPLE_SIZE]);

    private ReturnCurrentMath() {}

    public static double[] sample(Level level, double x, double z, long tick, float partialTick) {
        double[] out = SAMPLE.get();
        CoastalWaveField.sample(level, x, z, tick + (double) partialTick, 1.0, 1.0, out);
        return out;
    }

    public static double speed(double distance, int type, double confidence, double highWall) {
        if (type != CoastalWaveMath.LOW_SHORE || !Double.isFinite(distance) || distance < 0.0) return 0.0;
        return MAX_SPEED * (1.0 - CoastalWaveMath.smooth(20.0, 25.0, distance))
                * Math.sqrt(Math.clamp(confidence, 0.0, 1.0)) * (1.0 - CoastalWaveMath.smooth(0.0, 0.5, highWall));
    }

    public static double speed(double[] coastal) {
        return speed(coastal[10], (int) coastal[13], coastal[12], coastal[11]);
    }

    public static double m17Scale(double distance, int type) {
        return type == CoastalWaveMath.LOW_SHORE ? CoastalWaveMath.smooth(25.0, 30.0, distance) : 1.0;
    }

    public static double m17Scale(double[] coastal) {
        return m17Scale(coastal[10], (int) coastal[13]);
    }
}
