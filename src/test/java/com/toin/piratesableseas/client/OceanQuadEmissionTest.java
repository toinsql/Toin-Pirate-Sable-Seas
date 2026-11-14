package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OceanQuadEmissionTest {
    @Test
    void dryCameraBelowWavesEmitsTheUndersideAndAboveWavesEmitsTheTop() throws Exception {
        var hullField = OceanRenderer.class.getDeclaredField("renderHulls");
        hullField.setAccessible(true);
        Object previousHulls = hullField.get(null);
        java.util.Map<float[], float[]> saved = new java.util.IdentityHashMap<>();
        for (String name : new String[]{"vertY0", "factorVal0"}) {
            var field = OceanRenderer.class.getDeclaredField(name); field.setAccessible(true);
            float[] buffer = (float[]) field.get(null);
            saved.put(buffer, java.util.Arrays.copyOf(buffer, 4));
            java.util.Arrays.fill(buffer, 0, 4, name.equals("vertY0") ? 63 : 1);
        }
        var waterField = OceanRenderer.class.getDeclaredField("isWaterCol0"); waterField.setAccessible(true);
        boolean[] water = (boolean[]) waterField.get(null), previousWater = java.util.Arrays.copyOf(water, 4);
        try {
            java.util.Arrays.fill(water, 0, 4, true);
            hullField.set(null, com.toin.piratesableseas.hull.HullInteriorQuery.renderHulls(null, 0));
            var render = java.util.Arrays.stream(OceanRenderer.class.getDeclaredMethods())
                    .filter(method -> method.getName().equals("renderRing0Quad")).findFirst().orElseThrow();
            render.setAccessible(true);
            for (double cameraY : new double[]{62, 64}) {
                var consumer = new RecordingConsumer();
                // False models the dry camera's fluid state. Geometry still follows its height.
                boolean underside = OceanMeshMath.isViewBelowSurface(false, cameraY, 63);
                render.invoke(null, 0, 0, consumer, null, null, new Matrix4f(), null, 0,
                        null, 2, 0, 0, 0f, 1f, 0f, 1f, underside, 0d, 0d, 0.5, cameraY, 0.5);
                assertEquals(4, consumer.corners.size());
                float normal = cameraY < 63 ? -1 : 1;
                assertEquals(List.of(normal, normal, normal, normal), consumer.normalY);
            }
        } finally {
            hullField.set(null, previousHulls);
            saved.forEach((buffer, previous) -> System.arraycopy(previous, 0, buffer, 0, 4));
            System.arraycopy(previousWater, 0, water, 0, 4);
        }
    }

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
