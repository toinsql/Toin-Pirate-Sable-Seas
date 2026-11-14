package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

/** Depth-tested underwater background at the loaded ocean boundary, behind translucent water. */
final class OceanDistanceFog extends RenderType {
    private static final double[] DEPTHS = {0, 1, 3, 8, 32, 128, 512};
    private static final Matrix4f MATRIX = new Matrix4f();
    private static final RenderType TYPE = RenderType.create("sableseas_ocean_distance_fog",
            DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 4096, false, false,
            CompositeState.builder().setShaderState(new ShaderStateShard(GameRenderer::getPositionColorShader))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setDepthTestState(LEQUAL_DEPTH_TEST)
                    .setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
    private static double top, radius;
    private static float red, green, blue;

    private OceanDistanceFog(String name, VertexFormat format, VertexFormat.Mode mode, int size,
            boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
        super(name, format, mode, size, crumbling, sort, setup, clear);
    }

    static void prepare(Matrix4f matrix, double cameraY, double sea, int oceanRadius, int terrainRadius,
            int fogColour, int waterColour, float daylight) {
        MATRIX.set(matrix);
        top = sea - cameraY;
        radius = OceanDistanceFogMath.radius(oceanRadius, terrainRadius);
        red = (((fogColour >> 16) & 255) * 0.8f + ((waterColour >> 16) & 255) * 0.2f) / 255f * daylight;
        green = (((fogColour >> 8) & 255) * 0.8f + ((waterColour >> 8) & 255) * 0.2f) / 255f * daylight;
        blue = ((fogColour & 255) * 0.8f + (waterColour & 255) * 0.2f) / 255f * daylight;
    }

    static void draw() {
        // No ceiling: sky/air rays cannot intersect this geometry. No depth writes:
        // water, glass and marine-view depth keep their existing behavior.
        var buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int side = 0; side < 4; side++) {
            double x0 = side == 0 || side == 3 ? -radius : radius;
            double z0 = side < 2 ? -radius : radius;
            double x1 = side < 2 ? radius : -radius;
            double z1 = side == 0 || side == 3 ? -radius : radius;
            for (int band = 0; band + 1 < DEPTHS.length; band++) {
                double a = DEPTHS[band], b = DEPTHS[band + 1];
                vertex(buffer, x0, top - a, z0, OceanDistanceFogMath.opacity(a));
                vertex(buffer, x1, top - a, z1, OceanDistanceFogMath.opacity(a));
                vertex(buffer, x1, top - b, z1, OceanDistanceFogMath.opacity(b));
                vertex(buffer, x0, top - b, z0, OceanDistanceFogMath.opacity(b));
            }
        }
        vertex(buffer, -radius, top - 512, -radius, 1);
        vertex(buffer, radius, top - 512, -radius, 1);
        vertex(buffer, radius, top - 512, radius, 1);
        vertex(buffer, -radius, top - 512, radius, 1);
        TYPE.draw(buffer.buildOrThrow());
    }

    private static void vertex(VertexConsumer buffer, double x, double y, double z, float alpha) {
        buffer.addVertex(MATRIX, (float) x, (float) y, (float) z).setColor(red, green, blue, alpha);
    }
}
