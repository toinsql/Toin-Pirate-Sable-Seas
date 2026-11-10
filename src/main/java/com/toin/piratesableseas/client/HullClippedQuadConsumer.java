package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;

/** Captures four ocean vertices, then emits only the visible pieces using their interpolated attributes. */
final class HullClippedQuadConsumer implements VertexConsumer {
    private final float[][] corners = new float[4][11];
    private final boolean water;
    private VertexConsumer target;
    private HullSurfaceMask mask;
    private Matrix4f matrix;
    private int next;
    private int corner;
    private boolean underside;

    HullClippedQuadConsumer(boolean water) {
        this.water = water;
    }

    VertexConsumer bind(VertexConsumer consumer, HullSurfaceMask mask, boolean underside) {
        this.target = consumer;
        this.mask = mask;
        this.underside = underside;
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
        corner = underside ? 3 - next : next;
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
        int steps = mask.steps();
        for (int i = 0; i < steps; i++) {
            float u0 = (float) i / steps, u1 = (float) (i + 1) / steps;
            for (int j = 0; j < steps; j++) {
                if (!mask.isVisible(i, j)) continue;
                float v0 = (float) j / steps, v1 = (float) (j + 1) / steps;
                if (underside) {
                    emitVertex(u1, v0);
                    emitVertex(u1, v1);
                    emitVertex(u0, v1);
                    emitVertex(u0, v0);
                } else {
                    emitVertex(u0, v0);
                    emitVertex(u0, v1);
                    emitVertex(u1, v1);
                    emitVertex(u1, v0);
                }
            }
        }
        next = 0;
    }

    private void emitVertex(float u, float v) {
        VertexConsumer vertex = target.addVertex(matrix, sample(0, u, v), sample(1, u, v), sample(2, u, v))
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
