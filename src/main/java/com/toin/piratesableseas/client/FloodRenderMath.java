package com.toin.piratesableseas.client;

import org.joml.Matrix4f;

/** Keeps large plot coordinates out of the float vertex buffer. */
final class FloodRenderMath {
    private FloodRenderMath() {}

    static Matrix4f anchored(Matrix4f nativeTransform, int x, int y, int z, double px, double py, double pz) {
        return new Matrix4f(nativeTransform).translate((float) (x - px), (float) (y - py), (float) (z - pz));
    }
}
