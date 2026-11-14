package com.toin.piratesableseas.client;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL40;
import org.lwjgl.opengl.ARBDrawBuffersBlend;

/** Matches native foam alpha in the auxiliary material buffers as well as scene colour. */
public final class ShaderFoamBlend {
    private static final int[] PARAMETERS = {GL14.GL_BLEND_SRC_RGB, GL14.GL_BLEND_DST_RGB,
            GL14.GL_BLEND_SRC_ALPHA, GL14.GL_BLEND_DST_ALPHA};
    private static final int[][] saved = new int[3][4];
    private static final boolean[] enabled = new boolean[3];
    private static boolean active;

    /** Called after Iris applies the pack's per-buffer overrides, not before shader binding. */
    public static void begin() {
        if (OceanShaderPass.get() != 1 || !OceanShaderPass.materialBuffersReady()) return;
        if (!GL.getCapabilities().OpenGL40 && !GL.getCapabilities().GL_ARB_draw_buffers_blend) return;
        if (active) end();
        for (int i = 0; i < 3; i++) {
            int attachment = i + 1;
            enabled[i] = GL30.glIsEnabledi(GL11.GL_BLEND, attachment);
            for (int p = 0; p < 4; p++) saved[i][p] = GL30.glGetIntegeri(PARAMETERS[p], attachment);
            GL30.glEnablei(GL11.GL_BLEND, attachment);
            blend(attachment, GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        }
        active = true;
    }

    /** Restore exactly the states captured from the current shader, including on draw failure. */
    public static void end() {
        if (!active) return;
        for (int i = 0; i < 3; i++) {
            blend(i + 1, saved[i][0], saved[i][1], saved[i][2], saved[i][3]);
            if (enabled[i]) GL30.glEnablei(GL11.GL_BLEND, i + 1);
            else GL30.glDisablei(GL11.GL_BLEND, i + 1);
        }
        active = false;
    }

    private static void blend(int index, int src, int dst, int srcAlpha, int dstAlpha) {
        if (GL.getCapabilities().OpenGL40) GL40.glBlendFuncSeparatei(index, src, dst, srcAlpha, dstAlpha);
        else ARBDrawBuffersBlend.glBlendFuncSeparateiARB(index, src, dst, srcAlpha, dstAlpha);
    }
    private ShaderFoamBlend() {}
}
