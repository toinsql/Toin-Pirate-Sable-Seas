package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.toin.piratesableseas.ocean.FoamSettings;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;

/** Reusable adapter into Iris's lit entity-translucent material, after hull clipping. */
final class ShaderFoamConsumer implements VertexConsumer {
    private VertexConsumer target;
    private double m00, m01, m11, du, dv, camY, seaLevel, crest;
    private FoamSettings settings;
    private FoamSurfaceNormals surface;
    private double camX, camZ, vertexX, vertexZ;
    private final float[] normal = new float[3];
    private boolean exactCoverage;
    private double inverseRangeSquared;

    void surface(FoamSurfaceNormals surface, double camX, double camZ) {
        this.surface = surface;
        this.camX = camX;
        this.camZ = camZ;
    }

    VertexConsumer bind(VertexConsumer target, FoamSettings settings, double time, double windX, double windZ,
            double windSpeed, double uvScale, double camY, double seaLevel) {
        this.target = target;
        this.settings = settings;
        this.camY = camY;
        this.seaLevel = seaLevel;
        exactCoverage = SdvFoam.active();
        // The late Photon batch no longer receives the pack's distance fog.
        inverseRangeSquared = 0;
        if (OceanShaderPass.lateFoam()) {
            double range = 16.0 * net.minecraft.client.Minecraft.getInstance().options.getEffectiveRenderDistance();
            inverseRangeSquared = 1.0 / (range * range);
        }
        surface = null;
        double length = Math.hypot(windX, windZ);
        if (length < 0.001) { windX = 0.8480481; windZ = 0.5299193; }
        else { windX /= length; windZ /= length; }
        double stretch = 1 + 0.4 * settings.stretch(), scale = settings.textureScale();
        m00 = (windX * windX / stretch + windZ * windZ * stretch) * scale;
        m01 = windX * windZ * (1 / stretch - stretch) * scale;
        m11 = (windZ * windZ / stretch + windX * windX * stretch) * scale;
        double drift = time * (0.50 + 0.03 * windSpeed) * settings.drift() * uvScale;
        du = windX * drift;
        dv = windZ * drift;
        return this;
    }

    @Override public VertexConsumer addVertex(Matrix4f matrix, float x, float y, float z) {
        crest = y + camY - seaLevel;
        vertexX = x + camX;
        vertexZ = z + camZ;
        target.addVertex(matrix, x, y, z);
        return this;
    }

    @Override public VertexConsumer addVertex(float x, float y, float z) {
        crest = y + camY - seaLevel;
        vertexX = x + camX;
        vertexZ = z + camZ;
        target.addVertex(x, y, z);
        return this;
    }

    @Override public VertexConsumer setColor(int r, int g, int b, int a) {
        double brightness = settings.brightness();
        if (inverseRangeSquared > 0) {
            double dx = vertexX - camX, dz = vertexZ - camZ;
            double distanceSquared = (dx * dx + dz * dz) * inverseRangeSquared;
            a = (int) Math.round(a * Math.clamp((0.64 - distanceSquared) / 0.48, 0, 1));
        }
        target.setColor((int) Math.clamp(Math.round(r * brightness * 0.96), 0, 255),
                (int) Math.clamp(Math.round(g * brightness * 0.98), 0, 255),
                (int) Math.clamp(Math.round(b * brightness), 0, 255),
                exactCoverage ? a : Math.round(255 * ShaderFoamMath.vertexAlpha(a / 255f, settings.density(), settings.opacity(), crest, settings.heightGain())));
        return this;
    }

    @Override public VertexConsumer setUv(float u, float v) {
        if (exactCoverage) { target.setUv(u, v); return this; }
        double x = u - du, z = v - dv;
        target.setUv((float) (x * m00 + z * m01), (float) (x * m01 + z * m11));
        return this;
    }

    @Override public VertexConsumer setUv1(int u, int v) { return this; }
    @Override public VertexConsumer setUv2(int u, int v) {
        target.setUv2(u, v).setOverlay(OverlayTexture.NO_OVERLAY);
        if (surface == null) target.setNormal(0, 1, 0);
        else {
            surface.sample(vertexX, vertexZ, normal);
            target.setNormal(normal[0], normal[1], normal[2]);
        }
        return this;
    }
    @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
}
