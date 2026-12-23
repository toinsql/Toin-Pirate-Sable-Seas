#version 150

// ============================================================================
// ocean_foam.fsh - Dynamic Textured Ocean Foam Shader
//
// Features:
// 1. Natural wave-direction advection: foam drifts across the ocean surface
//    synchronized with wave travel and wind speed.
// 2. Turbulent foam mixing & coalescence: multiple sheared noise flows merge
//    colliding foam patches into organic foam trails and windrows.
// 3. Dynamic shape deformation:
//    - Stretches along wave propagation surge (anisotropic wind streaks).
//    - Wave orbital harmonic displacement ripples and shears the foam.
//    - Height-driven morphological transformation: thick, dense whitecaps on
//      wave crests; dissolves into delicate, webbed cellular lace in troughs.
// ============================================================================

uniform sampler2D Sampler0;
uniform sampler2D LitWater;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform float FoamTime;
uniform float FoamBrightness;
// x = foam density, y = foam opacity, z = texture contrast, w = texture scale
uniform vec4 FoamParams;
uniform int OverLitWater;
// x = windDirX, y = windDirZ, z = windSpeed
uniform vec3 WaveDirection;
// x = drift speed, y = mixing rate, z = wave stretch factor, w = height sensitivity
uniform vec4 FoamDynamics;

in float vertexDistance;
in vec4 vertexColor;
in float trail;
in float aeration;
in vec2 texCoord0;
in float crestHeight;
in vec3 worldPos;

out vec4 fragColor;

#moj_import <sableseas:foam_coverage.glsl>

void main() {
    float temporalFoam = vertexColor.a;
    if (max(temporalFoam, max(trail, aeration)) <= 0.002) discard;
    vec2 foamPattern = sableFoamPattern(Sampler0, worldPos, vertexDistance, FoamTime, FoamParams, WaveDirection, FoamDynamics);
    float foam = sableFoamAlpha(foamPattern, temporalFoam, crestHeight, FoamParams, FoamDynamics);
    foam = max(foam, sableTrailFoam(Sampler0, worldPos, vertexDistance, FoamTime, foamPattern, trail, FoamParams.y));
    float wash = aeration * (0.27 + 0.27 * foamPattern.x);
    float alpha = foam + (1.0 - foam) * wash;
    if (alpha <= 0.003) {
        discard;
    }

    vec3 foamColor = clamp(vec3(0.96, 0.98, 1.0) * vertexColor.rgb * ColorModulator.rgb * FoamBrightness, 0.0, 1.0);

    foamColor *= mix(vec3(0.26, 0.85, 0.88), vec3(1.0), foam / alpha);

    // Linear fog
    float fogFactor = (vertexDistance <= FogStart) ? 0.0 : clamp((vertexDistance - FogStart) / max(FogEnd - FogStart, 0.0001), 0.0, 1.0);
    foamColor = mix(foamColor, FogColor.rgb, fogFactor * FogColor.a);

    float coverage = alpha * (1.0 - fogFactor);
    if (OverLitWater != 0) {
        // Preserve both the warm penumbra and the core of a specular reflection.
        vec3 lit = texelFetch(LitWater, ivec2(gl_FragCoord.xy), 0).rgb;
        float luminance = dot(lit, vec3(.2126, .7152, .0722));
        float sun = max(luminance, min(lit.r, lit.g * 1.18));
        coverage *= 1.0 - smoothstep(0.56, 0.89, sun);
    }
    fragColor = vec4(OverLitWater != 0 ? foamColor * coverage : foamColor, coverage);
}
