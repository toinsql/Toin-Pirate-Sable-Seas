package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.toin.piratesableseas.hull.HullQuadClip;
import org.joml.Matrix4f;

/** Captures four ocean vertices, then emits only the visible pieces using their interpolated attributes. */
final class HullClippedQuadConsumer implements VertexConsumer {
    private final float[][] corners = new float[4][11];
    private final boolean water;
    private VertexConsumer target;
    private HullSurfaceMask mask;
    private final HullSurfaceMask contactCell = new HullSurfaceMask();
    private int cellX, cellZ, fineX, fineZ, fineSteps;
    private double layerOffset;
    private Matrix4f matrix;
    private final double[] down = new double[3];
    private int next;
    private int corner;
    private boolean underside;
    private boolean faceCamera;
    private double camY;

    HullClippedQuadConsumer(boolean water) {
        this.water = water;
    }

    VertexConsumer bind(VertexConsumer consumer, HullSurfaceMask mask, boolean underside, double camY) {
        return bind(consumer, mask, underside, camY, false);
    }

    VertexConsumer bind(VertexConsumer consumer, HullSurfaceMask mask, boolean underside, double camY, boolean faceCamera) {
        this.target = consumer;
        this.mask = mask;
        this.underside = underside;
        this.faceCamera = faceCamera;
        this.camY = camY;
        this.next = 0;
        return this;
    }

    @Override
    public VertexConsumer addVertex(Matrix4f matrix, float x, float y, float z) {
        this.matrix = matrix;
        return addVertex(x, y, z);
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        corner = underside ? (4 - next) & 3 : next;
        next++;
        float[] vertex = corners[corner];
        vertex[0] = x;
        vertex[1] = y;
        vertex[2] = z;
        return this;
    }

    @Override
    public VertexConsumer setColor(int r, int g, int b, int a) {
        float[] vertex = corners[corner];
        vertex[3] = r;
        vertex[4] = g;
        vertex[5] = b;
        vertex[6] = a;
        return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
        corners[corner][7] = u;
        corners[corner][8] = v;
        return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
        return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
        corners[corner][9] = u;
        corners[corner][10] = v;
        if (!water && next == 4) emit();
        return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
        if (water && next == 4) emit();
        return this;
    }

    private void emit() {
        layerOffset = water ? 0 : corners[0][1] + camY - mask.surfaceY();
        int size = mask.subdivisions();
        if (size == 0) {
            if (!water) mask.includeRaisedSurface(layerOffset);
            emitPieces(mask.clip());
        } else {
            for (cellX = 0; cellX < size; cellX++) for (cellZ = 0; cellZ < size; cellZ++) {
                fineSteps = mask.cellSubdivisions(cellX, cellZ);
                for (fineX = 0; fineX < fineSteps; fineX++) for (fineZ = 0; fineZ < fineSteps; fineZ++) {
                    mask.sampleCell(cellX, cellZ, fineX, fineZ, fineSteps, contactCell);
                    if (!water) contactCell.includeRaisedSurface(layerOffset);
                    emitPieces(contactCell.clip());
                }
            }
        }
        next = 0;
    }

    private void emitPieces(HullQuadClip clip) {
        if (clip.isFull()) {
            boolean reverse = underside;
            if (faceCamera) {
                reverse = reverseForCamera(0, 0, 0, 1, 1, 1);
                boolean second = reverseForCamera(0, 0, 1, 1, 1, 0);
                if (reverse != second) {
                    emitTriangle(0, 0, 0, 1, 1, 1, reverse);
                    emitTriangle(0, 0, 1, 1, 1, 0, second);
                    return;
                }
            }
            emitVertex(0, 0, reverse);
            emitVertex(reverse ? 1 : 0, reverse ? 0 : 1, reverse);
            emitVertex(1, 1, reverse);
            emitVertex(reverse ? 0 : 1, reverse ? 1 : 0, reverse);
            return;
        }
        for (int polygon = 0; polygon < clip.polygonCount(); polygon++) {
            float u = clip.u(polygon, 0), v = clip.v(polygon, 0);
            for (int i = 1; i + 1 < clip.vertexCount(polygon); i++) {
                float bu = clip.u(polygon, i), bv = clip.v(polygon, i);
                float cu = clip.u(polygon, i + 1), cv = clip.v(polygon, i + 1);
                emitTriangle(u, v, bu, bv, cu, cv, faceCamera ? reverseForCamera(u, v, bu, bv, cu, cv) : underside);
            }
        }
        if (water && !underside) emitOpenings(clip);
    }

