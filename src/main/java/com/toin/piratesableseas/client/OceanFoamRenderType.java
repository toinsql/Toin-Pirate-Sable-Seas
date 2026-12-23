package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.platform.NativeImage;
import com.toin.piratesableseas.ocean.FoamSettings;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.OceanConfig;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

import java.io.IOException;
import java.io.UncheckedIOException;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;
import java.util.LinkedHashMap;

/**
 * Textured ocean foam overlay render type, using Physics Mod's foam texture and foam material shader
 * (see {@code ocean_foam.fsh}).
 */
public final class OceanFoamRenderType extends RenderType {

    public static final ResourceLocation FOAM_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("sableseas", "textures/ocean/foam.png");

    private static ShaderInstance foamShader;
    private static final ResourceLocation SHADER_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("sableseas", "dynamic/shader_foam");
    private static DynamicTexture shaderTexture;
    private static net.minecraft.client.renderer.texture.AbstractTexture exactSource;
    private static double shaderContrast = Double.NaN;
    private static boolean shaderTextureFailed;
    private static MultiBufferSource.BufferSource shaderBuffers;
    private static MultiBufferSource.BufferSource oceanBuffers;
    private static ByteBufferBuilder shaderFoamBuffer, shaderWhitecapsBuffer, shaderWaterBuffer, shaderSharedBuffer;
    private static ByteBufferBuilder exactFoamBuffer, exactWhitecapsBuffer;
    private static final RenderType SHADER_FOAM = shaderMaterial("sableseas_shader_foam");
    private static final RenderType SHADER_WHITECAPS = shaderMaterial("sableseas_shader_whitecaps");
    private static final RenderType EXACT_FOAM = shaderMaterial("sableseas_exact_foam", FOAM_TEXTURE, false);
    private static final RenderType EXACT_WHITECAPS = shaderMaterial("sableseas_exact_whitecaps", FOAM_TEXTURE, false);

    private static RenderType shaderMaterial(String name) {
        return shaderMaterial(name, SHADER_TEXTURE, true);
    }

