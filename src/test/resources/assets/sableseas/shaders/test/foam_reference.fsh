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
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform float FoamTime;
uniform float FoamBrightness;
// x = foam density, y = foam opacity, z = texture contrast, w = texture scale
uniform vec4 FoamParams;
// x = windDirX, y = windDirZ, z = windSpeed
uniform vec3 WaveDirection;
// x = drift speed, y = mixing rate, z = wave stretch factor, w = height sensitivity
uniform vec4 FoamDynamics;

in float vertexDistance;
in vec4 vertexColor;
in vec2 texCoord0;
in float crestHeight;
in vec3 worldPos;

out vec4 fragColor;

vec2 foamNoiseGradient(ivec2 cell) {
    uint n = uint(cell.x) + uint(cell.y) * 11111u;
    n = (n << 13u) ^ n;
    n = n * (n * n * 15731u + 789221u) + 1376312589u;
    int signedHigh = int(n >> 16u);
    if ((n & 0x80000000u) != 0u) signedHigh -= 65536;
    return vec2(cos(float(signedHigh)), sin(float(signedHigh)));
}

float foamNoise1(vec2 position) {
    ivec2 cell = ivec2(floor(position));
    vec2 fraction = fract(position);
    vec2 blend = fraction * fraction * (3.0 - 2.0 * fraction);
    float n00 = dot(foamNoiseGradient(cell + ivec2(0, 0)), fraction - vec2(0.0, 0.0));
    float n10 = dot(foamNoiseGradient(cell + ivec2(1, 0)), fraction - vec2(1.0, 0.0));
    float n01 = dot(foamNoiseGradient(cell + ivec2(0, 1)), fraction - vec2(0.0, 1.0));
    float n11 = dot(foamNoiseGradient(cell + ivec2(1, 1)), fraction - vec2(1.0, 1.0));
    return mix(mix(n00, n10, blend.x), mix(n01, n11, blend.x), blend.y);
}

vec2 foamHash2D(vec2 value) {
    vec2 dots = vec2(dot(value, vec2(127.1, 311.7)), dot(value, vec2(269.5, 183.3)));
    vec2 hlslFmod = dots - 3.14159 * trunc(dots / 3.14159);
    return fract(sin(hlslFmod) * 43758.5453);
}

// Stochastic (non-repeating) texture sampling over a triangular grid with distance mip bias
float foamStochasticTexture(vec2 uv, float bias) {
    mat2 triangular = mat2(1.0, -0.57735027, 0.0, 1.15470054);
    vec2 skewUv = triangular * (uv * 3.464);
    vec2 vertexId = floor(skewUv);
    vec3 bary = vec3(fract(skewUv), 0.0);
    bary.z = 1.0 - bary.x - bary.y;

    vec2 v0;
    vec2 v1;
    vec2 v2;
    vec3 weights;
    if (bary.z > 0.0) {
        v0 = vertexId;
        v1 = vertexId + vec2(0.0, 1.0);
        v2 = vertexId + vec2(1.0, 0.0);
        weights = bary.zyx;
    } else {
        v0 = vertexId + vec2(1.0);
        v1 = vertexId + vec2(1.0, 0.0);
        v2 = vertexId + vec2(0.0, 1.0);
        weights = vec3(-bary.z, 1.0 - bary.y, 1.0 - bary.x);
    }
    float s0 = texture(Sampler0, uv + foamHash2D(v0), bias).r;
    float s1 = texture(Sampler0, uv + foamHash2D(v1), bias).r;
    float s2 = texture(Sampler0, uv + foamHash2D(v2), bias).r;
    return s0 * weights.x + s1 * weights.y + s2 * weights.z;
}

