package com.toin.piratesableseas.ocean;

/** Pure coastal geometry and surface math. All sampling writes into caller-owned storage. */
public final class CoastalWaveMath {

    public static final int UNKNOWN = 0;
    public static final int LOW_SHORE = 1;
    public static final int HIGH_WALL = 2;
    public static final int NONE = 3;
    public static final int SEARCH_RADIUS = 52;
    public static final int SAMPLE_SIZE = 14;
    public static final double WAVE_NUMBER = 2.0 * Math.PI / 16.0;
    public static final double FREQUENCY = 2.0 * Math.PI / 6.0;

    @FunctionalInterface
    public interface GridQuery {
        /** Low word: packed distance/class/enclosure; high word: float readiness weight. */
        long node(int x, int z, double tick);

        default double readinessDerivative(int x, int z, double tick) { return 0.0; }
    }

    private CoastalWaveMath() {}

    public static int classify(boolean complete, boolean connected, boolean supported, int heightMask) {
        if (!complete) return UNKNOWN;
        if (!connected || !supported) return NONE;
        if (heightMask < 0 || heightMask > 15 || (heightMask & (heightMask + 1)) != 0) return UNKNOWN;
        return heightMask == 15 ? HIGH_WALL : LOW_SHORE;
    }

    public static boolean isSupported(int continuousSolidDepth, int adjacentSeabedDepth) {
        return adjacentSeabedDepth > 0 && continuousSolidDepth >= adjacentSeabedDepth;
    }

    public static double envelope(double distance, double highWall) {
        if (!Double.isFinite(distance) || distance < 0.0) return 0.0;
        double low = smooth(20.0, 50.0, distance) * (1.0 - smooth(48.0, 50.0, distance));
        double high = 1.0 - smooth(23.0, 25.0, distance);
        return low + (high - low) * Math.clamp(highWall, 0.0, 1.0);
    }

    public static double distanceToColumn(double x, double z, int landX, int landZ) {
        double dx = Math.max(0.0, Math.max(landX - x, x - (landX + 1.0)));
        double dz = Math.max(0.0, Math.max(landZ - z, z - (landZ + 1.0)));
        return Math.hypot(dx, dz);
    }

    /** Squared distance in half-block units, for column centers within the same search area. */
    static int squaredHalfBlockDistance(int x, int z, int landX, int landZ) {
        return squaredHalfBlockOffset(x, landX) + squaredHalfBlockOffset(z, landZ);
    }

    static int squaredHalfBlockOffset(int coordinate, int column) {
        int offset = Math.max(0, 2 * Math.abs(coordinate - column) - 1);
        return offset * offset;
    }

    /** A supercover traversal: neither side of a diagonal corner may hide an obstruction. */
    public static boolean clearWaterPath(EnclosureMath.SolidGridQuery water, int x, int z, int landX, int landZ) {
        int dx = landX - x;
        int dz = landZ - z;
        int nx = Math.abs(dx);
        int nz = Math.abs(dz);
        int sx = Integer.signum(dx);
        int sz = Integer.signum(dz);
        int ix = 0;
        int iz = 0;
        if (!water.isSolid(x, z)) return false;
        while (ix < nx || iz < nz) {
            long tx = (1L + 2L * ix) * nz;
            long tz = (1L + 2L * iz) * nx;
            if (tx == tz) {
                if (!water.isSolid(x + sx, z) || !water.isSolid(x, z + sz)) return false;
                x += sx;
                z += sz;
                ix++;
                iz++;
            } else if (tx < tz) {
                x += sx;
                ix++;
            } else {
                z += sz;
                iz++;
            }
            if (x == landX && z == landZ) return true;
            if (!water.isSolid(x, z)) return false;
        }
        return false;
    }

    public static int pack(double distance, int type, double enclosure) {
        int d = (int) Math.round(Math.clamp(distance, 0.0, SEARCH_RADIUS) * 128.0);
        int amp = (int) Math.round(Math.clamp(enclosure, 0.0, 1.0) * 255.0);
        return d | ((type & 3) << 13) | (amp << 15);
    }

    public static long readyNode(int packed, float readiness) {
        return (packed & 0xFFFFFFFFL) | ((long) Float.floatToRawIntBits(readiness) << 32);
    }