    private static RenderType shaderMaterial(String name, ResourceLocation texture, boolean mipmap) {
        return RenderType.create(name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 262144, false, true,
                RenderType.CompositeState.builder()
                        // Iris replaces this standard shader with the pack's native lit material.
                        .setShaderState(new ShaderStateShard(GameRenderer::getRendertypeEntityTranslucentShader))
                        .setTextureState(new TextureStateShard(texture, true, mipmap))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setLightmapState(LIGHTMAP).setOverlayState(OVERLAY)
                        .setDepthTestState(LEQUAL_DEPTH_TEST).setCullState(CULL)
                        .setLayeringState(POLYGON_OFFSET_LAYERING).setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false));
    }

    public static RenderType shaderFoam() { return SdvFoam.active() ? EXACT_FOAM : SHADER_FOAM; }
    public static RenderType shaderWhitecaps() { return SdvFoam.active() ? EXACT_WHITECAPS : SHADER_WHITECAPS; }

    /** The three unshaded passes are emitted together and flushed in depth/overlay order. */
    static MultiBufferSource.BufferSource oceanBuffers() {
        if (oceanBuffers == null) {
            var fixed = new LinkedHashMap<RenderType, ByteBufferBuilder>();
            fixed.put(OceanWaterRenderType.get(), new ByteBufferBuilder(262144));
            fixed.put(FOAM, new ByteBufferBuilder(262144));
            fixed.put(WHITECAPS, new ByteBufferBuilder(262144));
            oceanBuffers = MultiBufferSource.immediateWithBuffers(fixed, new ByteBufferBuilder(256));
        }
        return oceanBuffers;
    }

    /** Separate fixed buffers keep interleaved overlay vertices alive until the water is flushed. */
    public static MultiBufferSource.BufferSource shaderBuffers() {
        if (shaderBuffers == null) {
            shaderFoamBuffer = new ByteBufferBuilder(262144);
            shaderWhitecapsBuffer = new ByteBufferBuilder(262144);
            shaderSharedBuffer = new ByteBufferBuilder(256);
            shaderWaterBuffer = new ByteBufferBuilder(262144);
            exactFoamBuffer = new ByteBufferBuilder(262144);
            exactWhitecapsBuffer = new ByteBufferBuilder(262144);
            var fixed = new LinkedHashMap<RenderType, ByteBufferBuilder>();
            fixed.put(SHADER_FOAM, shaderFoamBuffer);
            fixed.put(SHADER_WHITECAPS, shaderWhitecapsBuffer);
            fixed.put(EXACT_FOAM, exactFoamBuffer);
            fixed.put(EXACT_WHITECAPS, exactWhitecapsBuffer);
            fixed.put(RenderType.translucent(), shaderWaterBuffer);
            shaderBuffers = MultiBufferSource.immediateWithBuffers(fixed, shaderSharedBuffer);
        }
        return shaderBuffers;
    }

    /** Render-thread only, before vertex loops. Rebuilds only on reload or contrast changes. */
    public static boolean prepareShaderTexture() {
        if (SdvFoam.active()) {
            var texture = Minecraft.getInstance().getTextureManager().getTexture(FOAM_TEXTURE);
            if (exactSource != texture) { texture.setFilter(true, false); exactSource = texture; }
            return true;
        }
        double contrast = FoamSettings.get().contrast();
        if (shaderTexture != null && shaderContrast == contrast) return true;
        if (shaderTextureFailed) return false;
        Minecraft mc = Minecraft.getInstance();
        try (var stream = mc.getResourceManager().open(FOAM_TEXTURE)) {
            NativeImage image = NativeImage.read(stream);
            try {
                int[] palette = new int[256];
                for (int i = 0; i < palette.length; i++) palette[i] = ShaderFoamMath.texturePixel(i, contrast);
                for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
                    image.setPixelRGBA(x, y, palette[image.getPixelRGBA(x, y) & 255]);
                }
                if (shaderTexture != null) mc.getTextureManager().release(SHADER_TEXTURE);
                shaderTexture = new DynamicTexture(image);
                image = null; // DynamicTexture owns this image until the next reload.
                mc.getTextureManager().register(SHADER_TEXTURE, shaderTexture);
                shaderTexture.bind();
                int levels = 31 - Integer.numberOfLeadingZeros(Math.max(shaderTexture.getPixels().getWidth(), shaderTexture.getPixels().getHeight()));
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, levels);
                GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
                shaderTexture.setFilter(true, true);
                shaderContrast = contrast;
                return true;
            } finally { if (image != null) image.close(); }
        } catch (IOException ex) {
            shaderTextureFailed = true;
            return false;
        }
    }

    public static void releaseShaderResources() {
        if(litWater!=null) {litWater.destroyBuffers();litWater=null;}
        exactSource = null;
        if (shaderTexture != null) Minecraft.getInstance().getTextureManager().release(SHADER_TEXTURE);
        shaderTexture = null;
        shaderContrast = Double.NaN;
        shaderTextureFailed = false;
        if (shaderBuffers != null) {
            shaderFoamBuffer.close();
            shaderWhitecapsBuffer.close();
            shaderSharedBuffer.close();
            shaderWaterBuffer.close();
            exactFoamBuffer.close();
            exactWhitecapsBuffer.close();
            shaderBuffers = null;
            shaderFoamBuffer = shaderWhitecapsBuffer = shaderWaterBuffer = shaderSharedBuffer = null;
        }
    }

    private static com.mojang.blaze3d.pipeline.TextureTarget litWater;
    // Snapshot once, before either foam layer. Reading the current output attachment
    // directly would introduce a texture feedback loop on Iris.
    private static void captureHighlights() {
        var target=Minecraft.getInstance().getMainRenderTarget();
        int w=target.width,h=target.height;
        int read=org.lwjgl.opengl.GL30.glGetInteger(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER_BINDING);
        int draw=org.lwjgl.opengl.GL30.glGetInteger(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        try {
            if(litWater==null || litWater.width!=w || litWater.height!=h) {
                if(litWater!=null) litWater.destroyBuffers();
                litWater=new com.mojang.blaze3d.pipeline.TextureTarget(w,h,false,Minecraft.ON_OSX);
            }
            org.lwjgl.opengl.GL30.glBindFramebuffer(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER,target.frameBufferId);
            org.lwjgl.opengl.GL30.glBindFramebuffer(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER,litWater.frameBufferId);
            org.lwjgl.opengl.GL30.glBlitFramebuffer(0,0,w,h,0,0,w,h,GL11.GL_COLOR_BUFFER_BIT,GL11.GL_NEAREST);
            foamShader.setSampler("LitWater",litWater.getColorTextureId());
        } finally {
            org.lwjgl.opengl.GL30.glBindFramebuffer(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER,read);
            org.lwjgl.opengl.GL30.glBindFramebuffer(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER,draw);
        }
    }
    private static boolean overLitWater;
    static void composite(boolean foam,boolean whitecaps) {
        if(!foam && !whitecaps) return;
        if(foamShader!=null) captureHighlights();
        overLitWater=true;
        try {
            var overlays=oceanBuffers();
            if (foam) overlays.endBatch(FOAM);
            if (whitecaps) overlays.endBatch(WHITECAPS);
        } finally {
            overLitWater=false;
        }
    }

    // Screen blend over the final Iris image: D + (1-D)*coverage*foam. Sun glints
    // retain their energy and the destination alpha stays intact.
    private static final TransparencyStateShard FOAM_BLEND = new TransparencyStateShard("sableseas_foam", () -> {
        if (foamShader!=null) foamShader.safeGetUniform("OverLitWater").set(overLitWater?1:0);
        RenderSystem.enableBlend();
        if (overLitWater) RenderSystem.blendFuncSeparate(GL11.GL_ONE_MINUS_DST_COLOR,GL11.GL_ONE,GL11.GL_ZERO,GL11.GL_ONE);
        else RenderSystem.defaultBlendFunc();
    }, () -> {
        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();
    });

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
                    .setTransparencyState(FOAM_BLEND)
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
                    .setTextureState(new TextureStateShard(FOAM_TEXTURE, true, false))
                    .setTransparencyState(FOAM_BLEND)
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

    public static RenderType getWhitecaps() {
        return WHITECAPS;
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
                    shader -> { foamShader = shader; releaseShaderResources(); });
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
        OceanConfig cfg = com.toin.piratesableseas.ocean.RegionalSea.config(camX,camZ);
        if (foamShader.getUniform("WaveDirection") != null) {
            foamShader.getUniform("WaveDirection").set(
                    (float) cfg.windDirX(),
                    (float) cfg.windDirZ(),
                    (float) cfg.windSpeed()
            );
        }
        FoamSettings fs = FoamSettings.get();
        if (foamShader.getUniform("FoamBrightness") != null) {
            foamShader.getUniform("FoamBrightness").set((float) fs.brightness());
        }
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
