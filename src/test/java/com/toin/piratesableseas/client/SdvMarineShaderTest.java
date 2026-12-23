package com.toin.piratesableseas.client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SdvMarineShaderTest {
    private static final Path LEGACY_PACK = Path.of(System.getenv().getOrDefault(
            "SABLESEAS_SDV_138", "run/shaderpacks/superDuperVanilla (1).zip"));
    private static final String POSITION = "vec3 eyePlayerPos = mat3(gbufferModelViewInverse) * viewPos;";
    private static String fixture() {
        return "// Super Duper Vanilla v1.3.8\nuniform int isEyeInWater;\nuniform vec3 fogColor;\n"
                + "float getFogFactor(float d) { return isEyeInWater == 1 ? d : 0; }\n"
                + "void main(){" + POSITION + "getFogFactor(viewDist, 0, 0);}";
    }

    @Test void splitCompositeUsesOpaqueDepthWithoutChangingVolumetrics() {
        String source=fixture().replace("1.3.8","1.3.9.h2").replace("uniform vec3 fogColor;",
                "uniform sampler2D depthtex0;\nuniform vec3 fogColor;");
        String result=SdvMarineShader.patch("/world0/composite.fsh",source);
        assertEquals(1,result.split("uniform sampler2D depthtex1;",-1).length-1);
        assertTrue(result.contains("texelFetch(depthtex1,"));
        assertEquals(result,SdvMarineShader.patch("/world0/composite.fsh",result));
        assertEquals(source,SdvMarineShader.patch("/world0/composite1.fsh",source));
    }

    @Test void displacementGuardsOnlyAffectMarineBatches() {
        String world="/world0/gbuffers_water.vsh";
        for(String code:new String[]{
                "#define GBUFFERS_WATER\n#ifdef WAVING_WATER_VERTEX\nvoid main(){DoWave(position.xyz, mat);}",
                "#define PROGRAM_GBUFFERS_WATER\nfloat get_water_displacement(){ } case MATERIAL_WATER: world_pos.y += get_water_displacement(world_pos, skylight);"}) {
            String result=PackSurface.patch(world,code);
            assertTrue(result.contains("sableseasSurfacePass != 2 && sableseasSurfacePass != 3"));
            assertEquals(result,PackSurface.patch(world,result));
            assertEquals(code,PackSurface.patch("/world0/gbuffers_water.fsh",code));
            assertEquals(code,PackSurface.patch("/world-1/gbuffers_water.vsh",code));
        }
        assertEquals("void main(){}",PackSurface.patch(world,"void main(){}"));
    }

    @Test void localMarinePacks() throws Exception {
        String dir=System.getenv("SABLESEAS_PACKS");
        org.junit.jupiter.api.Assumptions.assumeTrue(dir!=null);
        for(String slug:new String[]{"super-duper-vanilla","lite-shaders","photon-shader","complementary-unbound","complementary-reimagined"}) {
            try(ZipFile zip=new ZipFile(Path.of(dir,slug+".zip").toFile())) {
                String path="/world0/gbuffers_water.vsh";
                String source=expand(zip,"shaders"+path);
                String patched=PackSurface.patch(path,SdvMarineShader.patch(path,source));
                if(slug.equals("lite-shaders")) assertEquals(source,patched);
                else assertTrue(patched.contains("uniform int sableseasSurfacePass;"),slug);
                if(slug.equals("photon-shader")) {
                    assertEquals(patched,PackSurface.patch(path,patched));
                    int uniform=patched.indexOf("uniform int sableseasSurfacePass;");
                    int main=patched.lastIndexOf("void main() {");
                    int guard=patched.indexOf("if (sableseasSurfacePass != 2 && sableseasSurfacePass != 3)",main);
                    assertTrue(uniform<main && main<guard && guard<patched.indexOf("position_scene = animate_vertex(",main));
                    assertTrue(patched.contains("if (sableseasSurfacePass == 2) {\n    tbn = mat3("));
                    assertTrue(patched.contains("else if (dot(position_scene, tbn[2]) > 0.0)"));
                }
                if(slug.equals("super-duper-vanilla")) for(String name:new String[]{"deferred1","composite","gbuffers_water","gbuffers_entities","gbuffers_block"}) {
                    String fragment="/world0/"+name+".fsh";
                    String original=expand(zip,"shaders"+fragment);
                    String adapted=SdvMarineShader.patch(fragment,original);
                    assertNotEquals(original,adapted,name);
                    if(name.equals("gbuffers_water")) {
                        assertTrue(adapted.contains("if (sableseasSurfacePass != 3) material.albedo = min"));
                        assertTrue(adapted.contains("max(sableseasTrail.x, sableseasTrail.y) > 0.002 ||"));
                    }
                }
            }
        }
    }

    @Test void adaptsOnlyTheRecognizedOverworldPasses() {
        String source = fixture();
        assertEquals(source, SdvMarineShader.patch("/world-1/deferred1.fsh", source));
        assertEquals(source, SdvMarineShader.patch("/world0/deferred1.vsh", source));
        assertEquals(source, SdvMarineShader.patch("/world0/gbuffers_hand.fsh", source));
        assertEquals(source.replace("1.3.8", "2.0"), SdvMarineShader.patch("/world0/deferred1.fsh", source.replace("1.3.8", "2.0")));
    }

    @Test void cameraUniformRemainsDryAndPrivateModeIsInitializedBeforeUse() {
        String patched = SdvMarineShader.patch("/world0/deferred1.fsh", fixture());
        assertNotEquals(fixture(), patched);
        assertTrue(patched.contains("uniform int isEyeInWater;"));
        assertTrue(patched.contains("sableseasFogColor = fogColor;"));
        // Native submerged lighting must work before current-frame ocean depth exists.
        assertTrue(patched.contains("sableseasPath = sableseasWaterRay(sableseasRayEndpoint, vec3(0), false)"));
        assertTrue(patched.contains("return sableseasEyeWater == 1"));
        assertTrue(patched.indexOf("sableseasEyeWater = isEyeInWater;") < patched.indexOf(POSITION));
        assertTrue(patched.contains("sableseasEyeWater = isEyeInWater;")); // The actual camera uniform remains unchanged.
        assertTrue(patched.contains("getFogFactor(sableseasPath.x > 0.001 ? sableseasPath.x : viewDist,"));
        assertEquals(patched, SdvMarineShader.patch("/world0/deferred1.fsh", patched));
    }

    @Test void missingAnchorsLeaveTheOriginalProgramUntouched() {
        String source = fixture().replace(POSITION, "");
        assertEquals(source, SdvMarineShader.patch("/world0/deferred1.fsh", source));
        assertEquals(fixture(), SdvMarineShader.patch("/world0/composite.fsh", fixture()));
    }

    @Test void surfaceWaterModeDoesNotOverrideGlassOrTheRealCameraUniform() {
        String source = "// Super Duper Vanilla v1.3.8\nuniform int isEyeInWater;\n"
                + "void main(){ if(blockId == 11102){ if(isEyeInWater == 0){ alpha = 0; } } }";
        String patched = SdvMarineShader.patch("/world0/gbuffers_water.fsh", source);
        assertNotEquals(source, patched);
        assertTrue(patched.contains("uniform int isEyeInWater;"));
        assertTrue(patched.contains("sableseasMarine.x > 0.5 && isEyeInWater == 0 && blockId == 11102"));
        assertTrue(patched.contains("if(sableseasEyeWater == 0)"));
        assertEquals(source, SdvMarineShader.patch("/world0/gbuffers_hand.fsh", source));
        String unknown = source.replace("1.3.8", "2.0");
        assertEquals(unknown, SdvMarineShader.patch("/world0/gbuffers_water.fsh", unknown));
    }

    @Test void foamUsesSmoothAlphaOnlyInItsOwnBatchAndOceanKeepsOneDisplacement() throws Exception {
        Path pack = LEGACY_PACK;
        org.junit.jupiter.api.Assumptions.assumeTrue(Files.isRegularFile(pack));
        try (ZipFile zip = new ZipFile(pack.toFile())) {
            String entity = expand(zip, "shaders/world0/gbuffers_entities.fsh");
            String patched = SdvMarineShader.patch("/world0/gbuffers_entities.fsh", entity);
            assertTrue(patched.contains("in float sableseasFoamAlpha;"));
            assertTrue(patched.contains("flat in float vertexAlpha;"));
            assertTrue(patched.contains("sableseasSurfacePass == 1 ? sableseasFoamLight : lmCoord;"));
            assertTrue(patched.contains("material.albedo.a = sableFoamAlpha("));
            assertTrue(patched.contains("if (sableseasFoamState.w > 0.5)"));
            assertTrue(patched.contains("if (material.albedo.a <= 0.003) discard;"));
            assertTrue(patched.contains("out vec3 sableseasFoamNormal;"));
            assertTrue(patched.contains("in vec3 sableseasFoamNormal;"));
            assertTrue(patched.contains("flat in mat3 TBN;"));
            assertTrue(patched.contains("sableseasFoamNormal = TBN[2];"));
            assertTrue(patched.contains("material.normal = normalize(sableseasFoamNormal);"));
            assertTrue(patched.contains("material.smoothness = 0.28; material.metallic = 0.02;"));
            assertTrue(patched.contains("material.emissive = 0.0; material.ss = 0.12;"));
            assertTrue(patched.contains("else if(vertexAlpha >= 0.24"));
            assertEquals(patched, SdvMarineShader.patch("/world0/gbuffers_entities.fsh", patched));
            String water = expand(zip, "shaders/world0/gbuffers_water.vsh");
            String surface = SdvMarineShader.patch("/world0/gbuffers_water.vsh", water);
            assertTrue(surface.contains("if (sableseasSurfacePass != 2 && sableseasSurfacePass != 3) vertexFeetPlayerPos = getWaterWave"));
            assertEquals(surface, SdvMarineShader.patch("/world0/gbuffers_water.vsh", surface));
            assertTrue(surface.contains("sableseasFoamMasks = vec3(gl_Color.a"));
            assertTrue(surface.contains("sableseasSurfacePass == 2 ? vec3(0, sign(gl_Normal.y), 0) : gl_Normal"));
            String waterFragment = SdvMarineShader.patch("/world0/gbuffers_water.fsh", expand(zip, "shaders/world0/gbuffers_water.fsh"));
            assertTrue(waterFragment.contains("if (sableseasSurfacePass != 3) material.albedo = min"));
            int floodStart = waterFragment.indexOf("if (sableseasSurfacePass == 3 && blockId == 11102)");
            int floodEnd = waterFragment.indexOf("material.albedo.rgb = toLinear(material.albedo.rgb);", floodStart);
            assertTrue(floodStart > 0 && floodEnd > floodStart);
            String flood = waterFragment.substring(floodStart, floodEnd);
            assertTrue(flood.contains("material.albedo.a *= clamp(sableseasFoamMasks.x / " + FloodSurfaceMath.ALPHA));
            assertFalse(flood.contains("material.albedo ="));
            assertFalse(flood.contains("material.albedo.rgb"));
            assertFalse(flood.contains("material.smoothness ="));
            int mix = waterFragment.indexOf("material.albedo = sableFoamBlend(");
            assertTrue(mix > 0);
            assertTrue(mix > waterFragment.lastIndexOf("material.albedo.rgb = toLinear(material.albedo.rgb);"));
            assertTrue(mix < waterFragment.lastIndexOf("sceneColOut = vec4(complexShadingForward(material), material.albedo.a);"));
            String pigment = waterFragment.substring(mix, waterFragment.indexOf("// Write to HDR scene color", mix));
            assertFalse(pigment.contains("material.normal ="));
            assertFalse(pigment.contains("material.smoothness ="));
            assertFalse(pigment.contains("material.metallic ="));
            String block = expand(zip, "shaders/world0/gbuffers_block.fsh");
            String blockPatched = SdvMarineShader.patch("/world0/gbuffers_block.fsh", block);
            assertNotEquals(block, blockPatched);
            assertTrue(blockPatched.contains("out float sableseasFoamAlpha;"));
            assertTrue(blockPatched.contains("if (sableseasSurfacePass == 1)"));
            assertTrue(blockPatched.contains("material.albedo.a = sableFoamAlpha("));
            assertTrue(blockPatched.contains("normalDataOut = vec4(0, 0, 0, 1);"));
            assertTrue(blockPatched.contains("materialDataOut = vec4(0, 0, 0.5, 1);"));
            assertFalse(blockPatched.contains("normalDataOut = vec3("));
            assertFalse(blockPatched.contains("materialDataOut = vec3("));
            assertTrue(blockPatched.contains("material.normal = normalize(sableseasFoamNormal);"));
        }
    }

    @Test void installedPackUsesOpaqueDepthBehindGlassAndNativeVolumetrics() throws Exception {
        Path pack = LEGACY_PACK;
        org.junit.jupiter.api.Assumptions.assumeTrue(Files.isRegularFile(pack), "Local shader pack is optional on CI");
        try (ZipFile zip = new ZipFile(pack.toFile())) {
            for (String program : new String[]{"deferred1", "composite", "gbuffers_water"}) {
                String source = expand(zip, "shaders/world0/" + program + ".fsh");
                String patched = SdvMarineShader.patch("/world0/" + program + ".fsh", source);
                assertNotEquals(source, patched, program);
                if (program.equals("composite")) {
                    assertTrue(patched.contains("texelFetch(depthtex1, screenTexelCoord, 0).r"));
                    assertTrue(patched.contains("sableseasPath = sableseasWaterRay(sableseasRayEndpoint,"));
                    assertTrue(patched.contains("texelFetch(sableseasOceanDepth, pixel, 0).r < opaqueDepth"));
                    assertTrue(patched.contains("sableseasPath.y;"));
                    assertTrue(patched.contains("getVolumetricLight(sableseasPath.x"));
                } else if (program.equals("gbuffers_water")) {
                    assertTrue(patched.contains("isEyeInWater == 0 && blockId == 11102"));
                    assertTrue(patched.contains("if(sableseasEyeWater == 0){"));
                    assertEquals(patched, SdvMarineShader.patch("/world0/gbuffers_water.fsh", patched));
                }
            }
        }
    }

    static String expand(ZipFile zip, String name) throws IOException {
        var entry = zip.getEntry(name);
        if (entry == null) throw new IOException("Missing shader include " + name);
        String source;
        try (var stream = zip.getInputStream(entry)) { source = new String(stream.readAllBytes(), StandardCharsets.UTF_8).replace("\r", ""); }
        var matcher = Pattern.compile("(?m)^\\s*#include\\s+\"([^\"]+)\"[^\\n]*$").matcher(source);
        StringBuilder expanded = new StringBuilder();
        while (matcher.find()) {
            String include = matcher.group(1);
            String target = include.startsWith("/") ? "shaders" + include
                    : Path.of(name).getParent().resolve(include).normalize().toString().replace('\\', '/');
            matcher.appendReplacement(expanded, java.util.regex.Matcher.quoteReplacement(expand(zip, target)));
        }
        matcher.appendTail(expanded);
        return expanded.toString();
    }
}