    public static double smooth(double a, double b, double x) {
        double t = Math.clamp((x - a) / (b - a), 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }

    public static double slope(double a, double b, double x) {
        if (x <= a || x >= b) return 0.0;
        double t = (x - a) / (b - a);
        return 6.0 * t * (1.0 - t) / (b - a);
    }

    /** Output: height, dHeight/dX, dHeight/dZ, dHeight/dSecond, activity, travelX, travelZ. */
    public static void sample(GridQuery grid, double x, double z, double tick, double amplitude,
                              double speedScale, double[] out) {
        sampleColumns(grid, x, z, tick, out, true);
        double d = out[0];
        double dX = out[1];
        double dZ = out[2];
        double high = out[3];
        double confidence = out[6];
        out[10] = d;
        out[11] = high;
        out[12] = confidence;
        double low = smooth(20.0, 50.0, d) * (1.0 - smooth(48.0, 50.0, d));
        double lowSlope = slope(20.0, 50.0, d) * (1.0 - smooth(48.0, 50.0, d))
                - smooth(20.0, 50.0, d) * slope(48.0, 50.0, d);
        double wall = 1.0 - smooth(23.0, 25.0, d);
        double wallSlope = -slope(23.0, 25.0, d);
        double blend = low + (wall - low) * high;
        double e = blend * confidence;
        double eD = (lowSlope + (wallSlope - lowSlope) * high) * confidence;
        double eX = eD * dX + (wall - low) * out[4] * confidence + blend * out[7];
        double eZ = eD * dZ + (wall - low) * out[5] * confidence + blend * out[8];
        // A constant phase moves to decreasing distance (towards the nearest shoreline).
        double omega = FREQUENCY * speedScale;
        double phase = WAVE_NUMBER * d + omega * tick / 20.0;
        double crest = 0.5 * (1.0 + Math.cos(phase));
        double derivative = -0.5 * Math.sin(phase);
        out[0] = amplitude * e * crest;
        out[1] = amplitude * (eX * crest + e * derivative * WAVE_NUMBER * dX);
        out[2] = amplitude * (eZ * crest + e * derivative * WAVE_NUMBER * dZ);
        out[3] = amplitude * (e * derivative * omega + blend * out[9] * crest);
        out[4] = e;
        writeShoreDirection(dX, dZ, out);
        out[7] = amplitude * e * omega * 0.5 * Math.cos(phase);
    }

    /** Distance, direction, wall blend and confidence used by shore foam and return currents. */
    static void sampleShore(GridQuery grid, double x, double z, double tick, double[] out) {
        sampleColumns(grid, x, z, tick, out, false);
        out[10] = out[0];
        out[11] = out[3];
        out[12] = out[6];
        writeShoreDirection(out[1], out[2], out);
        for (int i = 0; i <= 4; i++) out[i] = 0.0;
    }

    private static void sampleColumns(GridQuery grid, double x, double z, double tick, double[] out,
                                      boolean withWaveDerivatives) {
        for (int i = 0; i < SAMPLE_SIZE; i++) out[i] = 0.0;
        int bx = (int) Math.floor(x - 0.5);
        int bz = (int) Math.floor(z - 0.5);
        double tx = x - 0.5 - bx;
        double tz = z - 0.5 - bz;
        for (int iz = 0; iz < 2; iz++) {
            double wz = iz == 0 ? 1.0 - tz : tz;
            double dz = iz == 0 ? -1.0 : 1.0;
            for (int ix = 0; ix < 2; ix++) {
                double wx = ix == 0 ? 1.0 - tx : tx;
                double dx = ix == 0 ? -1.0 : 1.0;
                long node = grid.node(bx + ix, bz + iz, tick);
                int packed = (int) node;
                int type = (packed >>> 13) & 3;
                double d = (packed & 8191) / 128.0;
                double high = type == HIGH_WALL ? 1.0 : 0.0;
                double confidence = (type == LOW_SHORE || type == HIGH_WALL)
                        ? ((packed >>> 15) & 255) / 255.0 * Float.intBitsToFloat((int) (node >>> 32)) : 0.0;
                out[0] += d * wx * wz;
                out[1] += d * dx * wz;
                out[2] += d * wx * dz;
                out[3] += high * wx * wz;
                out[6] += confidence * wx * wz;
                if (withWaveDerivatives) {
                    out[4] += high * dx * wz;
                    out[5] += high * wx * dz;
                    out[7] += confidence * dx * wz;
                    out[8] += confidence * wx * dz;
                    if (type == LOW_SHORE || type == HIGH_WALL) {
                        out[9] += ((packed >>> 15) & 255) / 255.0
                                * grid.readinessDerivative(bx + ix, bz + iz, tick) * wx * wz;
                    }
                }
            }
        }
    }

    private static void writeShoreDirection(double dX, double dZ, double[] out) {
        double length = Math.hypot(dX, dZ);
        out[5] = length > 1e-6 ? -dX / length : 0.0;
        out[6] = length > 1e-6 ? -dZ / length : 0.0;
    }
}
