package com.toin.piratesableseas.client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Narrow, fail-closed source adapter for the installed Super Duper Vanilla 1.3.8. */
public final class SdvMarineShader {
    private static final String EYE = "uniform int isEyeInWater;";
    private static final String FOG = "uniform vec3 fogColor;";
    private static final String POSITION = "vec3 eyePlayerPos = mat3(gbufferModelViewInverse) * viewPos;";
    private static final String MAIN = "void main(){";
    private static final String HELPERS = helpers();

    private SdvMarineShader() {}

    public static String patch(String path, String source) {
        if (path.equals("/world0/gbuffers_block.fsh") || path.equals("/world0/gbuffers_block.vsh")) return patchBlockFoam(source);
        if (path.equals("/world0/gbuffers_entities.fsh") || path.equals("/world0/gbuffers_entities.vsh")) return patchFoam(source);
        if (path.equals("/world0/gbuffers_water.vsh")) return patchSurface(source);
        if (path.equals("/world0/gbuffers_water.fsh")) return patchWater(source);
        boolean composite = path.equals("/world0/composite.fsh");
        if ((!composite && !path.equals("/world0/deferred1.fsh")) || source == null
                || !source.contains("Super Duper Vanilla v1.3.8") || source.contains("sableseasMarine")
                || !source.contains(EYE) || !source.contains(FOG) || !source.contains(POSITION)
                || !source.contains("float getFogFactor(") || HELPERS.isEmpty()) return source;
        String volume = "getVolumetricLight(nFeetPlayerPos, feetPlayerDist,";
        String start = "startPos.z += shadowProjection[3].z;";
        if (composite && (!source.contains(volume) || !source.contains(start))) return source;
        // Only fragment programs are adapted. The actual Iris camera/fluid uniforms
        // stay dry; this private variable selects native effects for an individual ray.
        String patched = source.replaceAll("\\bisEyeInWater\\b", "sableseasEyeWater")
                .replace("uniform int sableseasEyeWater;", EYE + "\nint sableseasEyeWater;\nvec2 sableseasPath;\nvec3 sableseasRayEndpoint;")
                .replaceAll("\\bfogColor\\b", "sableseasFogColor")
                .replace("uniform vec3 sableseasFogColor;", FOG + "\nvec3 sableseasFogColor;");
        int main = patched.lastIndexOf(MAIN);
        if (main < 0) return source;
        patched = patched.substring(0, main) + HELPERS + "\n" + patched.substring(main);
        main = patched.lastIndexOf(MAIN) + MAIN.length();
        patched = patched.substring(0, main) + "\nsableseasEyeWater = isEyeInWater;\nsableseasFogColor = fogColor;\nsableseasPath = vec2(0);\n" + patched.substring(main);
        String endpoint = composite
                ? "mat3(gbufferModelViewInverse) * getViewPos(gbufferProjectionInverse, vec3(texCoord, texelFetch(depthtex1, screenTexelCoord, 0).r))"
                : "eyePlayerPos";
        patched = patched.replace(POSITION, POSITION + "\nsableseasRayEndpoint = " + endpoint + ";\n"
                + "if (isEyeInWater == 0) { sableseasPath = sableseasWaterRay(sableseasRayEndpoint);\n"
                + "if (sableseasPath.x > 0.001) { sableseasEyeWater = 1; sableseasFogColor = sableseasWaterFog; } }\n");
        patched = patched.replace("getFogFactor(viewDist,", "getFogFactor(sableseasPath.x > 0.001 ? sableseasPath.x : viewDist,");
        if (composite) {
            patched = patched.replace(volume, "getVolumetricLight(sableseasPath.x > 0.001 ? normalize(sableseasRayEndpoint) : nFeetPlayerPos, sableseasPath.x > 0.001 ? sableseasPath.x : feetPlayerDist,");
            // Start shadow integration outside the window, not inside the dry room.
            patched = patched.replace(start, start + "\nif (sableseasPath.x > 0.001) startPos += "
                    + "vec3(shadowProjection[0].x, shadowProjection[1].y, shadowProjection[2].z) * "
                    + "(mat3(shadowModelView) * normalize(sableseasRayEndpoint)) * sableseasPath.y;\n");
        }
        return patched;
    }