    /**
     * The hull holds the sea back at its skin. Through a gap in that skin the cut would show the unlit seabed,
     * so the water standing against the gap gets a face of its own. Only the dry side can see it.
     */
    private void emitOpenings(HullQuadClip clip) {
        HullSurfaceMask cell = mask.subdivisions() == 0 ? mask : contactCell;
        double width = cell.width();
        for (int polygon = 0; polygon < clip.polygonCount(); polygon++) {
            int count = clip.vertexCount(polygon);
            double centerU = 0, centerV = 0;
            for (int i = 0; i < count; i++) { centerU += clip.u(polygon, i) / count; centerV += clip.v(polygon, i) / count; }
            for (int i = 0; i < count; i++) {
                float au = clip.u(polygon, i), av = clip.v(polygon, i);
                float bu = clip.u(polygon, (i + 1) % count), bv = clip.v(polygon, (i + 1) % count);
                double nu = bv - av, nv = au - bu, length = Math.hypot(nu, nv);
                if (length * width < 1e-5) continue;
                double mu = (au + bu) * .5, mv = (av + bv) * .5;
                if (nu * (mu - centerU) + nv * (mv - centerV) < 0) length = -length;
                nu /= length; nv /= length;
                float x = sample(0, parentU((float) mu), parentV((float) mv)), z = sample(2, parentU((float) mu), parentV((float) mv));
                if (x * nu + z * nv >= 0 || x * x + z * z > OPENING_RANGE * OPENING_RANGE) continue;
                // One edge can run past planks and gaps alike, so each short stretch is tested by itself.
                int parts = Math.max(1, (int) Math.ceil(Math.abs(length) * width / OPENING_PART));
                for (int part = 0; part < parts; part++) {
                    float from = part / (float) parts, to = (part + 1) / (float) parts;
                    emitOpening(clip, cell, width, au + (bu - au) * from, av + (bv - av) * from,
                            au + (bu - au) * to, av + (bv - av) * to, nu, nv);
                }
            }
        }
    }

    private void emitOpening(HullQuadClip clip, HullSurfaceMask cell, double width,
            float au, float av, float bu, float bv, double nu, double nv) {
        double beyondU = (au + bu) * .5 + nu * SKIN / width, beyondV = (av + bv) * .5 + nv * SKIN / width;
        // Seams between pieces and between neighbouring quads are not edges of the sea.
        if (clip.covers(beyondU, beyondV) || !cell.opening(beyondU, beyondV, OPENING_REACH, down)) return;
        double depth = -down[1] / width;
        float lowAu = (float) Math.clamp(au - nu * depth, 0, 1), lowAv = (float) Math.clamp(av - nv * depth, 0, 1);
        float lowBu = (float) Math.clamp(bu - nu * depth, 0, 1), lowBv = (float) Math.clamp(bv - nv * depth, 0, 1);
        // Counter-clockwise as seen from the dry side.
        if ((bu - au) * nv - (bv - av) * nu > 0) {
            float t = au; au = bu; bu = t; t = av; av = bv; bv = t;
            t = lowAu; lowAu = lowBu; lowBu = t; t = lowAv; lowAv = lowBv; lowBv = t;
        }
        emitFace(au, av, au, av, false);
        emitFace(au, av, lowAu, lowAv, true);
        emitFace(bu, bv, lowBu, lowBv, true);
        emitFace(bu, bv, bu, bv, false);
    }

