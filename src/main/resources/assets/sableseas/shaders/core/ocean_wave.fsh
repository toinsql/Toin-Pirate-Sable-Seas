#version 150

// ============================================================================
// ocean_wave.fsh - Physics Mod Ocean Fragment Shader
//
// Replicates Physics Mod Ocean (Image 2):
// - Authentic animated pixelated Minecraft water texture from the block atlas.
// - Tinted with the vanilla biome water color.
// - Subtle wave crest foam highlights matching vanilla Minecraft water style.
// - 100% natural vanilla water translucency (kelp and seabed clearly visible).
// ============================================================================

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform vec3 LightDirection;
uniform float OceanTime;

in vec4 vertexColor;
in vec2 texCoord0;
in vec3 worldPosition;
in vec3 surfaceNormal;
in vec3 viewVector;
in float waveHeightFactor;

out vec4 fragColor;

const vec3 FOAM_WHITE = vec3(0.95, 0.98, 1.0);

void main() {
    // 1. Sample the animated vanilla Minecraft water texture from the block atlas
    vec4 waterTex = texture(Sampler0, texCoord0);

    // 2. Tint with the vanilla biome water color from vertexColor
    vec3 baseColor = waterTex.rgb * vertexColor.rgb;

    // 3. Normal orientation: ensure normal always faces the viewer
    vec3 V = normalize(viewVector);
    vec3 N = normalize(surfaceNormal);
    if (dot(N, V) < 0.0) {
        N = -N;
    }

    // 4. Directional sun slope shading (soft 3D depth, exactly like Minecraft block lighting)
    vec3 L = (length(LightDirection) > 0.1) ? normalize(LightDirection) : normalize(vec3(0.35, 0.85, 0.30));
    float nDotL = max(0.0, dot(N, L));
    float lightFactor = 0.82 + 0.18 * nDotL;
    baseColor *= lightFactor;

    // 5. Subtle specular glistening on wave crests
    vec3 H = normalize(L + V);
    float spec = pow(max(0.0, dot(N, H)), 32.0);
    baseColor += vec3(0.18, 0.22, 0.25) * spec;

    // 6. Realistic procedural ocean foam blending (cellular bubble froth):
    vec2 bu1 = worldPosition.xz * 1.8 + vec2(OceanTime * 0.04, OceanTime * 0.03);
    vec2 bu2 = worldPosition.xz * 3.6 - vec2(OceanTime * 0.03, OceanTime * 0.05);
    float c1 = sin(bu1.x) * cos(bu1.y);
    float c2 = cos(bu2.x) * sin(bu2.y);
    float bubbleDist = sqrt(c1 * c1 + c2 * c2) * 1.35;
    float bubbleFroth = pow(max(0.0, 1.0 - min(1.0, bubbleDist)), 1.5);

    vec2 uMacro = worldPosition.xz * 0.12 + vec2(OceanTime * 0.015, OceanTime * 0.010);
    float macroClump = sin(uMacro.x * 3.14159 + cos(uMacro.y * 3.14159)) * 0.30 + 0.70;
    float frothPattern = 0.42 + 0.58 * (bubbleFroth * 0.65 + macroClump * 0.35);

    // Blended with accumulated foam field value from wave Jacobian and Kelvin wakes
    float foamMask = clamp(waveHeightFactor, 0.0, 1.0);
    float finalFoam = clamp(foamMask * 1.55 * frothPattern, 0.0, 1.0);
    vec3 finalColor = mix(baseColor, FOAM_WHITE, finalFoam * 0.92);

    // 7. Authentic vanilla water translucency with gentle Fresnel reflection
    float fresnel = pow(1.0 - max(0.0, dot(N, V)), 3.0);
    float finalAlpha = clamp(0.72 + 0.16 * fresnel + finalFoam * 0.22, 0.55, 0.95);

    // ColorModulator fallback
    vec3 colMod = (length(ColorModulator.rgb) > 0.01) ? ColorModulator.rgb : vec3(1.0);
    finalColor *= colMod;

    fragColor = vec4(finalColor, finalAlpha);
}
