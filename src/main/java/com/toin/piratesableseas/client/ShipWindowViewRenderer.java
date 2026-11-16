package com.toin.piratesableseas.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.lwjgl.BufferUtils;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import static org.lwjgl.opengl.GL33C.*;

/** Nearby visible-glass compositor; does not use M7's shader or Veil's shader rewriting. */
public final class ShipWindowViewRenderer {
    private static RenderTarget scene, ocean;
    private static int program, vao;
    private static boolean captured, failed;
    private static final Matrix4f inverse = new Matrix4f(), toHull = new Matrix4f();
    private static final Quaternionf rotation = new Quaternionf();
    private static final FloatBuffer matrix = BufferUtils.createFloatBuffer(16);
    private static java.util.List<HullInteriorQuery.RenderHulls.WaterView> visibleViews = java.util.List.of();

    private ShipWindowViewRenderer() {}

    public static boolean handlesCamera(double y) {
        return y >= GerstnerOcean.getSeaLevel() || !visibleViews.isEmpty();
    }

    public static void render(RenderLevelStageEvent event) {
        var stage = event.getStage();
        if (stage != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES && stage != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        Minecraft mc = Minecraft.getInstance();
        var camera = event.getCamera().getPosition();
        if (mc.level == null || mc.level.dimension() != Level.OVERWORLD) { captured = false; visibleViews = java.util.List.of(); return; }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        RenderTarget main = mc.getMainRenderTarget();
        if (stage == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            var clip = new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
            visibleViews = HullInteriorQuery.renderHulls(mc.level, partial)
                    .windowViews(camera.x, camera.y, camera.z, ShipWindowVisibility.RANGE).stream()
                    .filter(view -> ShipWindowVisibility.visible(view, camera, clip)).toList();
            if (visibleViews.isEmpty() || !prepareProgram()) { captured = false; return; }
            SdvMarineView.PARAMETERS.zero(); // Select this pass before Iris deferred uniforms are consumed.
            int read = glGetInteger(GL_READ_FRAMEBUFFER_BINDING), draw = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
            if (scene == null || scene.width != main.width || scene.height != main.height) {
                destroyTargets();
                scene = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
                ocean = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
            }
            scene.copyDepthFrom(main);
            ocean.copyDepthFrom(main);
            glBindFramebuffer(GL_READ_FRAMEBUFFER, read); glBindFramebuffer(GL_DRAW_FRAMEBUFFER, draw);
            captured = true;
            return;
        }
        if (!captured) return;
        captured = false;
        for (var view : visibleViews) draw(event, view);
    }

    private static void draw(RenderLevelStageEvent event, HullInteriorQuery.RenderHulls.WaterView view) {
        Minecraft mc = Minecraft.getInstance();
        var camera = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        RenderTarget main = mc.getMainRenderTarget();
        MarineViewRenderer.prepareNativeTextures(view.map(), view.sublevel(), mc.level, camera.x, camera.z);
        glBindFramebuffer(GL_READ_FRAMEBUFFER, main.frameBufferId);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, scene.frameBufferId);
        glBlitFramebuffer(0, 0, main.width, main.height, 0, 0, main.width, main.height, GL_COLOR_BUFFER_BIT, GL_NEAREST);
        main.bindWrite(true);
        inverse.set(event.getProjectionMatrix()).mul(event.getModelViewMatrix()).invert();
        rotation.set((float) -view.qx(), (float) -view.qy(), (float) -view.qz(), (float) view.qw());
        toHull.identity().scale((float) (1 / view.sx()), (float) (1 / view.sy()), (float) (1 / view.sz())).rotate(rotation);
        int previousProgram = glGetInteger(GL_CURRENT_PROGRAM), previousVao = glGetInteger(GL_VERTEX_ARRAY_BINDING);
        int active = glGetInteger(GL_ACTIVE_TEXTURE);
        int[] textures = {scene.getColorTextureId(), scene.getDepthTextureId(), ocean.getDepthTextureId(),
                MarineViewRenderer.nativeBoxesTexture(), MarineViewRenderer.nativeWavesTexture()};
        int[] oldTextures = new int[5];
        boolean depth = glIsEnabled(GL_DEPTH_TEST), blend = glIsEnabled(GL_BLEND), cull = glIsEnabled(GL_CULL_FACE);
        boolean depthMask = glGetBoolean(GL_DEPTH_WRITEMASK);
        try {
            glUseProgram(program); glBindVertexArray(vao);
            String[] samplers = {"SceneColor", "SceneDepth", "OceanDepth", "HullBoxes", "WaveField"};
            for (int i = 0; i < 5; i++) {
                glActiveTexture(GL_TEXTURE0 + i); oldTextures[i] = glGetInteger(GL_TEXTURE_BINDING_2D);
                glBindTexture(GL_TEXTURE_2D, textures[i]); glUniform1i(location(samplers[i]), i);
            }
            uniformMatrix("InverseView", inverse); uniformMatrix("ToHull", toHull);
            glUniform3f(location("HullCamera"), (float) view.x(), (float) view.y(), (float) view.z());
            glUniform3f(location("HullSize"), view.map().maxX() - view.map().minX() + 1,
                    view.map().maxY() - view.map().minY() + 1, view.map().maxZ() - view.map().minZ() + 1);
            glUniform2f(location("GridOrigin"), MarineViewRenderer.nativeGridX() - (float) camera.x,
                    MarineViewRenderer.nativeGridZ() - (float) camera.z);
            glUniform1f(location("CameraY"), (float) camera.y);
            glUniform1f(location("SeaLevel"), (float) GerstnerOcean.getSeaLevel());
            glUniform1f(location("PartialTick"), partial);
            glUniform1i(location("BoxCount"), view.map().renderBoxes().size());
            glUniform1i(location("GlassCount"), MarineViewRenderer.nativeGlassCount());
            // Use the same blended biome tint as the wave vertices, darkened for
            // the water beyond the pane rather than the submerged-camera blue.
            int tint = OceanRenderer.sampleWaterColor((float) camera.x, (float) camera.z);
            float daylight = 0.18f + 0.82f * Math.max(0, (float) Math.cos(mc.level.getTimeOfDay(partial) * Math.PI * 2));
            float brightness = 0.62f * daylight / 255f;
            glUniform3f(location("WaterColor"), ((tint >> 16) & 255) * brightness,
                    ((tint >> 8) & 255) * brightness, (tint & 255) * brightness);
            RenderSystem.disableDepthTest(); RenderSystem.depthMask(false);
            RenderSystem.disableBlend(); RenderSystem.disableCull();
            glDrawArrays(GL_TRIANGLES, 0, 3);
        } finally {
            for (int i = 0; i < 5; i++) { glActiveTexture(GL_TEXTURE0 + i); glBindTexture(GL_TEXTURE_2D, oldTextures[i]); }
            glActiveTexture(active); glUseProgram(previousProgram); glBindVertexArray(previousVao);
            RenderSystem.depthMask(depthMask);
            if (depth) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
            if (blend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
            if (cull) RenderSystem.enableCull(); else RenderSystem.disableCull();
        }
    }

    public static void captureOceanDepth() {
        if (!captured || ocean == null) return;
        int read = glGetInteger(GL_READ_FRAMEBUFFER_BINDING), draw = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        ocean.copyDepthFrom(Minecraft.getInstance().getMainRenderTarget());
        glBindFramebuffer(GL_READ_FRAMEBUFFER, read); glBindFramebuffer(GL_DRAW_FRAMEBUFFER, draw);
    }

    private static int location(String name) { return glGetUniformLocation(program, name); }
    private static void uniformMatrix(String name, Matrix4f value) {
        matrix.clear(); value.get(matrix); glUniformMatrix4fv(location(name), false, matrix);
    }

    private static boolean prepareProgram() {
        if (program != 0) return true;
        if (failed) return false;
        int vertex = 0, fragment = 0, linked = 0;
        try {
            vertex = compile(GL_VERTEX_SHADER, "vsh"); fragment = compile(GL_FRAGMENT_SHADER, "fsh");
            linked = glCreateProgram(); glAttachShader(linked, vertex); glAttachShader(linked, fragment); glLinkProgram(linked);
            if (glGetProgrami(linked, GL_LINK_STATUS) == 0) throw new IllegalStateException(glGetProgramInfoLog(linked));
            vao = glGenVertexArrays(); program = linked;
            com.mojang.logging.LogUtils.getLogger().info("[SableSeas] Independent ship window shader ready");
            return true;
        } catch (Exception ex) {
            failed = true;
            if (linked != 0) glDeleteProgram(linked);
            com.mojang.logging.LogUtils.getLogger().error("[SableSeas] Ship window shader failed", ex);
            return false;
        } finally {
            if (vertex != 0) glDeleteShader(vertex);
            if (fragment != 0) glDeleteShader(fragment);
        }
    }

    private static int compile(int type, String extension) throws Exception {
        String path = "/assets/sableseas/shaders/core/ship_window_view." + extension;
        try (var input = ShipWindowViewRenderer.class.getResourceAsStream(path)) {
            if (input == null) throw new IllegalStateException("Missing " + path);
            int shader = glCreateShader(type);
            glShaderSource(shader, new String(input.readAllBytes(), StandardCharsets.UTF_8)); glCompileShader(shader);
            if (glGetShaderi(shader, GL_COMPILE_STATUS) == 0) {
                String error = glGetShaderInfoLog(shader); glDeleteShader(shader); throw new IllegalStateException(error);
            }
            return shader;
        }
    }

    private static void destroyTargets() {
        if (scene != null) scene.destroyBuffers();
        if (ocean != null) ocean.destroyBuffers();
        scene = ocean = null;
    }

    public static void release() {
        destroyTargets();
        if (program != 0) glDeleteProgram(program);
        if (vao != 0) glDeleteVertexArrays(vao);
        program = vao = 0; captured = failed = false;
        visibleViews = java.util.List.of();
    }
}
