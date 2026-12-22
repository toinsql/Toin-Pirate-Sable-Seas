package com.toin.piratesableseas.client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Narrow, fail-closed source adapter for Super Duper Vanilla 1.3.8 and 1.3.9.h2. */
public final class SdvMarineShader {
    private static final String EYE = "uniform int isEyeInWater;";
    private static final String FOG = "uniform vec3 fogColor;";
    private static final String POSITION = "vec3 eyePlayerPos = mat3(gbufferModelViewInverse) * viewPos;";
    private static final String MAIN = "void main(){";
    private static final String HELPERS = helpers();
    private static final String FOAM = resource("/assets/sableseas/shaders/include/foam_coverage.glsl");
    private static final String FOAM_UNIFORMS = "uniform vec4 sableseasFoamParams;\nuniform vec4 sableseasFoamDynamics;\n"
            + "uniform vec4 sableseasFoamState;\nuniform vec3 sableseasFoamWind;\n";

    private SdvMarineShader() {}

    private static boolean supported(String source) {
        return source.contains("Super Duper Vanilla v1.3.8") || source.contains("Super Duper Vanilla v1.3.9.h2");
    }

    public static String patch(String path, String source) {
        if (path.equals("/world0/gbuffers_block.fsh") || path.equals("/world0/gbuffers_block.vsh")) return patchBlockFoam(source);
        if (path.equals("/world0/gbuffers_entities.fsh") || path.equals("/world0/gbuffers_entities.vsh")) return patchFoam(source);
        if (path.equals("/world0/gbuffers_water.vsh")) return patchSurface(source);
        if (path.equals("/world0/gbuffers_water.fsh")) return patchWater(source);
        boolean composite = path.equals("/world0/composite.fsh");
        if ((!composite && !path.equals("/world0/deferred1.fsh")) || source == null
                || !supported(source) || source.contains("sableseasMarine")
                || !source.contains(EYE) || !source.contains(FOG) || !source.contains(POSITION)
                || !source.contains("float getFogFactor(") || HELPERS.isEmpty()) return source;
        String volume = "getVolumetricLight(nFeetPlayerPos, feetPlayerDist,";
        String start = "startPos.z += shadowProjection[3].z;";
        // In 1.3.9.h2 the half-resolution volumetric pass moved to composite1.
        boolean split = composite && source.contains("Super Duper Vanilla v1.3.9.h2");
        if (composite && !split && (!source.contains(volume) || !source.contains(start))) return source;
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
        // Restore the M7 native underwater branch in deferred too, but never
        // consult ocean depth there: the current frame's ocean is not drawn yet.
        String waterRay = composite
                ? "sableseasWaterRay(sableseasRayEndpoint, mat3(gbufferModelViewInverse) * getViewPos(gbufferProjectionInverse, vec3(texCoord, texelFetch(sableseasOceanDepth, screenTexelCoord, 0).r)))"
                : "sableseasWaterRay(sableseasRayEndpoint, vec3(0), false)";
        patched = patched.replace(POSITION, POSITION + "\nsableseasRayEndpoint = " + endpoint + ";\n"
                + "if (isEyeInWater == 0) { sableseasPath = " + waterRay + ";\n"
                + "if (sableseasPath.x > 0.001) { sableseasEyeWater = 1; sableseasFogColor = sableseasWaterFog; } }\n");
        patched = patched.replace("getFogFactor(viewDist,", "getFogFactor(sableseasPath.x > 0.001 ? sableseasPath.x : viewDist,");
        if (composite && !split) {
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
        if (source == null || !supported(source) || source.contains("sableseasSurfacePass")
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
        return exactFoam(blendFoamOutputs(foamLighting(patched, "getPBR(material, entityId);")));
    }

    private static String patchBlockFoam(String source) {
        String material = "getPBR(material, blockEntityId);";
        if (source == null || !supported(source) || source.contains("sableseasSurfacePass")
                || !source.contains("out vec3 vertexColor;") || !source.contains("in vec3 vertexColor;")
                || !source.contains("vertexColor = gl_Color.rgb;") || !source.contains(material)) return source;
        // AFTER_BLOCK_ENTITIES may select this program instead of gbuffers_entities.
        // It has no vertex-alpha varying at all, so an unadapted pass paints every
        // emitted foam quad regardless of the simulation's coverage.
        return exactFoam(blendFoamOutputs(foamLighting(source.replace("out vec3 vertexColor;", "out vec3 vertexColor;\nout float sableseasFoamAlpha;")
                .replace("in vec3 vertexColor;", "in vec3 vertexColor;\nin float sableseasFoamAlpha;\nuniform int sableseasSurfacePass;")
                .replace("vertexColor = gl_Color.rgb;", "vertexColor = gl_Color.rgb;\nsableseasFoamAlpha = gl_Color.a;")
                .replace(material, material + "\nif (sableseasSurfacePass == 1) {\n"
                        + "material.albedo.a = clamp((material.albedo.a - (1.0 - sableseasFoamAlpha)) * 3.0, 0.0, 1.0);\n"
                        + "if (material.albedo.a <= 0.003) discard; }\n"), material)));
    }

    private static String exactFoam(String source) {
        if (FOAM.isEmpty() || !source.contains("in vec3 vertexFeetPlayerPos;")) return source;
        String old = "material.albedo.a = clamp((material.albedo.a - (1.0 - sableseasFoamAlpha)) * 3.0, 0.0, 1.0);";
        String coverage = "if (sableseasFoamAlpha <= 0.002) discard;\nvec3 foamWorld = vertexFeetPlayerPos + cameraPosition;\n"
                + "vec2 foamPattern = sableFoamPattern(gtexture, foamWorld, length(vertexFeetPlayerPos), sableseasFoamState.x, sableseasFoamParams, sableseasFoamWind, sableseasFoamDynamics);\n"
                + "material.albedo.a = sableFoamAlpha(foamPattern, sableseasFoamAlpha, foamWorld.y - sableseasFoamState.y, sableseasFoamParams, sableseasFoamDynamics);\n"
                + "material.albedo.rgb = vertexColor;";
        source = source.replace(old, "if (sableseasFoamState.w > 0.5) {\n" + coverage + "\n} else { " + old + " }\n");
        return insertFragment(source, FOAM_UNIFORMS + "uniform vec3 cameraPosition;\n" + FOAM);
    }

    private static String insertFragment(String source, String code) {
        int main = source.lastIndexOf(MAIN);
        return main < 0 ? source : source.substring(0, main) + code + "\n" + source.substring(main);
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
                        + "material.emissive = 0.0; material.ss = 0.12;\n}\n"
                        + "if (sableseasSurfacePass == 0 && abs(sableseasFoamAlpha - 254.0/255.0) < 0.0005) material.normal = normalize(sableseasFoamNormal);\n");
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
        if (source == null || !supported(source) || !source.contains(wave)
                || source.contains("sableseasSurfacePass")) return source;
        // Gerstner already displaced these vertices. A second pack displacement
        // makes the separately drawn foam intersect the water in square patches.
        String patched = source.replace("uniform vec3 cameraPosition;", "uniform vec3 cameraPosition;\nuniform int sableseasSurfacePass;")
                .replace(wave, "if (sableseasSurfacePass != 2 && sableseasSurfacePass != 3) " + wave);
        if (!FOAM.isEmpty() && source.contains("out mat3 TBN;") && source.contains("gl_Position.w = -vertexViewPos.z;")) {
            // Alpha is unused by native SDV water. Normal x/z carry storm/whitecap
            // masks only for our batch; restore its original up normal before TBN.
            patched = patched.replaceAll("\\bgl_Normal\\b", "(sableseasSurfacePass == 2 ? vec3(0, sign(gl_Normal.y), 0) : gl_Normal)")
                    .replace("out mat3 TBN;", "out mat3 TBN;\nout vec3 sableseasFoamMasks;\nout vec2 sableseasTrail;")
                    .replace("gl_Position.w = -vertexViewPos.z;", "gl_Position.w = -vertexViewPos.z;\nsableseasFoamMasks = vec3(gl_Color.a, max(gl_Normal.x, 0.0), max(gl_Normal.z, 0.0));\n"
                            + "float trailBits = 127.0 - round(abs(gl_Normal.y) * 127.0);\n"
                            + "sableseasTrail = vec2(mod(trailBits,15.0)/14.0, floor(trailBits/15.0)/7.0);");
        }
        return patched;
    }

    private static String patchWater(String source) {
        if (source == null || !supported(source) || !source.contains(EYE)
                || !source.contains("if(blockId == 11102){") || source.contains("sableseasMarine")) return source;
        String patched = source.replaceAll("\\bisEyeInWater\\b", "sableseasEyeWater")
                .replace("uniform int sableseasEyeWater;", EYE + "\nint sableseasEyeWater;\nuniform vec4 sableseasMarine;");
        int main = patched.lastIndexOf(MAIN);
        if (main < 0) return source;
        main += MAIN.length();
        // SDV's above-water absorption can give alpha zero at a thin surface.
        // Only the already hull-clipped WATER material gets the underwater branch;
        // glass and the real camera uniform retain their normal air behavior.
        patched = patched.substring(0, main) + "\nsableseasEyeWater = isEyeInWater;\n"
                + "if (sableseasMarine.x > 0.5 && isEyeInWater == 0 && blockId == 11102 && sableseasMarine.w < sableseasMarine.y) sableseasEyeWater = 1;\n"
                + patched.substring(main);
        String linear = "material.albedo.rgb = toLinear(material.albedo.rgb);";
        if (FOAM.isEmpty() || !source.contains("in mat3 TBN;") || !source.contains(linear)) return patched;
        // Keep SDV's water material, absorption, noise and reflections. The floor
        // under a thin flood film would otherwise turn the entire deck into shoreline.
        String edge = source.contains("Super Duper Vanilla v1.3.9.h2")
                ? "min(0.66666667, exp2(blockDepth * 8.0) * 0.66666667)" : "edgeBrightness";
        String shoreline = "material.albedo = min(vec4(1), material.albedo + " + edge + ");";
        String textureFoam = "material.albedo += cubed(sumOf(material.albedo.rgb)) * 0.1;";
        patched = patched.replace(textureFoam, "if (sableseasSurfacePass != 3) " + textureFoam)
                .replace(shoreline, "if (sableseasSurfacePass != 3) " + shoreline)
                .replace("in mat3 TBN;", "in mat3 TBN;\nin vec3 sableseasFoamMasks;\nin vec2 sableseasTrail;")
                .replace(linear, "if (sableseasSurfacePass == 3 && blockId == 11102) {\n"
                        + "    material.albedo.a = max(material.albedo.a, 0.24);\n"
                        + "    material.albedo.a *= clamp(sableseasFoamMasks.x / " + FloodSurfaceMath.ALPHA + ", 0.0, 1.0);\n"
                        + "    if (material.albedo.a <= 0.003) discard;\n}\n" + linear + "\nif (sableseasSurfacePass == 2 && sableseasFoamState.w > 0.5 && sableseasFoamParams.x > 0.0 && sableseasFoamParams.y > 0.0 && blockId == 11102 && (max(sableseasTrail.x, sableseasTrail.y) > 0.002 || max(sableseasFoamMasks.x, max(sableseasFoamMasks.y, sableseasFoamMasks.z)) > 0.002)) {\n"
                        + "float dist = length(vertexFeetPlayerPos);\nfloat lift = dist * 0.0004;\n"
                        + "vec2 pattern = sableFoamPattern(sableseasFoamTexture, vertexWorldPos, dist, sableseasFoamState.x, sableseasFoamParams, sableseasFoamWind, sableseasFoamDynamics);\n"
                        + "float crest = vertexWorldPos.y - sableseasFoamState.y;\n"
                        + "float a = sableFoamAlpha(pattern, sableseasFoamMasks.x, crest + lift + 0.018, sableseasFoamParams, sableseasFoamDynamics);\n"
                        + "float b = sableFoamAlpha(pattern, sableseasFoamMasks.y, crest + lift + 0.033, sableseasFoamParams, sableseasFoamDynamics);\n"
                        + "float c = sableFoamAlpha(pattern, sableseasFoamMasks.z, crest + lift + 0.024, sableseasFoamParams, sableseasFoamDynamics);\n"
                        + "a = a <= 0.003 ? 0.0 : clamp(a, 0.0, 1.0); b = b <= 0.003 ? 0.0 : clamp(b, 0.0, 1.0); c = c <= 0.003 ? 0.0 : clamp(c, 0.0, 1.0);\n"
                        + "float foam = 1.0 - (1.0-a)*(1.0-b)*(1.0-c);\n"
                        + "foam = max(foam, sableTrailFoam(sableseasFoamTexture, vertexWorldPos, dist, sableseasFoamState.x, pattern, sableseasTrail.x, sableseasFoamParams.y));\n"
                        + "material.albedo = sableFoamBlend(material.albedo, toLinear(vec3(0.26,0.85,0.88)), sableseasTrail.y*(0.27+0.27*pattern.x));\n"
                        + "material.smoothness = mix(material.smoothness, 0.18, smoothstep(0.0, 0.48, foam));\n"
                        + "material.metallic = mix(material.metallic, 0.0, smoothstep(0.0, 0.48, foam));\n"
                        + "material.albedo = sableFoamBlend(material.albedo, toLinear(clamp(vec3(0.96, 0.98, 1.0) * sableseasFoamState.z, 0.0, 1.0)), foam);\n}\n");
        // Attenuate the specular lobe only where the simulated bubbles cover the water.
        return insertFragment(patched, FOAM_UNIFORMS + "uniform int sableseasSurfacePass;\nuniform sampler2D sableseasFoamTexture;\n" + FOAM);
    }

    private static String resource(String name) {
        try (var stream = SdvMarineShader.class.getResourceAsStream(name)) {
            return stream == null ? "" : new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ignored) { return ""; }
    }

    private static String helpers() {
        try (var stream = SdvMarineShader.class.getResourceAsStream("/assets/sableseas/shaders/compat/sdv_marine.glsl")) {
            return stream == null ? "" : new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ignored) { return ""; }
    }
}
