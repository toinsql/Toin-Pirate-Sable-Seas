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
