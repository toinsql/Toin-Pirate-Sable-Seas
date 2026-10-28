package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.toin.piratesableseas.SableSeasConfig;
import com.toin.piratesableseas.ocean.FoamSettings;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.OceanConfig;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * Textured ocean foam overlay render type, using Physics Mod's foam texture and foam material shader
 * (see {@code ocean_foam.fsh}).
 */
public final class OceanFoamRenderType extends RenderType {

    public static final ResourceLocation FOAM_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("sableseas", "textures/ocean/foam.png");
    public static final ResourceLocation CAUSTICS_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("sableseas", "textures/ocean/water_caustics_transparent.png");
    public static final ResourceLocation WHITECAPS_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("sableseas", "textures/ocean/whitecaps_transparent.png");
    public static final ResourceLocation WAVE_PEAK_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("sableseas", "textures/ocean/wave_peak_white_transparent.png");
    public static final ResourceLocation CAUSTICS_MINECRAFT_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("sableseas", "textures/ocean/water_caustics_minecraft.png");
    public static final ResourceLocation WHITECAPS_MINECRAFT_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("sableseas", "textures/ocean/whitecaps_minecraft.png");
    public static final ResourceLocation WAVE_PEAK_MINECRAFT_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("sableseas", "textures/ocean/wave_peak_white_minecraft.png");

    private static ShaderInstance foamShader;

    private static final RenderType FOAM = RenderType.create(
            "sableseas_ocean_foam",
            DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,
            VertexFormat.Mode.QUADS,
            262144,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> foamShader))
                    .setTextureState(new TextureStateShard(FOAM_TEXTURE, true, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setLightmapState(LIGHTMAP)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .setCullState(CULL)
                    .setLayeringState(POLYGON_OFFSET_LAYERING)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    private static final RenderType CAUSTICS = RenderType.create(
            "sableseas_ocean_caustics",
            DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,
            VertexFormat.Mode.QUADS,
            262144,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> foamShader != null ? foamShader : GameRenderer.getRendertypeTranslucentShader()))
                    .setTextureState(new TextureStateShard(CAUSTICS_TEXTURE, true, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setLightmapState(LIGHTMAP)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .setCullState(CULL)
                    .setLayeringState(POLYGON_OFFSET_LAYERING)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    private static final RenderType CAUSTICS_RETRO = RenderType.create(
            "sableseas_ocean_caustics_retro",
            DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,
            VertexFormat.Mode.QUADS,
            262144,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> foamShader != null ? foamShader : GameRenderer.getRendertypeTranslucentShader()))
                    .setTextureState(new TextureStateShard(CAUSTICS_MINECRAFT_TEXTURE, true, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setLightmapState(LIGHTMAP)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .setCullState(CULL)
                    .setLayeringState(POLYGON_OFFSET_LAYERING)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    private static final RenderType WHITECAPS = RenderType.create(
            "sableseas_ocean_whitecaps",
            DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,
            VertexFormat.Mode.QUADS,
            262144,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> foamShader != null ? foamShader : GameRenderer.getRendertypeTranslucentShader()))
                    .setTextureState(new TextureStateShard(WHITECAPS_TEXTURE, true, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setLightmapState(LIGHTMAP)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .setCullState(CULL)
                    .setLayeringState(POLYGON_OFFSET_LAYERING)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    private static final RenderType WHITECAPS_RETRO = RenderType.create(
            "sableseas_ocean_whitecaps_retro",
            DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,
            VertexFormat.Mode.QUADS,
            262144,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> foamShader != null ? foamShader : GameRenderer.getRendertypeTranslucentShader()))
                    .setTextureState(new TextureStateShard(WHITECAPS_MINECRAFT_TEXTURE, true, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setLightmapState(LIGHTMAP)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .setCullState(CULL)
                    .setLayeringState(POLYGON_OFFSET_LAYERING)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    private static final RenderType WAVE_PEAK = RenderType.create(
            "sableseas_ocean_wave_peak",
            DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,
            VertexFormat.Mode.QUADS,
            262144,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> foamShader != null ? foamShader : GameRenderer.getRendertypeTranslucentShader()))
                    .setTextureState(new TextureStateShard(WAVE_PEAK_TEXTURE, true, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setLightmapState(LIGHTMAP)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .setCullState(CULL)
                    .setLayeringState(POLYGON_OFFSET_LAYERING)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    private static final RenderType WAVE_PEAK_RETRO = RenderType.create(
            "sableseas_ocean_wave_peak_retro",
            DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,
            VertexFormat.Mode.QUADS,
            262144,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> foamShader != null ? foamShader : GameRenderer.getRendertypeTranslucentShader()))
                    .setTextureState(new TextureStateShard(WAVE_PEAK_MINECRAFT_TEXTURE, true, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setLightmapState(LIGHTMAP)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .setCullState(CULL)
                    .setLayeringState(POLYGON_OFFSET_LAYERING)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    private OceanFoamRenderType(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize,
                                boolean affectsCrumbling, boolean sortOnUpload, Runnable setup, Runnable clear) {
        super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setup, clear);
    }

    public static RenderType get() {
        return FOAM;
    }

    public static RenderType getCaustics() {
        return SableSeasConfig.Resolved.useMinecraftRetroTextures() ? CAUSTICS_RETRO : CAUSTICS;
    }

    public static RenderType getWhitecaps() {
        return SableSeasConfig.Resolved.useMinecraftRetroTextures() ? WHITECAPS_RETRO : WHITECAPS;
    }

    public static RenderType getWavePeak() {
        return SableSeasConfig.Resolved.useMinecraftRetroTextures() ? WAVE_PEAK_RETRO : WAVE_PEAK;
    }

    public static boolean isReady() {
        return foamShader != null;
    }

    public static void onRegisterShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            ResourceLocation.fromNamespaceAndPath("sableseas", "ocean_foam"),
                            DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP),
                    shader -> foamShader = shader);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to load sableseas ocean_foam shader", e);
        }
    }

    /** Pushes per-frame uniforms; call before flushing the foam buffer. */
    public static void updateUniforms(float timeSec) {
        updateUniforms(timeSec, 0.0, 63.0, 0.0);
    }

    public static void updateUniforms(float timeSec, double camX, double camY, double camZ) {
        if (foamShader == null) return;
        if (foamShader.getUniform("FoamTime") != null) {
            foamShader.getUniform("FoamTime").set(timeSec);
        }
        if (foamShader.getUniform("CameraPosition") != null) {
            foamShader.getUniform("CameraPosition").set((float) camX, (float) camY, (float) camZ);
        }
        if (foamShader.getUniform("SeaLevel") != null) {
            foamShader.getUniform("SeaLevel").set((float) GerstnerOcean.getSeaLevel());
        }
        OceanConfig cfg = GerstnerOcean.getConfig();
        if (foamShader.getUniform("WaveDirection") != null) {
            foamShader.getUniform("WaveDirection").set(
                    (float) cfg.windDirX(),
                    (float) cfg.windDirZ(),
                    (float) cfg.windSpeed()
            );
        }
        FoamSettings fs = FoamSettings.get();
        if (foamShader.getUniform("FoamParams") != null) {
            foamShader.getUniform("FoamParams").set(
                    (float) fs.density(),
                    (float) fs.opacity(),
                    (float) fs.contrast(),
                    (float) fs.textureScale()
            );
        }
        if (foamShader.getUniform("FoamDynamics") != null) {
            foamShader.getUniform("FoamDynamics").set(
                    (float) fs.drift(),
                    (float) fs.mixing(),
                    (float) fs.stretch(),
                    (float) fs.heightGain()
            );
        }
    }
}
