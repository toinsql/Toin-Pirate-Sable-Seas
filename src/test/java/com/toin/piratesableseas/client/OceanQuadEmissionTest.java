package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OceanQuadEmissionTest {
    @Test
    void waterFacesEmitFourVerticesAroundTheSameDiagonal() {
        var top = new RecordingConsumer();
        var bottom = new RecordingConsumer();
        var matrix = new Matrix4f();
        OceanRenderer.renderQuadTop(top, matrix, null, 0,
                0, 1, 0, 1, 2, 3, 5, 1, 0, 0, 0, 0,
                1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1,
                0, 1, 0, 1, 0, 0, 0);
        OceanRenderer.renderQuadBottom(bottom, matrix, null, 0,
                0, 1, 0, 1, 2, 3, 5, 1, 0, 0, 0, 0,
                1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1,
                0, 1, 0, 1, 0, 0, 0);

        var c00 = new Corner(0, 2, 0);
        var c01 = new Corner(0, 3, 1);
        var c11 = new Corner(1, 5, 1);
        var c10 = new Corner(1, 1, 0);
        assertEquals(List.of(c00, c01, c11, c10), top.corners);
        assertEquals(List.of(c00, c10, c11, c01), bottom.corners);
        assertEquals(List.of(1f, 1f, 1f, 1f), top.normalY);
        assertEquals(List.of(-1f, -1f, -1f, -1f), bottom.normalY);
    }

    private record Corner(float x, float y, float z) {}

    private static final class RecordingConsumer implements VertexConsumer {
        final List<Corner> corners = new ArrayList<>();
        final List<Float> normalY = new ArrayList<>();

        @Override public VertexConsumer addVertex(float x, float y, float z) {
            corners.add(new Corner(x, y, z));
            return this;
        }

        @Override public VertexConsumer setNormal(float x, float y, float z) {
            normalY.add(y);
            return this;
        }

        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
    }
}
