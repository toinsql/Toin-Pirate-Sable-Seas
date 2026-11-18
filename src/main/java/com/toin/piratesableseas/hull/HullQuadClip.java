package com.toin.piratesableseas.hull;

/** Subtracts plot-space boxes from two surface triangles, keeping the original UV coordinates. */
public final class HullQuadClip {
    private static final int MAX_POLYGONS = 256;
    private static final int MAX_COORDS = 64;
    private static final double EPSILON = 1e-9;
    private final Polygons first = new Polygons();
    private final Polygons second = new Polygons();
    private final double[] work = new double[MAX_COORDS];
    private final double[] inside = new double[MAX_COORDS];
    private final double[][] planes = new double[6][4];
    private Polygons result = first;
    private boolean changed;
    private boolean overflow;

    private static final class Polygons {
        final double[][] uv = new double[MAX_POLYGONS][MAX_COORDS];
        final int[] size = new int[MAX_POLYGONS];
        final int[] triangle = new int[MAX_POLYGONS];
        int count;

        boolean add(double[] coords, int length, int side) {
            if (count == MAX_POLYGONS) return false;
            System.arraycopy(coords, 0, uv[count], 0, length);
            size[count] = length;
            triangle[count++] = side;
            return true;
        }
    }

    public void reset() {
        result = first;
        changed = false;
        overflow = false;
        first.count = 2;
        first.size[0] = first.size[1] = 6;
        first.triangle[0] = 0;
        first.triangle[1] = 1;
        double[] a = first.uv[0], b = first.uv[1];
        a[0] = a[1] = a[2] = 0;
        a[3] = a[4] = a[5] = 1;
        b[0] = b[1] = b[5] = 0;
        b[2] = b[3] = b[4] = 1;
    }

    public boolean isFull() { return !changed || overflow; }

    /** Copies a clipping result into preallocated storage for an independent overlay pass. */
    public void copyFrom(HullQuadClip source) {
        if (source == this) return;
        result = first;
        result.count = 0;
        changed = source.changed;
        overflow = source.overflow;
        for (int i = 0; i < source.result.count; i++) {
            first.add(source.result.uv[i], source.result.size[i], source.result.triangle[i]);
        }
    }
    public boolean isEmpty() { return !overflow && result.count == 0; }
    public int polygonCount() { return result.count; }
    public int vertexCount(int polygon) { return result.size[polygon] / 2; }
    public float u(int polygon, int vertex) { return (float) result.uv[polygon][vertex * 2]; }
    public float v(int polygon, int vertex) { return (float) result.uv[polygon][vertex * 2 + 1]; }

    public void subtractViewColumn(double[][] corners, HullInteriorMap.Box box, double cameraX, double cameraY, double cameraZ) {
        double height = cameraY - box.minY();
        if (!Double.isFinite(height) || height <= 0.01) { subtract(corners, box); return; }
        // A perspective pyramid from the rim to the eye, not an upward world-space chimney.
        // Evaluate planes relative to the eye to retain precision in distant plot coordinates.
        plane(0, height, box.minX() - cameraX, 0, 0);
        plane(1, -height, cameraX - box.maxX(), 0, 0);
        plane(2, 0, 1, 0, height);
        plane(3, 0, -1, 0, 0);
        plane(4, 0, box.minZ() - cameraZ, height, 0);
        plane(5, 0, cameraZ - box.maxZ(), -height, 0);
        subtractPlanes(corners, cameraX, cameraY, cameraZ);
    }

    /** Corner order is 00, 01, 11, 10. Local XYZ is affine on each of the original triangles. */
    public void subtract(double[][] corners, HullInteriorMap.Box box) {
        plane(0, 1, 0, 0, 0); plane(1, -1, 0, 0, box.maxX() - box.minX());
        plane(2, 0, 1, 0, 0); plane(3, 0, -1, 0, box.maxY() - box.minY());
        plane(4, 0, 0, 1, 0); plane(5, 0, 0, -1, box.maxZ() - box.minZ());
        subtractPlanes(corners, box.minX(), box.minY(), box.minZ());
    }

    private void plane(int i, double x, double y, double z, double offset) {
        double length = Math.sqrt(x * x + y * y + z * z);
        planes[i][0] = x / length; planes[i][1] = y / length;
        planes[i][2] = z / length; planes[i][3] = offset / length;
    }

    private double distance(double[] point, double[] plane, double x, double y, double z) {
        return plane[0] * (point[0] - x) + plane[1] * (point[1] - y) + plane[2] * (point[2] - z) + plane[3];
    }

    private void subtractPlanes(double[][] corners, double x, double y, double z) {
        if (overflow || result.count == 0) return;
        Polygons next = result == first ? second : first;
        next.count = 0;
        for (int polygon = 0; polygon < result.count; polygon++) {
            int side = result.triangle[polygon];
            int length = result.size[polygon];
            int checkpoint = next.count;
            System.arraycopy(result.uv[polygon], 0, work, 0, length);
            for (int plane = 0; plane < 6 && length >= 6; plane++) {
                double[] coefficients = planes[plane];
                double offset = distance(corners[0], coefficients, x, y, z);
                double first = distance(corners[side == 0 ? 1 : 3], coefficients, x, y, z);
                double opposite = distance(corners[2], coefficients, x, y, z);
                double du = side == 0 ? opposite - first : first - offset;
                double dv = side == 0 ? first - offset : opposite - first;
                if (Math.abs(offset) < EPSILON && Math.abs(du) < EPSILON && Math.abs(dv) < EPSILON) continue;
                if (length + 2 > MAX_COORDS || next.count == MAX_POLYGONS) {
                    overflow = true;
                    return;
                }
                int outer = clip(work, length, next.uv[next.count], -offset, -du, -dv);
                if (area(next.uv[next.count], outer) > EPSILON) {
                    next.size[next.count] = outer;
                    next.triangle[next.count++] = side;
                }
                length = clip(work, length, inside, offset, du, dv);
                System.arraycopy(inside, 0, work, 0, length);
            }
            if (area(work, length) > EPSILON) {
                changed = true;
            } else {
                // This polygon missed the box. Keep it intact instead of splitting
                // it along planes that did not actually subtract any area.
                next.count = checkpoint;
                if (!next.add(result.uv[polygon], result.size[polygon], side)) {
                    overflow = true;
                    return;
                }
            }
        }
        result = next;
    }

    private static int clip(double[] src, int length, double[] dst, double offset, double du, double dv) {
        if (length == 0) return 0;
        int count = 0;
        double a = src[length - 2], b = src[length - 1];
        double previous = offset + du * a + dv * b;
        for (int i = 0; i < length; i += 2) {
            double u = src[i], v = src[i + 1];
            double distance = offset + du * u + dv * v;
            if ((previous < 0 && distance > 0) || (previous > 0 && distance < 0)) {
                double t = previous / (previous - distance);
                dst[count++] = a + (u - a) * t;
                dst[count++] = b + (v - b) * t;
            }
            if (distance >= 0) {
                dst[count++] = u;
                dst[count++] = v;
            }
            a = u;
            b = v;
            previous = distance;
        }
        return count;
    }

    private static double area(double[] uv, int length) {
        if (length < 6) return 0;
        double twiceArea = 0;
        for (int i = 0, j = length - 2; i < length; j = i, i += 2) {
            twiceArea += uv[j] * uv[i + 1] - uv[i] * uv[j + 1];
        }
        return Math.abs(twiceArea) * 0.5;
    }
}
