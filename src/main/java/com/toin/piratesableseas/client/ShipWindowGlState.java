package com.toin.piratesableseas.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import static org.lwjgl.opengl.GL33C.*;

/** Saves state before target allocation and shared texture uploads, including exceptional exits. */
final class ShipWindowGlState implements AutoCloseable {
    private final int program = glGetInteger(GL_CURRENT_PROGRAM), vao = glGetInteger(GL_VERTEX_ARRAY_BINDING);
    private final int read = glGetInteger(GL_READ_FRAMEBUFFER_BINDING), draw = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
    private final int active = glGetInteger(GL_ACTIVE_TEXTURE), depthFunc = glGetInteger(GL_DEPTH_FUNC);
    private final int[] viewport = new int[4], textures = new int[6];
    private final boolean depth = glIsEnabled(GL_DEPTH_TEST), blend = glIsEnabled(GL_BLEND);
    private final boolean cull = glIsEnabled(GL_CULL_FACE), scissor = glIsEnabled(GL_SCISSOR_TEST);
    private final boolean depthMask = glGetBoolean(GL_DEPTH_WRITEMASK);
    private final boolean[] colorMask = new boolean[4];
    private final double[] depthRange = new double[2];
    private final float[] clearColor = new float[4];
    private final double clearDepth = glGetDouble(GL_DEPTH_CLEAR_VALUE);
    private final int[] unpackNames = {GL_UNPACK_ALIGNMENT, GL_UNPACK_ROW_LENGTH, GL_UNPACK_SKIP_ROWS, GL_UNPACK_SKIP_PIXELS};
    private final int[] unpack = new int[4];

    ShipWindowGlState() {
        glGetIntegerv(GL_VIEWPORT, viewport);
        glGetDoublev(GL_DEPTH_RANGE, depthRange);
        glGetFloatv(GL_COLOR_CLEAR_VALUE, clearColor);
        for (int i = 0; i < unpack.length; i++) unpack[i] = glGetInteger(unpackNames[i]);
        var mask = org.lwjgl.BufferUtils.createByteBuffer(4);
        glGetBooleanv(GL_COLOR_WRITEMASK, mask);
        for (int i = 0; i < 4; i++) colorMask[i] = mask.get(i) != 0;
        for (int i = 0; i < 5; i++) {
            glActiveTexture(GL_TEXTURE0 + i); textures[i] = glGetInteger(GL_TEXTURE_BINDING_2D);
        }
        glActiveTexture(active); textures[5] = glGetInteger(GL_TEXTURE_BINDING_2D);
    }

    @Override public void close() {
        for (int i = 0; i < 6; i++) {
            int unit = i == 5 ? active : GL_TEXTURE0 + i;
            // Shared cache refreshes may retire a previously bound texture.
            int texture = textures[i] != 0 && glIsTexture(textures[i]) ? textures[i] : 0;
            // Update Minecraft's binding cache as well as the raw GL state.
            GlStateManager._activeTexture(unit); glActiveTexture(unit);
            GlStateManager._bindTexture(texture); glBindTexture(GL_TEXTURE_2D, texture);
        }
        glUseProgram(program); glBindVertexArray(vao);
        glBindFramebuffer(GL_READ_FRAMEBUFFER, read); glBindFramebuffer(GL_DRAW_FRAMEBUFFER, draw);
        RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
        glViewport(viewport[0], viewport[1], viewport[2], viewport[3]);
        RenderSystem.depthMask(depthMask); RenderSystem.depthFunc(depthFunc);
        glDepthMask(depthMask); glDepthFunc(depthFunc);
        glDepthRange(depthRange[0], depthRange[1]);
        RenderSystem.clearColor(clearColor[0], clearColor[1], clearColor[2], clearColor[3]);
        RenderSystem.clearDepth(clearDepth);
        RenderSystem.colorMask(colorMask[0], colorMask[1], colorMask[2], colorMask[3]);
        glColorMask(colorMask[0], colorMask[1], colorMask[2], colorMask[3]);
        if (depth) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
        if (blend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
        if (cull) RenderSystem.enableCull(); else RenderSystem.disableCull();
        if (depth) glEnable(GL_DEPTH_TEST); else glDisable(GL_DEPTH_TEST);
        if (blend) glEnable(GL_BLEND); else glDisable(GL_BLEND);
        if (cull) glEnable(GL_CULL_FACE); else glDisable(GL_CULL_FACE);
        if (scissor) glEnable(GL_SCISSOR_TEST); else glDisable(GL_SCISSOR_TEST);
        for (int i = 0; i < unpack.length; i++) glPixelStorei(unpackNames[i], unpack[i]);
    }
}
