package com.toin.piratesableseas.client;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import static org.lwjgl.opengl.GL33C.*;

/** Driver regression for the independent M8 compositor, not an in-game visual check. */
public final class ShipWindowViewGlCheck {
    public static void main(String[] args) throws Exception {
        if (!org.lwjgl.glfw.GLFW.glfwInit()) throw new AssertionError("GLFW unavailable");
        org.lwjgl.glfw.GLFW.glfwWindowHint(org.lwjgl.glfw.GLFW.GLFW_VISIBLE, 0);
        long window = org.lwjgl.glfw.GLFW.glfwCreateWindow(16, 16, "M8 window regression", 0, 0);
        if (window == 0) throw new AssertionError("OpenGL unavailable");
        try {
            org.lwjgl.glfw.GLFW.glfwMakeContextCurrent(window);
            org.lwjgl.opengl.GL.createCapabilities();
            com.mojang.blaze3d.systems.RenderSystem.initRenderThread();
            check();
        } finally {
            org.lwjgl.glfw.GLFW.glfwDestroyWindow(window); org.lwjgl.glfw.GLFW.glfwTerminate();
        }
    }
    private static int shader(int type, String extension) throws Exception {
        int id = glCreateShader(type);
        try (var input = ShipWindowViewGlCheck.class.getResourceAsStream("/assets/sableseas/shaders/core/ship_window_view." + extension)) {
            glShaderSource(id, new String(input.readAllBytes(), StandardCharsets.UTF_8));
        }
        glCompileShader(id);
        if (glGetShaderi(id, GL_COMPILE_STATUS) == 0) throw new AssertionError(glGetShaderInfoLog(id));
        return id;
    }