    private static String patchFoam(String source) {
        String fade = "if(vertexAlpha >= 0.24 && vertexAlpha < 0.255) material.albedo.a *= vertexAlpha;";
        if (source == null || !source.contains("Super Duper Vanilla v1.3.8") || source.contains("sableseasSurfacePass")
                || !source.contains("flat out float vertexAlpha;") || !source.contains("flat in float vertexAlpha;")
                || !source.contains("vertexAlpha = gl_Color.a;") || !source.contains(fade)) return source;
        // Preserve the pack's flat entity varyings and nametag special case. Only
        // our own foam batch uses the extra smooth coverage varying.
        String patched = source.replace("flat out float vertexAlpha;", "flat out float vertexAlpha;\nout float sableseasFoamAlpha;")
                .replace("flat in float vertexAlpha;", "flat in float vertexAlpha;\nin float sableseasFoamAlpha;\nuniform int sableseasSurfacePass;")
                .replace("vertexAlpha = gl_Color.a;", "vertexAlpha = gl_Color.a;\nsableseasFoamAlpha = gl_Color.a;")
                .replace(fade, "if (sableseasSurfacePass == 1) { material.albedo.a = clamp((material.albedo.a - (1.0 - sableseasFoamAlpha)) * 3.0, 0.0, 1.0);\n"
                        + "if (material.albedo.a <= 0.003) discard; }\nelse " + fade);
        // Entity lightmaps are flat too. Retain them for normal entities while
        // smoothly lighting foam across the ocean's per-vertex light samples.
        if (source.contains("flat out vec2 lmCoord;") && source.contains("flat in vec2 lmCoord;")
                && source.contains("gl_Position.w = -vertexViewPos.z;") && source.contains("dataPBR material;")) {
            patched = patched.replaceAll("\\blmCoord\\b", "sableseasLightmap")
                    .replace("flat out vec2 sableseasLightmap;", "flat out vec2 lmCoord;\nout vec2 sableseasFoamLight;\nvec2 sableseasLightmap;")
                    .replace("flat in vec2 sableseasLightmap;", "flat in vec2 lmCoord;\nin vec2 sableseasFoamLight;\nvec2 sableseasLightmap;")
                    .replace("gl_Position.w = -vertexViewPos.z;", "gl_Position.w = -vertexViewPos.z;\nlmCoord = sableseasLightmap;\nsableseasFoamLight = sableseasLightmap;")
                    .replace("dataPBR material;", "sableseasLightmap = sableseasSurfacePass == 1 ? sableseasFoamLight : lmCoord;\ndataPBR material;");
        }
        return blendFoamOutputs(foamLighting(patched, "getPBR(material, entityId);"));
    }

    private static String patchBlockFoam(String source) {
        String material = "getPBR(material, blockEntityId);";
        if (source == null || !source.contains("Super Duper Vanilla v1.3.8") || source.contains("sableseasSurfacePass")
                || !source.contains("out vec3 vertexColor;") || !source.contains("in vec3 vertexColor;")
                || !source.contains("vertexColor = gl_Color.rgb;") || !source.contains(material)) return source;
        // AFTER_BLOCK_ENTITIES may select this program instead of gbuffers_entities.
        // It has no vertex-alpha varying at all, so an unadapted pass paints every
        // emitted foam quad regardless of the simulation's coverage.
        return blendFoamOutputs(foamLighting(source.replace("out vec3 vertexColor;", "out vec3 vertexColor;\nout float sableseasFoamAlpha;")
                .replace("in vec3 vertexColor;", "in vec3 vertexColor;\nin float sableseasFoamAlpha;\nuniform int sableseasSurfacePass;")
                .replace("vertexColor = gl_Color.rgb;", "vertexColor = gl_Color.rgb;\nsableseasFoamAlpha = gl_Color.a;")
                .replace(material, material + "\nif (sableseasSurfacePass == 1) {\n"
                        + "material.albedo.a = clamp((material.albedo.a - (1.0 - sableseasFoamAlpha)) * 3.0, 0.0, 1.0);\n"
                        + "if (material.albedo.a <= 0.003) discard; }\n"), material));
    }

