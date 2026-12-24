package com.toin.piratesableseas.client;

import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.hull.HullQuadClip;

/** Render-thread scratch space for clipping an ocean or wake quad. */
public final class HullSurfaceMask {
    private final double[][] corners = new double[4][3];
    private final HullQuadClip clip = new HullQuadClip();
    private final HullQuadClip overlayClip = new HullQuadClip();
    private HullQuadClip activeClip = clip;
    private final double[][] raised = new double[4][3];
    private HullInteriorQuery.RenderHulls hulls;
    private HullWaveContact contact;
    private int size;

    void sampleOcean(HullWaveContact field, HullInteriorQuery.RenderHulls hulls, double x0, double x1,
            double z0, double z1, float y00, float y01, float y11, float y10) {
        if (!field.affects((int) x0, (int) z0, (int) (x1 - x0))) {
            sample(hulls, x0, x1, z0, z1, y00, y01, y11, y10);
            return;
        }
        this.hulls = hulls;
        this.contact = field;
        size = (int) (x1 - x0);
        set(0, x0, y00, z0);
        set(1, x0, y01, z1);
        set(2, x1, y11, z1);
        set(3, x1, y10, z0);
    }

    int subdivisions() { return size; }

    int cellSubdivisions(int i, int j) {
        return contact.affects((int) corners[0][0] + i, (int) corners[0][2] + j, 1) ? HullWaveContact.STEPS : 1;
    }

    void sampleCell(int i, int j, int fineX, int fineZ, int steps, HullSurfaceMask cell) {
        double u = i + fineX / (double) steps, v = j + fineZ / (double) steps;
        double step = 1.0 / steps;
        double x = corners[0][0] + u, z = corners[0][2] + v;
        cell.sample(hulls, x, x + step, z, z + step, cellHeight(u, v), cellHeight(u, v + step),
                cellHeight(u + step, v + step), cellHeight(u + step, v));
    }

    private float cellHeight(double i, double j) {
        return height((float) (i / size), (float) (j / size))
                + contact.at(corners[0][0] + i, corners[0][2] + j);
    }

    float height(float u, float v) {
        return interpolate((float) corners[0][1], (float) corners[1][1],
                (float) corners[2][1], (float) corners[3][1], u, v);
    }

    public void sample(HullInteriorQuery.RenderHulls hulls, double x0, double x1, double z0, double z1,
            float y00, float y01, float y11, float y10) {
        size = 0;
        clip.reset();
        activeClip = clip;
        this.hulls = hulls;
        set(0, x0, y00, z0);
        set(1, x0, y01, z1);
        set(2, x1, y11, z1);
        set(3, x1, y10, z0);
        if (hulls.isEmpty()) return;
        double minY = Math.min(Math.min(y00, y01), Math.min(y11, y10));
        double maxY = Math.max(Math.max(y00, y01), Math.max(y11, y10));
        hulls.clip(clip, corners, x0, x1, minY, maxY, z0, z1);
    }

    public HullQuadClip clip() { return activeClip; }

    double width() { return corners[2][0] - corners[0][0]; }

    /** Looks for an opening of the hull under this point of the surface. */
    boolean opening(double u, double v, double reach, double[] down) {
        return hulls != null && hulls.opening(corners[0][0] + width() * u, height((float) u, (float) v),
                corners[0][2] + (corners[2][2] - corners[0][2]) * v, reach, down);
    }

    public double surfaceY() { return corners[0][1]; }

    /** Also exclude the overlay's displayed height on a tilted hull. */
    public void includeRaisedSurface(double offset) {
        activeClip = clip;
        if (hulls == null || hulls.isEmpty() || Math.abs(offset) < 1e-6) return;
        // Every foam layer starts from the water mask. A prior storm/whitecap layer
        // must not leave its extra cut in the next layer's geometry.
        overlayClip.copyFrom(clip);
        activeClip = overlayClip;
        double minY = Double.POSITIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < 4; i++) {
            raised[i][0] = corners[i][0];
            raised[i][1] = corners[i][1] + offset;
            raised[i][2] = corners[i][2];
            minY = Math.min(minY, raised[i][1]);
            maxY = Math.max(maxY, raised[i][1]);
        }
        hulls.clip(overlayClip, raised, corners[0][0], corners[2][0], minY, maxY, corners[0][2], corners[2][2]);
    }

    public boolean isEmpty() { return size == 0 && activeClip.isEmpty(); }
    public boolean isFull() { return size == 0 && activeClip.isFull(); }

    private void set(int corner, double x, double y, double z) {
        double[] point = corners[corner];
        point[0] = x;
        point[1] = y;
        point[2] = z;
    }

    /** Interpolate within the same two triangles as the original quad. */
    public static float interpolate(float a, float b, float c, float d, float u, float v) {
        if (u <= v) return a * (1 - v) + b * (v - u) + c * u;
        return a * (1 - u) + c * v + d * (u - v);
    }
}