    public static void check() throws Exception {
        if (!com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread()) com.mojang.blaze3d.systems.RenderSystem.initRenderThread();
        int v = shader(GL_VERTEX_SHADER, "vsh"), f = shader(GL_FRAGMENT_SHADER, "fsh"), p = glCreateProgram();
        glAttachShader(p, v); glAttachShader(p, f); glLinkProgram(p);
        if (glGetProgrami(p, GL_LINK_STATUS) == 0) throw new AssertionError(glGetProgramInfoLog(p));
        int vao = glGenVertexArrays(); glBindVertexArray(vao);
        int fbo = glGenFramebuffers(); glBindFramebuffer(GL_FRAMEBUFFER, fbo);
        int target = glGenTextures(); glBindTexture(GL_TEXTURE_2D, target);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA32F, 1, 1, 0, GL_RGBA, GL_FLOAT, (ByteBuffer) null);
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, target, 0);
        int color = texture(0, 1, 1, bytes(0xff808080));
        int depth = texture(1, 1, 1, bytes(0xff808080));
        int ocean = texture(2, 1, 1, bytes(0xff808080));
        ByteBuffer boxes = BufferUtils.createByteBuffer(256 * 4).order(ByteOrder.nativeOrder());
        boxes.putInt(0xff000000).putInt(0xff000000).putInt(0xffffffff).putInt(0xffffffff);
        boxes.putInt(MarineViewMath.pack(0, 0, 0, true)).putInt(MarineViewMath.pack(0, 0, 0, false));
        int pane = MarineViewMath.encode(0.125, 4);
        boxes.putInt(MarineViewMath.pack(65535, 65535, pane, true))
                .putInt(MarineViewMath.pack(65535, 65535, pane, false)).position(0);
        int hull = texture(3, 256, 1, boxes);
        int waves = texture(4, 33, 66, field(67));
        glUseProgram(p); glViewport(0, 0, 1, 1);
        String[] samplers = {"SceneColor", "SceneDepth", "OceanDepth", "HullBoxes", "WaveField"};
        for (int i = 0; i < samplers.length; i++) glUniform1i(glGetUniformLocation(p, samplers[i]), i);
        glUniform3f(glGetUniformLocation(p, "HullCamera"), 2, 2, 2);
        glUniform3f(glGetUniformLocation(p, "HullSize"), 4, 4, 4);
        glUniform2f(glGetUniformLocation(p, "GridOrigin"), -64, -64);
        glUniform1f(glGetUniformLocation(p, "CameraY"), 65);
        glUniform1f(glGetUniformLocation(p, "SeaLevel"), 63);
        glUniform3f(glGetUniformLocation(p, "WaterColor"), 0.04f, 0.22f, 0.38f);
        glUniform1i(glGetUniformLocation(p, "BoxCount"), 1);
        glUniform1i(glGetUniformLocation(p, "GlassCount"), 1);
        matrix(p, "ToHull", new Matrix4f());
        matrix(p, "InverseView", new Matrix4f().translation(0, 0, -20));
        pixel(true, "clipped crest exposes seabed through glass");
        glUniform3f(glGetUniformLocation(p, "HullCamera"), 2, 6, 2);
        glUniform1f(glGetUniformLocation(p, "CameraY"), 69);
        matrix(p, "InverseView", new Matrix4f().translation(0, -30, -20));
        pixel(true, "camera above hull sees lower glass at an angle");
        glUniform3f(glGetUniformLocation(p, "HullCamera"), 2, -2, 2);
        glUniform1f(glGetUniformLocation(p, "CameraY"), 61);
        matrix(p, "InverseView", new Matrix4f().translation(0, 30, -20));
        pixel(false, "below-sea camera is left exclusively to M7");
        glUniform3f(glGetUniformLocation(p, "HullCamera"), 2, 2, 2);
        matrix(p, "InverseView", new Matrix4f().translation(0, 0, -20));
        glUniform1f(glGetUniformLocation(p, "CameraY"), 62.99f);
        pixel(false, "below sea boundary excludes M8 despite visible glass");
        glUniform1f(glGetUniformLocation(p, "CameraY"), 63.01f);
        pixel(true, "above sea boundary enables M8 independently of previous frame");
        glUniform1f(glGetUniformLocation(p, "CameraY"), 65);
        glUniform3f(glGetUniformLocation(p, "HullCamera"), 2, 2, 20);
        matrix(p, "InverseView", new Matrix4f().translation(0, 0, -40));
        pixel(true, "glass front face within twenty blocks");
        glUniform3f(glGetUniformLocation(p, "HullCamera"), 2, 2, 22);
        pixel(false, "glass beyond twenty blocks excluded");
        glUniform3f(glGetUniformLocation(p, "HullCamera"), 2, 2, 2);
        matrix(p, "InverseView", new Matrix4f().translation(0, 0, -20));
        glUniform1i(glGetUniformLocation(p, "GlassCount"), 0);
        pixel(false, "open hole excluded");
        glUniform1i(glGetUniformLocation(p, "GlassCount"), 1);
        matrix(p, "InverseView", new Matrix4f().translation(0, 0, -1));
        pixel(false, "interior wall in front of glass excluded");
        matrix(p, "InverseView", new Matrix4f().translation(0, 0, -20));
        glActiveTexture(GL_TEXTURE4); glBindTexture(GL_TEXTURE_2D, waves);
        glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, 33, 66, GL_RGBA, GL_UNSIGNED_BYTE, field(63));
        pixel(false, "crest recedes and window sees air");
        // The pane is above a trough, but the same pixel sees water beneath a
        // crest farther away. A pane-only height gate incorrectly discards it.
        glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, 33, 66, GL_RGBA, GL_UNSIGNED_BYTE, passingCrest());
        pixel(true, "dry pane with submerged scenery farther along the ray");
        glUniform1i(glGetUniformLocation(p, "GlassCount"), 0);
        pixel(false, "passing crest through open hole excluded");
        glUniform1i(glGetUniformLocation(p, "GlassCount"), 1);
        glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, 33, 66, GL_RGBA, GL_UNSIGNED_BYTE, field(67));
        glActiveTexture(GL_TEXTURE1); glBindTexture(GL_TEXTURE_2D, depth);
        glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, 1, 1, GL_RGBA, GL_UNSIGNED_BYTE, bytes(0xffffffff));
        pixel(true, "submerged view beyond opaque depth range receives fog");
        glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, 1, 1, GL_RGBA, GL_UNSIGNED_BYTE, bytes(0xff808080));
        glActiveTexture(GL_TEXTURE2); glBindTexture(GL_TEXTURE_2D, ocean);
        glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, 1, 1, GL_RGBA, GL_UNSIGNED_BYTE, bytes(0xff404040));
        pixel(true, "transparent underside retains seabed optics");
        matrix(p, "InverseView", new Matrix4f().translation(0, -3, -20).m21(-12));
        pixel(false, "visible wave top through glass excluded");
        glActiveTexture(GL_TEXTURE4); glBindTexture(GL_TEXTURE_2D, waves);
        glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, 33, 66, GL_RGBA, GL_UNSIGNED_BYTE, field(63));
        matrix(p, "InverseView", new Matrix4f().translation(0, 0, -20).m12(2));
        pixel(true, "rasterized underside overrides underestimated crest height");
        glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, 33, 66, GL_RGBA, GL_UNSIGNED_BYTE, field(67));
        matrix(p, "InverseView", new Matrix4f().translation(0, 0, -20).m12(-2));
        pixel(false, "rasterized top overrides overestimated crest height");
        // Seabed colour must follow the supplied biome palette, with increasing
        // distance fog, instead of converging to a fixed submerged-camera blue.
        glActiveTexture(GL_TEXTURE2); glBindTexture(GL_TEXTURE_2D, ocean);
        glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, 1, 1, GL_RGBA, GL_UNSIGNED_BYTE, bytes(0xff808080));
        for (float[] tint : new float[][]{{0.12f, 0.24f, 0.48f}, {0.10f, 0.38f, 0.16f}, {0.32f, 0.22f, 0.08f}}) {
            glUniform3f(glGetUniformLocation(p, "WaterColor"), tint[0], tint[1], tint[2]);
            float previousError = Float.POSITIVE_INFINITY;
            for (float distance : new float[]{4, 12, 48, 90}) {
                matrix(p, "InverseView", new Matrix4f().translation(0, 0, -distance));
                glDrawArrays(GL_TRIANGLES, 0, 3);
                var rgba = BufferUtils.createFloatBuffer(4); glReadPixels(0, 0, 1, 1, GL_RGBA, GL_FLOAT, rgba);
                float error = 0;
                float depthTint = 0.8f + 0.2f * (float) Math.exp(-2 * 0.025);
                for (int channel = 0; channel < 3; channel++) error += Math.abs(rgba.get(channel) - tint[channel] * depthTint);
                if (error > previousError + 0.001f) throw new AssertionError("Fog does not approach biome tint with distance");
                previousError = error;
                if (distance == 90 && error > 0.005f) throw new AssertionError("Far water loses biome palette");
            }
        }
        System.out.println("PASS independent window three biome palettes at four fog distances");
        matrix(p, "InverseView", new Matrix4f().translation(0, 0, -20));
        glUniform3f(glGetUniformLocation(p, "WaterColor"), 0.04f, 0.22f, 0.38f);
        int depthBuffer = glGenRenderbuffers(); glBindRenderbuffer(GL_RENDERBUFFER, depthBuffer);
        glRenderbufferStorage(GL_RENDERBUFFER, GL_DEPTH_COMPONENT24, 1, 1);
        glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, depthBuffer);
        glEnable(GL_DEPTH_TEST); glDepthFunc(GL_LESS); glDepthMask(true);
        clearPixel();
        glUniform3f(glGetUniformLocation(p, "HullCamera"), 2, 2, 2);
        glDrawArrays(GL_TRIANGLES, 0, 3);
        float[] single = readPixel();
        glUniform3f(glGetUniformLocation(p, "HullCamera"), 2, 2, 6);
        glDrawArrays(GL_TRIANGLES, 0, 3);
        samePixel(single, readPixel(), "near then far window");
        clearPixel();
        glDrawArrays(GL_TRIANGLES, 0, 3);
        glUniform3f(glGetUniformLocation(p, "HullCamera"), 2, 2, 2);
        glDrawArrays(GL_TRIANGLES, 0, 3);
        samePixel(single, readPixel(), "far then near window");
        glDrawArrays(GL_TRIANGLES, 0, 3);
        samePixel(single, readPixel(), "duplicate window");
        glDisable(GL_DEPTH_TEST);
        stateCheck();
        glDeleteRenderbuffers(depthBuffer);
        if (glGetError() != GL_NO_ERROR) throw new AssertionError("Ship window OpenGL error");
        for (int id : new int[]{color, depth, ocean, hull, waves, target}) glDeleteTextures(id);
        glBindFramebuffer(GL_FRAMEBUFFER, 0); glDeleteFramebuffers(fbo);
        glUseProgram(0); glDeleteProgram(p); glDeleteShader(v); glDeleteShader(f); glDeleteVertexArrays(vao);
    }

    private static ByteBuffer bytes(int value) { return BufferUtils.createByteBuffer(4).order(ByteOrder.nativeOrder()).putInt(value).flip(); }
    private static ByteBuffer field(int y) {
        var data = BufferUtils.createByteBuffer(33 * 66 * 4).order(ByteOrder.nativeOrder());
        int height = MarineViewMath.encode(y - 63 + 64, 128);
        for (int i = 0; i < 33 * 66; i++) data.putInt(0xffff0000 | (height & 255) << 8 | height >> 8);
        return data.flip();
    }
    private static ByteBuffer passingCrest() {
        var data = BufferUtils.createByteBuffer(33 * 66 * 4).order(ByteOrder.nativeOrder());
        for (int t = 0; t < 2; t++) for (int z = 0; z < 33; z++) for (int x = 0; x < 33; x++) {
            int worldZ = -64 + z * 4;
            int height = MarineViewMath.encode((worldZ <= -8 ? 67 : 63) - 63 + 64, 128);
            data.putInt(0xffff0000 | (height & 255) << 8 | height >> 8);
        }
        return data.flip();
    }
    private static int texture(int unit, int width, int height, ByteBuffer data) {
        glActiveTexture(GL_TEXTURE0 + unit); int id = glGenTextures(); glBindTexture(GL_TEXTURE_2D, id);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, width, height, 0, GL_RGBA, GL_UNSIGNED_BYTE, data);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        return id;
    }
    private static void matrix(int p, String name, Matrix4f value) {
        glUniformMatrix4fv(glGetUniformLocation(p, name), false, value.get(BufferUtils.createFloatBuffer(16)));
    }
    private static void pixel(boolean expected, String name) {
        clearPixel();
        glDrawArrays(GL_TRIANGLES, 0, 3);
        var rgba = BufferUtils.createFloatBuffer(4); glReadPixels(0, 0, 1, 1, GL_RGBA, GL_FLOAT, rgba);
        boolean changed = Math.abs(rgba.get(0) - 128f / 255f) > 0.01;
        if (changed != expected) throw new AssertionError(name + " red=" + rgba.get(0));
        System.out.println("PASS independent window " + name);
    }

    private static void clearPixel() {
        glClearColor(128f / 255f, 128f / 255f, 128f / 255f, 1);
        glClearDepth(1); glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
    }
    private static float[] readPixel() {
        var rgba = BufferUtils.createFloatBuffer(4); glReadPixels(0, 0, 1, 1, GL_RGBA, GL_FLOAT, rgba);
        return new float[]{rgba.get(0), rgba.get(1), rgba.get(2), rgba.get(3)};
    }
    private static void samePixel(float[] expected, float[] actual, String name) {
        for (int i = 0; i < 4; i++) if (Math.abs(expected[i] - actual[i]) > 0.00001f) throw new AssertionError(name);
        System.out.println("PASS independent window " + name + " preserves single composition");
    }
    private static void stateCheck() {
        int initialProgram = glGetInteger(GL_CURRENT_PROGRAM), initialVao = glGetInteger(GL_VERTEX_ARRAY_BINDING);
        int initialFbo = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        int[] originalTextures = new int[5];
        for (int i = 0; i < 5; i++) { glActiveTexture(GL_TEXTURE0 + i); originalTextures[i] = glGetInteger(GL_TEXTURE_BINDING_2D); }
        glViewport(2, 3, 11, 13); glDepthRange(0.2, 0.8);
        try {
            try (var state = new ShipWindowGlState()) {
                glUseProgram(0); glBindVertexArray(0); glBindFramebuffer(GL_FRAMEBUFFER, 0);
                glViewport(0, 0, 1, 1); glDepthRange(0, 1);
                for (int i = 0; i < 5; i++) { glActiveTexture(GL_TEXTURE0 + i); glBindTexture(GL_TEXTURE_2D, 0); }
                glEnable(GL_DEPTH_TEST); glEnable(GL_BLEND); glEnable(GL_CULL_FACE); glEnable(GL_SCISSOR_TEST);
                glDepthFunc(GL_GREATER); glDepthMask(false); glColorMask(false, false, false, false);
                glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
                glClearColor(0, 0, 0, 0); glClearDepth(0.3);
                throw new IllegalStateException("simulated draw failure");
            }
        } catch (IllegalStateException expected) { }
        int[] viewport = new int[4]; glGetIntegerv(GL_VIEWPORT, viewport);
        if (glGetInteger(GL_CURRENT_PROGRAM) != initialProgram || glGetInteger(GL_VERTEX_ARRAY_BINDING) != initialVao
                || glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING) != initialFbo || glGetInteger(GL_READ_FRAMEBUFFER_BINDING) != initialFbo
                || glGetInteger(GL_ACTIVE_TEXTURE) != GL_TEXTURE4 || !java.util.Arrays.equals(viewport, new int[]{2, 3, 11, 13})
                || glIsEnabled(GL_DEPTH_TEST) || glIsEnabled(GL_BLEND) || glIsEnabled(GL_CULL_FACE) || glIsEnabled(GL_SCISSOR_TEST)
                || !glGetBoolean(GL_DEPTH_WRITEMASK) || glGetInteger(GL_DEPTH_FUNC) != GL_LESS
                || glGetInteger(GL_UNPACK_ALIGNMENT) != 4) throw new AssertionError("Window state leaked after exception");
        double[] range = new double[2]; glGetDoublev(GL_DEPTH_RANGE, range);
        if (Math.abs(range[0] - 0.2) > 0.00001 || Math.abs(range[1] - 0.8) > 0.00001) throw new AssertionError("Depth range leaked");
        var mask = BufferUtils.createByteBuffer(4); glGetBooleanv(GL_COLOR_WRITEMASK, mask);
        for (int i = 0; i < 4; i++) if (mask.get(i) == 0) throw new AssertionError("Colour mask leaked");
        float[] clear = new float[4]; glGetFloatv(GL_COLOR_CLEAR_VALUE, clear);
        if (Math.abs(clear[0] - 128f / 255f) > 0.00001 || Math.abs(glGetDouble(GL_DEPTH_CLEAR_VALUE) - 1) > 0.00001) throw new AssertionError("Clear state leaked");
        for (int i = 0; i < 5; i++) { glActiveTexture(GL_TEXTURE0 + i); if (glGetInteger(GL_TEXTURE_BINDING_2D) != originalTextures[i]) throw new AssertionError("Texture leaked"); }
        glViewport(0, 0, 1, 1); glDepthRange(0, 1);
        glActiveTexture(GL_TEXTURE7);
        int oldTexture = glGetInteger(GL_TEXTURE_BINDING_2D), retired = glGenTextures();
        glBindTexture(GL_TEXTURE_2D, retired);
        try (var state = new ShipWindowGlState()) { glDeleteTextures(retired); }
        if (glGetInteger(GL_ACTIVE_TEXTURE) != GL_TEXTURE7 || glGetInteger(GL_TEXTURE_BINDING_2D) != 0)
            throw new AssertionError("Deleted cache texture rebound during restoration");
        com.mojang.blaze3d.platform.GlStateManager._activeTexture(GL_TEXTURE7);
        com.mojang.blaze3d.platform.GlStateManager._bindTexture(oldTexture); glBindTexture(GL_TEXTURE_2D, oldTexture);
        com.mojang.blaze3d.platform.GlStateManager._activeTexture(GL_TEXTURE4); glActiveTexture(GL_TEXTURE4);
        System.out.println("PASS independent window GL state restored after simulated failure");
    }
}
