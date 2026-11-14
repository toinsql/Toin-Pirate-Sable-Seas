package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;

/** SDV-only transport in otherwise unused water alpha and normal x/z; restored in its vertex shader. */
final class ShaderWaterFoamConsumer implements VertexConsumer {
    private final float[][] masks = new float[3][4];
    private VertexConsumer target;
    private double camX, camZ, minX, minZ, invStep, u, v;

    VertexConsumer bind(VertexConsumer target, double camX, double camZ) {
        this.target = target;
        this.camX = camX;
        this.camZ = camZ;
        return this;
    }

    void quad(double x, double z, double step, float[] foam, float[] storm, float[] whitecaps,
            int a, int b, int c, int d, float fade, boolean base, boolean caps, boolean top) {
        minX = x; minZ = z; invStep = 1 / step;
        base &= Math.max(Math.max(foam[a], foam[b]), Math.max(foam[c], foam[d])) > 0.01f;
        caps &= Math.max(Math.max(whitecaps[a], whitecaps[b]), Math.max(whitecaps[c], whitecaps[d])) > 0.02f;
        boolean spray = Math.max(Math.max(storm[a], storm[b]), Math.max(storm[c], storm[d])) > 0.02f;
        for (int corner = 0; corner < 4; corner++) {
            int index = switch (corner) { case 0 -> a; case 1 -> b; case 2 -> c; default -> d; };
            masks[0][corner] = top && base ? quantize(foam[index] * fade) : 0;
            masks[1][corner] = top && spray ? quantize(storm[index] * fade) : 0;
            masks[2][corner] = top && caps ? quantize(whitecaps[index] * fade) : 0;
        }
    }

    private static float quantize(float mask) { return (int) (Math.clamp(mask, 0, 1) * 255) / 255f; }

    @Override public VertexConsumer addVertex(Matrix4f matrix, float x, float y, float z) {
        u = Math.clamp((x + camX - minX) * invStep, 0, 1);
        v = Math.clamp((z + camZ - minZ) * invStep, 0, 1);
        target.addVertex(matrix, x, y, z); return this;
    }
    @Override public VertexConsumer addVertex(float x, float y, float z) {
        u = Math.clamp((x + camX - minX) * invStep, 0, 1);
        v = Math.clamp((z + camZ - minZ) * invStep, 0, 1);
        target.addVertex(x, y, z); return this;
    }
    private float mask(int layer) {
        float[] values = masks[layer];
        return HullSurfaceMask.interpolate(values[0], values[1], values[2], values[3], (float) u, (float) v);
    }
    @Override public VertexConsumer setColor(int r, int g, int b, int a) { target.setColor(r, g, b, Math.round(mask(0) * 255)); return this; }
    @Override public VertexConsumer setUv(float u, float v) { target.setUv(u, v); return this; }
    @Override public VertexConsumer setUv1(int u, int v) { target.setUv1(u, v); return this; }
    @Override public VertexConsumer setUv2(int u, int v) { target.setUv2(u, v); return this; }
    @Override public VertexConsumer setNormal(float x, float y, float z) { target.setNormal(mask(1), y, mask(2)); return this; }
}