    private static final double SKIN = .02, OPENING_REACH = 3, OPENING_RANGE = 24, OPENING_PART = .25;

    private void emitFace(float u, float v, float textureU, float textureV, boolean bottom) {
        float y = surfaceY(u, v);
        u = parentU(u); v = parentV(v);
        textureU = parentU(textureU); textureV = parentV(textureV);
        float x = sample(0, u, v), z = sample(2, u, v);
        if (bottom) { x += (float) down[0]; y += (float) down[1]; z += (float) down[2]; }
        target.addVertex(matrix, x, y, z)
                .setColor(Math.round(sample(3, u, v)), Math.round(sample(4, u, v)),
                        Math.round(sample(5, u, v)), Math.round(sample(6, u, v)))
                .setUv(sample(7, textureU, textureV), sample(8, textureU, textureV))
                .setUv2(Math.round(sample(9, u, v)), Math.round(sample(10, u, v)))
                .setNormal(0, 1, 0);
    }

    private void emitTriangle(float u, float v, float bu, float bv, float cu, float cv, boolean reverse) {
        emitVertex(u, v, reverse);
        emitVertex(reverse ? cu : bu, reverse ? cv : bv, reverse);
        float endU = reverse ? bu : cu, endV = reverse ? bv : cv;
        emitVertex(endU, endV, reverse);
        // The buffers use QUADS. The repeated corner makes the second triangle degenerate.
        emitVertex(endU, endV, reverse);
    }

    // Iris culls the back face of terrain water regardless of the camera's local waterline.
    private boolean reverseForCamera(float u, float v, float bu, float bv, float cu, float cv) {
        float x = sample(0, parentU(u), parentV(v)), y = surfaceY(u, v), z = sample(2, parentU(u), parentV(v));
        float bx = sample(0, parentU(bu), parentV(bv)) - x, by = surfaceY(bu, bv) - y;
        float bz = sample(2, parentU(bu), parentV(bv)) - z;
        float cx = sample(0, parentU(cu), parentV(cv)) - x, cy = surfaceY(cu, cv) - y;
        float cz = sample(2, parentU(cu), parentV(cv)) - z;
        return (by * cz - bz * cy) * x + (bz * cx - bx * cz) * y + (bx * cy - by * cx) * z > 0;
    }

    private float parentU(float u) { return mask.subdivisions() == 0 ? u : (cellX + (fineX + u) / fineSteps) / mask.subdivisions(); }
    private float parentV(float v) { return mask.subdivisions() == 0 ? v : (cellZ + (fineZ + v) / fineSteps) / mask.subdivisions(); }

    private float surfaceY(float u, float v) {
        return mask.subdivisions() == 0 ? sample(1, u, v) : (float) (contactCell.height(u, v) + layerOffset - camY);
    }

    private void emitVertex(float u, float v, boolean reverse) {
        float y = surfaceY(u, v);
        u = parentU(u);
        v = parentV(v);
        VertexConsumer vertex = target.addVertex(matrix, sample(0, u, v), y, sample(2, u, v))
                .setColor(Math.round(sample(3, u, v)), Math.round(sample(4, u, v)),
                        Math.round(sample(5, u, v)), Math.round(sample(6, u, v)))
                .setUv(sample(7, u, v), sample(8, u, v))
                .setUv2(Math.round(sample(9, u, v)), Math.round(sample(10, u, v)));
        if (water) vertex.setNormal(0, reverse ? -1 : 1, 0);
    }

    private float sample(int attribute, float u, float v) {
        return HullSurfaceMask.interpolate(corners[0][attribute], corners[1][attribute],
                corners[2][attribute], corners[3][attribute], u, v);
    }
}
