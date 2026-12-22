package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.toin.piratesableseas.hull.HullInteriorMap;
import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.ocean.FoamSettings;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShaderFoamTest {
    @Test void switchingAwayFromPhotonRestoresRegularFoamPass() {
        try {
            OceanShaderPass.photonWaterPatched();
            assertTrue(OceanShaderPass.lateFoam());
        } finally {
            OceanShaderPass.resetMaterials();
        }
        assertFalse(OceanShaderPass.lateFoam());
    }

    @Test void recognizedNativePathPassesRawMaskAndUvsWithoutASecondDensityGain() {
        try {
            SdvFoam.reset();
            for (String path : new String[]{"water.vsh", "water.fsh", "entities.fsh", "block.fsh"}) SdvFoam.patched("/world0/gbuffers_" + path);
            SdvFoam.uniformsReady(); SdvFoam.samplerReady();
            assertTrue(SdvFoam.ready());
            assertFalse(SdvFoam.active());
            SdvFoam.STATE.w = 1;
            assertTrue(SdvFoam.active());
            var target = new Recording();
            var adapted = new ShaderFoamConsumer().bind(target, FoamSettings.DEFAULT, 100, 1, 0, 8, 0.05, 0, 63);
            adapted.addVertex(0,63,0).setColor(255,255,255,25).setUv(0.2f,0.3f).setLight(0);
            var vertex = target.vertices.getFirst();
            assertEquals(25, vertex.alpha);
            assertEquals(0.2f, vertex.u);
            assertEquals(0.3f, vertex.v);
        } finally { SdvFoam.reset(); }
    }

    @Test void waterTransportRetainsAllMasksOnClippedWorldCoordinatesAndClearsUndersides() {
        var target = new Recording();
        var water = new ShaderWaterFoamConsumer();
        water.bind(target,100,200);
        float[] base={0,0.25f,1,0.5f}, storm={0.2f,0.2f,0.2f,0.2f}, caps={0.7f,0.7f,0.7f,0.7f};
        water.quad(100,200,1,base,storm,caps,0,1,2,3,0.5f,true,true,true);
        water.addVertex(new Matrix4f(),0.25f,63,0.5f).setColor(10,20,30,255).setUv(0,0).setLight(0).setNormal(0,1,0);
        var vertex=target.vertices.getFirst();
        assertEquals(0.3125*0.5,vertex.alpha/255f,0.005);
        assertEquals(0.1,vertex.normalX,0.005);
        assertEquals(1,vertex.normalY);
        assertEquals(0.35,vertex.normalZ,0.005);
        water.quad(100,200,1,base,storm,caps,0,1,2,3,1,true,true,false);
        water.addVertex(0,63,0).setColor(10,20,30,255).setUv(0,0).setLight(0).setNormal(0,-1,0);
        vertex=target.vertices.getLast();
        assertEquals(0,vertex.alpha); assertEquals(0,vertex.normalX); assertEquals(0,vertex.normalZ);
        assertEquals(-1,vertex.normalY);
    }

    @Test void recreatedPipelineRebindsCachedSourcesButChangingPackInvalidatesThem() {
        SdvFoam.reset();
        try {
            for (String path : new String[]{"water.vsh", "water.fsh", "entities.fsh", "block.fsh"})
                SdvFoam.patched("/world0/gbuffers_" + path);
            SdvFoam.uniformsReady();
            SdvFoam.samplerReady();
            SdvFoam.STATE.w = 1;
            assertTrue(SdvFoam.active());
            SdvFoam.releasePipeline();
            assertFalse(SdvFoam.active());
            SdvFoam.uniformsReady();
            assertFalse(SdvFoam.ready());
            SdvFoam.samplerReady();
            assertTrue(SdvFoam.ready());
            assertFalse(SdvFoam.active());
            SdvFoam.reset();
            SdvFoam.uniformsReady();
            SdvFoam.samplerReady();
            assertFalse(SdvFoam.ready());
        } finally { SdvFoam.reset(); }
    }

    @Test void trailTransportSurvivesSignedBytePackingAndPreservesUpNormal() {
        for(int i=0;i<15;i++) for(int j=0;j<8;j++) {
            int packed=(int)(ShaderWaterFoamConsumer.encodeTrail(i/14f,j/7f)*127);
            assertTrue(packed>0 && packed<=127);
            assertEquals(i,(127-packed)%15);
            assertEquals(j,(127-packed)/15);
        }
    }

    @Test void coverageBecomesWhiteAlphaWithRealHolesAndNoDarkFilterBorders() {
        int previous = -1;
        for (int red = 0; red < 256; red++) {
            int pixel = ShaderFoamMath.texturePixel(red, 2.25), alpha = pixel >>> 24;
            assertEquals(0xffffff, pixel & 0xffffff);
            assertTrue(alpha >= previous);
            previous = alpha;
        }
        assertEquals(0, ShaderFoamMath.texturePixel(0, 2.25) >>> 24);
        assertEquals(255, ShaderFoamMath.texturePixel(255, 2.25) >>> 24);
    }

    @Test void actualFoamTextureHasVisibleLaceAndTransparentGapsAfterConversion() throws Exception {
        try (var stream = getClass().getResourceAsStream("/assets/sableseas/textures/ocean/foam.png")) {
            var image = ImageIO.read(stream);
            int holes = 0, visible = 0;
            double weak = 0, strong = 0;
            int samples = 0;
            for (int y = 0; y < image.getHeight(); y += 4) for (int x = 0; x < image.getWidth(); x += 4) {
                int red = (image.getRGB(x, y) >> 16) & 255;
                int alpha = ShaderFoamMath.texturePixel(red, FoamSettings.DEFAULT.contrast()) >>> 24;
                if (alpha == 0) holes++;
                if (alpha > 128) visible++;
                weak += ShaderFoamMath.coveredAlpha(alpha / 255f, ShaderFoamMath.vertexAlpha(0.01f, 1, 0.75, 0, 1));
                strong += ShaderFoamMath.coveredAlpha(alpha / 255f, ShaderFoamMath.vertexAlpha(0.9f, 1, 0.75, 0, 1));
                samples++;
            }
            assertTrue(holes > 100, "A translucent rectangular sheet must not replace the lace");
            assertTrue(visible > 100, "Foam must remain visible");
            assertTrue(weak / samples < 0.03, "Weak simulation must not whiten the whole texture");
            assertTrue(strong > weak * 3, "Strong foam remains distinct from weak background coverage");
        }
    }

    @Test void emptyFoamAndDisabledControlsRemainInvisible() {
        assertEquals(0, ShaderFoamMath.vertexAlpha(0, 1, 1, 1, 1));
        assertEquals(0, ShaderFoamMath.vertexAlpha(1, 0, 1, 1, 1));
        assertEquals(0, ShaderFoamMath.vertexAlpha(1, 1, 0, 1, 1));
        assertTrue(ShaderFoamMath.vertexAlpha(0.2f, 1, 0.75, 2, 1)
                > ShaderFoamMath.vertexAlpha(0.2f, 1, 0.75, -1, 1));
    }

    @Test void denseFoamCoresAreOpaqueWhileEmptyTextureGapsRemainClear() {
        assertEquals(255, ShaderFoamMath.texturePixel(255, 2.25) >>> 24);
        assertEquals(0, ShaderFoamMath.texturePixel(0, 2.25) >>> 24);
        assertEquals(1, ShaderFoamMath.coveredAlpha(1, ShaderFoamMath.vertexAlpha(0.9f, 1, 0.75, 1, 1)));
        assertEquals(0, ShaderFoamMath.coveredAlpha(0.5f, ShaderFoamMath.vertexAlpha(0.001f, 1, 0.75, 1, 1)));
    }

    @Test void opacityBoostCannotCreateFoamOutsideTheCoverageMask() {
        for (int red = 0; red < 256; red++) {
            float texture = (ShaderFoamMath.texturePixel(red, 2.25) >>> 24) / 255f;
            assertEquals(0, ShaderFoamMath.coveredAlpha(texture, 0));
            if (texture <= 0.75f) assertEquals(0, ShaderFoamMath.coveredAlpha(texture, 0.25f));
        }
    }

    @Test void clippedFoamStillSuppliesNativeLightingNormalAndNeutralOverlay() {
        var target = new Recording();
        var nativeFoam = new ShaderFoamConsumer();
        var adapted = nativeFoam.bind(target, FoamSettings.DEFAULT, 0, 1, 0, 8, 0.05, 0, 0);
        var mask = new HullSurfaceMask();
        mask.sample(HullInteriorQuery.renderHulls(null, 0), 0, 1, 0, 1, 0, 0, 0, 0);
        double[][] corners = {{0, 0, 0}, {0, 0, 1}, {1, 0, 1}, {1, 0, 0}};
        mask.clip().subtract(corners, new HullInteriorMap.Box(-1, -1, -1, 0.5, 1, 2));
        var clipped = new HullClippedQuadConsumer(false).bind(adapted, mask, false, 0);
        for (double[] corner : corners) {
            clipped.addVertex(new Matrix4f(), (float) corner[0], 0, (float) corner[2])
                    .setColor(1f, 1f, 1f, 0.8f).setUv((float) corner[0], (float) corner[2]).setLight(0x400020);
        }
        assertFalse(target.vertices.isEmpty());
        for (var vertex : target.vertices) {
            assertTrue(vertex.x >= 0.5f - 1e-6);
            assertEquals(32, vertex.blockLight);
            assertEquals(64, vertex.skyLight);
            assertEquals(OverlayTexture.NO_OVERLAY & 65535, vertex.overlayU);
            assertEquals(OverlayTexture.NO_OVERLAY >> 16, vertex.overlayV);
            assertEquals(1, vertex.normalY);
            assertTrue(vertex.alpha > 0);
        }
    }

    @Test void coarseOceanAndFoamEmitTheSameLoweredContactWithTheirOriginalUvs() {
        var surface = new RenderedOceanSurface();
        surface.set(2, new float[]{10, 10, 10, 10}, new boolean[]{true, true, true, true}, 0, 0, 16, 1, 2);
        surface.contact.stamp(surface, new double[]{7, 6, 7}, new double[]{9, 6, 7}, new double[]{7, 6, 8}, 0.2, 1);
        var mask = new HullSurfaceMask();
        mask.sampleOcean(surface.contact, HullInteriorQuery.renderHulls(null, 0), 0, 16, 0, 16, 10, 10, 10, 10);
        for (boolean water : new boolean[]{true, false}) {
            var target = new Recording();
            var consumer = new HullClippedQuadConsumer(water).bind(target, mask, false, 5);
            float offset = water ? 0 : 0.02f;
            for (int[] corner : new int[][]{{0, 0}, {0, 16}, {16, 16}, {16, 0}}) {
                consumer.addVertex(new Matrix4f(), corner[0], 5 + offset, corner[1]).setColor(-1)
                        .setUv(corner[0] / 16f, corner[1] / 16f).setLight(0xf000f0);
                if (water) consumer.setNormal(0, 1, 0);
            }
            int quads = 0;
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                int steps = mask.cellSubdivisions(x, z);
                quads += steps * steps;
            }
            assertTrue(quads > 16 * 16 && quads < 16 * 16 * 16);
            assertEquals(quads * 4, target.vertices.size());
            for (var v : target.vertices) {
                assertEquals(surface.heightAt(v.x, v.z) - 5 + offset, v.y, 1e-5);
                assertEquals(v.x / 16, v.u, 1e-5);
                assertEquals(v.z / 16, v.v, 1e-5);
            }
        }
    }

    @Test void aFoldedContactKeepsBothSlopesVisibleWithTerrainFaceCulling() {
        var target = new Recording();
        var mask = new HullSurfaceMask();
        mask.sample(HullInteriorQuery.renderHulls(null, 0), 2, 3, 0, 1, 9, 15, 9, 15);
        var consumer = new HullClippedQuadConsumer(true).bind(target, mask, false, 10, true);
        Matrix4f view = new Matrix4f();
        for (float[] p : new float[][]{{2, -1, 0}, {2, 5, 1}, {3, -1, 1}, {3, 5, 0}}) {
            consumer.addVertex(view, p[0], p[1], p[2]).setColor(-1).setUv(p[0] - 2, p[2]).setLight(0xf000f0).setNormal(0, 1, 0);
        }
        assertEquals(8, target.vertices.size());
        assertEquals(-1, target.vertices.get(0).normalY);
        assertEquals(1, target.vertices.get(4).normalY);
        for (int i : new int[]{0, 4}) {
            var a = target.vertices.get(i);
            var b = target.vertices.get(i + 1);
            var c = target.vertices.get(i + 2);
            assertTrue(new org.joml.Vector3f(b.x - a.x, b.y - a.y, b.z - a.z)
                    .cross(c.x - a.x, c.y - a.y, c.z - a.z).dot(-a.x, -a.y, -a.z) > 0);
        }
    }

    @Test void advectionIsStableAcrossCameraMovementAndFollowsTheWind() {
        var target = new Recording();
        var adapted = new ShaderFoamConsumer().bind(target, FoamSettings.DEFAULT, 0, 1, 0, 8, 0.05, 10, 63);
        adapted.addVertex(1, 53, 2).setColor(255, 255, 255, 200).setUv(0.1f, 0.2f).setLight(0);
        var first = target.vertices.getFirst();
        adapted = new ShaderFoamConsumer().bind(target, FoamSettings.DEFAULT, 0, 1, 0, 8, 0.05, 20, 63);
        adapted.addVertex(1, 43, 2).setColor(255, 255, 255, 200).setUv(0.1f, 0.2f).setLight(0);
        var moved = target.vertices.get(1);
        assertEquals(first.u, moved.u);
        assertEquals(first.v, moved.v);
        assertEquals(first.alpha, moved.alpha);
        adapted = new ShaderFoamConsumer().bind(target, FoamSettings.DEFAULT, 10, 1, 0, 8, 0.05, 20, 63);
        adapted.addVertex(1, 43, 2).setColor(255, 255, 255, 200).setUv(0.1f, 0.2f).setLight(0);
        assertTrue(target.vertices.get(2).u < first.u);
        assertEquals(first.v, target.vertices.get(2).v);
    }

    @Test void nativeNormalSamplesFractionalWorldPositionAndRetainsWaveSlope() {
        var normals = new FoamSurfaceNormals(9);
        normals.update(new float[]{63, 63.25f, 64, 63.5f, 63.75f, 64.5f, 65, 65.25f, 66}, 3, 100, 200, 1);
        var target = new Recording();
        var adapted = new ShaderFoamConsumer();
        adapted.bind(target, FoamSettings.DEFAULT, 0, 1, 0, 8, 0.05, 10, 63);
        adapted.surface(normals, 100, 200);
        adapted.addVertex(new Matrix4f(), 0.25f, 53, 0.5f).setColor(255, 255, 255, 200).setUv(0, 0).setLight(0);
        var vertex = target.vertices.getFirst();
        double length = Math.sqrt(1.53125);
        assertEquals(-0.625 / length, vertex.normalX, 1e-6);
        assertEquals(1 / length, vertex.normalY, 1e-6);
        assertEquals(-0.375 / length, vertex.normalZ, 1e-6);
    }

    private static final class Vertex {
        float x, y, z, u, v, normalX, normalY, normalZ;
        int alpha, blockLight, skyLight, overlayU, overlayV;
    }

    private static final class Recording implements VertexConsumer {
        final List<Vertex> vertices = new ArrayList<>();
        private Vertex vertex;
        @Override public VertexConsumer addVertex(float x, float y, float z) {
            vertex = new Vertex(); vertex.x = x; vertex.y = y; vertex.z = z; vertices.add(vertex); return this;
        }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { vertex.alpha = a; return this; }
        @Override public VertexConsumer setUv(float u, float v) { vertex.u = u; vertex.v = v; return this; }
        @Override public VertexConsumer setUv1(int u, int v) { vertex.overlayU = u; vertex.overlayV = v; return this; }
        @Override public VertexConsumer setUv2(int u, int v) { vertex.blockLight = u; vertex.skyLight = v; return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { vertex.normalX = x; vertex.normalY = y; vertex.normalZ = z; return this; }
    }
}
