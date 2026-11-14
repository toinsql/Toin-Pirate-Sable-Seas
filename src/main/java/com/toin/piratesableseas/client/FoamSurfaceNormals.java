package com.toin.piratesableseas.client;

/** Reused slopes of the already displaced mesh; no new wave evaluations or vertex allocations. */
final class FoamSurfaceNormals {
    private final float[] dx, dz;
    private int count, minX, minZ, step;

    FoamSurfaceNormals(int capacity) {
        dx = new float[capacity];
        dz = new float[capacity];
    }

    void update(float[] heights, int count, int minX, int minZ, int step) {
        this.count = count;
        this.minX = minX;
        this.minZ = minZ;
        this.step = step;
        for (int i = 0; i < count; i++) for (int j = 0; j < count; j++) {
            int left = Math.max(0, i - 1), right = Math.min(count - 1, i + 1);
            int back = Math.max(0, j - 1), front = Math.min(count - 1, j + 1);
            dx[i * count + j] = (heights[right * count + j] - heights[left * count + j]) / ((right - left) * step);
            dz[i * count + j] = (heights[i * count + front] - heights[i * count + back]) / ((front - back) * step);
        }
    }

    /** Bilinear slopes retain smooth lighting on newly clipped vertices and across quad edges. */
    void sample(double x, double z, float[] out) {
        double gx = Math.clamp((x - minX) / step, 0, count - 1);
        double gz = Math.clamp((z - minZ) / step, 0, count - 1);
        int i = Math.min((int) gx, count - 2), j = Math.min((int) gz, count - 2);
        int a = i * count + j, b = a + 1, c = a + count + 1, d = a + count;
        float u = (float) (gx - i), v = (float) (gz - j);
        float nx = -interpolate(dx[a], dx[b], dx[c], dx[d], u, v);
        float nz = -interpolate(dz[a], dz[b], dz[c], dz[d], u, v);
        float inv = (float) (1 / Math.sqrt(nx * nx + 1 + nz * nz));
        out[0] = nx * inv;
        out[1] = inv;
        out[2] = nz * inv;
    }

    private static float interpolate(float a, float b, float c, float d, float u, float v) {
        return (1 - u) * ((1 - v) * a + v * b) + u * ((1 - v) * d + v * c);
    }
}
