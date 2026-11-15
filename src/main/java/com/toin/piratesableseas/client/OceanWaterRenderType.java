package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;

/**
 * Dedicated ocean water render type with depth writing enabled (COLOR_DEPTH_WRITE).
 * <p>
 * Ensures ocean water quads test against terrain, docks, and ship hulls (depth tested),
 * and write depth so front wave slopes properly occlude back wave slopes and prevent
 * wave meshes from mixing or double-tinting.
 */
public final class OceanWaterRenderType extends RenderType {
    private static net.minecraft.client.renderer.ShaderInstance shader;

    public static void registerShader(net.neoforged.neoforge.client.event.RegisterShadersEvent event) {
        try {
            event.registerShader(new net.minecraft.client.renderer.ShaderInstance(event.getResourceProvider(),
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("sableseas", "ocean_translucent"), DefaultVertexFormat.BLOCK), loaded -> shader = loaded);
        } catch (java.io.IOException ex) { throw new java.io.UncheckedIOException(ex); }
    }
    static void updateFog() { if (shader != null) OceanDistanceFog.apply(shader); }

    private static final RenderType OCEAN_WATER = RenderType.create(
            "sableseas_ocean_water",
            DefaultVertexFormat.BLOCK,
            VertexFormat.Mode.QUADS,
            262144,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> shader))
                    .setTextureState(BLOCK_SHEET_MIPPED)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setLightmapState(LIGHTMAP)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .setCullState(CULL)
                    .setWriteMaskState(COLOR_DEPTH_WRITE)
                    .createCompositeState(false));

    private OceanWaterRenderType(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize,
                                 boolean affectsCrumbling, boolean sortOnUpload, Runnable setup, Runnable clear) {
        super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setup, clear);
    }

    public static RenderType get() {
        return OCEAN_WATER;
    }
}
