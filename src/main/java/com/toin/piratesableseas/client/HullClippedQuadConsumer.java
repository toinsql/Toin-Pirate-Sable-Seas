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
    private int next;
    private int corner;
    private boolean underside;
    private double camY;

    HullClippedQuadConsumer(boolean water) {
        this.water = water;
    }

    VertexConsumer bind(VertexConsumer consumer, HullSurfaceMask mask, boolean underside, double camY) {
        this.target = consumer;
        this.mask = mask;
        this.underside = underside;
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
            emitVertex(0, 0);
            emitVertex(underside ? 1 : 0, underside ? 0 : 1);
            emitVertex(1, 1);
            emitVertex(underside ? 0 : 1, underside ? 1 : 0);
            return;
        }
        for (int polygon = 0; polygon < clip.polygonCount(); polygon++) {
            float u = clip.u(polygon, 0), v = clip.v(polygon, 0);
            for (int i = 1; i + 1 < clip.vertexCount(polygon); i++) {
                int second = underside ? i + 1 : i;
                int third = underside ? i : i + 1;
                emitVertex(u, v);
                emitVertex(clip.u(polygon, second), clip.v(polygon, second));
                float endU = clip.u(polygon, third), endV = clip.v(polygon, third);
                emitVertex(endU, endV);
                // The buffers use QUADS. The repeated corner makes the second triangle degenerate.
                emitVertex(endU, endV);
            }
        }
    }

    private void emitVertex(float u, float v) {
        float y;
        if (mask.subdivisions() > 0) {
            y = (float) (contactCell.height(u, v) + layerOffset - camY);
            u = (cellX + (fineX + u) / fineSteps) / mask.subdivisions();
            v = (cellZ + (fineZ + v) / fineSteps) / mask.subdivisions();
        } else {
            y = sample(1, u, v);
        }
        VertexConsumer vertex = target.addVertex(matrix, sample(0, u, v), y, sample(2, u, v))
                .setColor(Math.round(sample(3, u, v)), Math.round(sample(4, u, v)),
                        Math.round(sample(5, u, v)), Math.round(sample(6, u, v)))
                .setUv(sample(7, u, v), sample(8, u, v))
                .setUv2(Math.round(sample(9, u, v)), Math.round(sample(10, u, v)));
        if (water) vertex.setNormal(0, underside ? -1 : 1, 0);
    }

    private float sample(int attribute, float u, float v) {
        return HullSurfaceMask.interpolate(corners[0][attribute], corners[1][attribute],
                corners[2][attribute], corners[3][attribute], u, v);
    }
}