void main() {
    float temporalFoam = vertexColor.a;
    if (temporalFoam <= 0.002) {
        discard;
    }

    // 1. Dominant wave propagation and perpendicular cross-wave directions
    vec2 waveDir = WaveDirection.xy;
    float dirLen = length(waveDir);
    if (dirLen > 0.001) {
        waveDir = waveDir / dirLen;
    } else {
        waveDir = vec2(0.8480481, 0.5299193);
    }
    vec2 perpDir = vec2(-waveDir.y, waveDir.x);

    float windSpeed = WaveDirection.z;
    float drift = FoamDynamics.x;
    float mixing = FoamDynamics.y;
    float stretch = FoamDynamics.z;
    float heightGain = FoamDynamics.w;

    // 2. Wave transport drift: foam advects across ocean surface along wave direction
    float waveTravelSpeed = (0.50 + 0.03 * windSpeed) * drift;
    vec2 waveDrift = waveDir * (FoamTime * waveTravelSpeed);
    vec2 advectedWorld = worldPos.xz - waveDrift;

    // 3. Movement-based shape changes:
    // A. Anisotropic stretch: foam elongates in direction of wave travel (wind streaks / foam lines)
    float par = dot(advectedWorld, waveDir);
    float perp = dot(advectedWorld, perpDir);
    float stretchFactor = 1.0 + 0.40 * clamp(stretch, 0.0, 3.0);
    vec2 stretchedPos = waveDir * (par / stretchFactor) + perpDir * (perp * stretchFactor);

    // B. Orbital harmonic distortion: rippling and curling with the wave phase
    float wavePhase = dot(waveDir, worldPos.xz) * 0.22 - FoamTime * 1.1;
    vec2 orbitalDistort = waveDir * (sin(wavePhase) * 0.40 * stretch)
                        + perpDir * (cos(wavePhase * 0.8) * 0.25 * stretch);
    vec2 dynamicPos = stretchedPos + orbitalDistort;

    // 4. Mixing & coalescence with other foams:
    // Sheared multi-velocity noise fields merge adjacent foam patches into unified trails
    vec2 flow1 = advectedWorld * 0.026 + waveDir * (FoamTime * 0.035 * mixing);
    vec2 flow2 = advectedWorld * 0.024 - waveDir * (FoamTime * 0.050 * mixing) + vec2(17.3, 41.8);
    float n1 = foamNoise1(flow1);
    float n2 = foamNoise1(flow2);
    float combinedNoise = max(n1, n2) * 0.75;
    float inverseNoise = 1.0 - clamp(combinedNoise, 0.0, 1.0);
    float macroMask = clamp(0.12 + pow(inverseNoise, 4.5), 0.0, 1.0);

    // 5. Height-based shape deformation:
    // On crests: foam clumps together, expands, and forms thick, solid whitecaps.
    // In troughs: foam fractures, holes appear, and it thins into delicate lace.
    float crestFactor = clamp((crestHeight + 0.15) * heightGain * 0.85, -0.6, 2.0);
    float heightMaskMultiplier = clamp(0.80 + 0.50 * crestFactor, 0.20, 2.20);
    float dynamicContrast = FoamParams.z * clamp(1.0 - 0.22 * crestFactor, 0.50, 1.60);

    // 6. Stochastic foam texture evaluation with dynamic UVs and distance mip bias
    vec2 foamUv = dynamicPos * 0.05 * FoamParams.w;
    float dist = vertexDistance;
    float mipBias = clamp(dist / 64.0, 0.0, 4.0);
    float textureFoam = foamStochasticTexture(foamUv, mipBias);

    // Anti-aliasing at long distances: lerp sampled texture toward average brightness 0.6
    textureFoam = mix(textureFoam, 0.6, smoothstep(80.0, 200.0, dist));

    // 7. Composite foam mask & material
    float foamAmount = max(FoamParams.x, 0.0) * 1.25;
    float foamMask = clamp(temporalFoam * 1.35 * foamAmount * heightMaskMultiplier * macroMask, 0.0, 1.0);

    float foam = clamp(pow(max(textureFoam, 0.0), dynamicContrast) - (1.0 - sqrt(foamMask)), 0.0, 1.0) * FoamParams.y;
    if (foam <= 0.003) {
        discard;
    }

    vec3 foamColor = clamp(vec3(0.96, 0.98, 1.0) * vertexColor.rgb * ColorModulator.rgb * FoamBrightness, 0.0, 1.0);

    // Linear fog
    float fogFactor = (vertexDistance <= FogStart) ? 0.0 : clamp((vertexDistance - FogStart) / max(FogEnd - FogStart, 0.0001), 0.0, 1.0);
    foamColor = mix(foamColor, FogColor.rgb, fogFactor * FogColor.a);

    fragColor = vec4(foamColor, foam * (1.0 - fogFactor));
}