    private static String foamLighting(String source, String material) {
        if (!source.contains("flat out mat3 TBN;") || !source.contains("flat in mat3 TBN;")
                || !source.contains("gl_Position.w = -vertexViewPos.z;") || !source.contains(material)) return source;
        // Keep normal entities' flat TBN and material. Foam is a rough wet dielectric,
        // not emissive paint or a second glassy water layer. Native lighting/shadows,
        // GGX sunlight and composite reflections consume this same smooth normal.
        return source.replace("flat out mat3 TBN;", "flat out mat3 TBN;\nout vec3 sableseasFoamNormal;")
                .replace("flat in mat3 TBN;", "flat in mat3 TBN;\nin vec3 sableseasFoamNormal;")
                .replace("gl_Position.w = -vertexViewPos.z;", "gl_Position.w = -vertexViewPos.z;\nsableseasFoamNormal = TBN[2];")
                .replace(material, material + "\nif (sableseasSurfacePass == 1) {\n"
                        + "material.normal = normalize(sableseasFoamNormal);\n"
                        + "material.smoothness = 0.28; material.metallic = 0.02;\n"
                        + "material.emissive = 0.0; material.ss = 0.12;\n}\n");
    }

    private static String blendFoamOutputs(String source) {
        String normal = "normalDataOut = material.normal;";
        String albedo = "albedoDataOut = material.albedo.rgb;";
        String material = "materialDataOut = vec3(material.metallic, material.smoothness, 0.5);";
        if (!source.contains(normal) || !source.contains(albedo) || !source.contains(material)) return source;
        String alpha = "sableseasSurfacePass == 1 ? material.albedo.a : 1.0";
        // Vec3 outputs implicitly have alpha one. The pack disables blending on
        // these MRTs, which made even nearly transparent foam overwrite water's
        // albedo/normal/material and whiten the entire quad during composite.
        return source.replace("out vec3 normalDataOut;", "out vec4 normalDataOut;")
                .replace("out vec3 albedoDataOut;", "out vec4 albedoDataOut;")
                .replace("out vec3 materialDataOut;", "out vec4 materialDataOut;")
                // The end-portal branch is also compiled for moving blocks. Its
                // constant outputs must retain the implicit alpha-one behavior.
                .replace("normalDataOut = vec3(0);", "normalDataOut = vec4(0, 0, 0, 1);")
                .replace("materialDataOut = vec3(0, 0, 0.5);", "materialDataOut = vec4(0, 0, 0.5, 1);")
                .replace(normal, "normalDataOut = vec4(material.normal, " + alpha + ");")
                .replace(albedo, "albedoDataOut = vec4(material.albedo.rgb, " + alpha + ");")
                .replace(material, "materialDataOut = vec4(material.metallic, material.smoothness, 0.5, " + alpha + ");");
    }

    private static String patchSurface(String source) {
        String wave = "vertexFeetPlayerPos = getWaterWave(vertexFeetPlayerPos, vertexWorldPos.xz, mc_Entity.x, vertexFrameTime);";
        if (source == null || !source.contains("Super Duper Vanilla v1.3.8") || !source.contains(wave)
                || source.contains("sableseasSurfacePass")) return source;
        // Gerstner already displaced these vertices. A second pack displacement
        // makes the separately drawn foam intersect the water in square patches.
        return source.replace("uniform vec3 cameraPosition;", "uniform vec3 cameraPosition;\nuniform int sableseasSurfacePass;")
                .replace(wave, "if (sableseasSurfacePass != 2) " + wave);
    }

    private static String patchWater(String source) {
        if (source == null || !source.contains("Super Duper Vanilla v1.3.8") || !source.contains(EYE)
                || !source.contains("if(blockId == 11102){") || source.contains("sableseasMarine")) return source;
        String patched = source.replaceAll("\\bisEyeInWater\\b", "sableseasEyeWater")
                .replace("uniform int sableseasEyeWater;", EYE + "\nint sableseasEyeWater;\nuniform vec4 sableseasMarine;");
        int main = patched.lastIndexOf(MAIN);
        if (main < 0) return source;
        main += MAIN.length();
        // SDV's above-water absorption can give alpha zero at a thin surface.
        // Only the already hull-clipped WATER material gets the underwater branch;
        // glass and the real camera uniform retain their normal air behavior.
        return patched.substring(0, main) + "\nsableseasEyeWater = isEyeInWater;\n"
                + "if (sableseasMarine.x > 0.5 && isEyeInWater == 0 && blockId == 11102) sableseasEyeWater = 1;\n"
                + patched.substring(main);
    }

    private static String helpers() {
        try (var stream = SdvMarineShader.class.getResourceAsStream("/assets/sableseas/shaders/compat/sdv_marine.glsl")) {
            return stream == null ? "" : new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ignored) { return ""; }
    }
}
