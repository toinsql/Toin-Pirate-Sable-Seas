vec2 sableFoamNoiseGradient(ivec2 cell) {
    uint n = uint(cell.x) + uint(cell.y) * 11111u;
    n = (n << 13u) ^ n;
    n = n * (n * n * 15731u + 789221u) + 1376312589u;
    int signedHigh = int(n >> 16u);
    if ((n & 0x80000000u) != 0u) signedHigh -= 65536;
    return vec2(cos(float(signedHigh)), sin(float(signedHigh)));
}

float sableFoamNoise1(vec2 position) {
    ivec2 cell = ivec2(floor(position));
    vec2 fraction = fract(position);
    vec2 blend = fraction * fraction * (3.0 - 2.0 * fraction);
    float n00 = dot(sableFoamNoiseGradient(cell + ivec2(0, 0)), fraction - vec2(0.0, 0.0));
    float n10 = dot(sableFoamNoiseGradient(cell + ivec2(1, 0)), fraction - vec2(1.0, 0.0));
    float n01 = dot(sableFoamNoiseGradient(cell + ivec2(0, 1)), fraction - vec2(0.0, 1.0));
    float n11 = dot(sableFoamNoiseGradient(cell + ivec2(1, 1)), fraction - vec2(1.0, 1.0));
    return mix(mix(n00, n10, blend.x), mix(n01, n11, blend.x), blend.y);
}

vec2 sableFoamHash2D(vec2 value) {
    vec2 dots = vec2(dot(value, vec2(127.1, 311.7)), dot(value, vec2(269.5, 183.3)));
    vec2 hlslFmod = dots - 3.14159 * trunc(dots / 3.14159);
    return fract(sin(hlslFmod) * 43758.5453);
}

float sableFoamStochasticTexture(sampler2D foamTexture, vec2 uv, float bias) {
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
    float s0 = texture(foamTexture, uv + sableFoamHash2D(v0), bias).r;
    float s1 = texture(foamTexture, uv + sableFoamHash2D(v1), bias).r;
    float s2 = texture(foamTexture, uv + sableFoamHash2D(v2), bias).r;
    return s0 * weights.x + s1 * weights.y + s2 * weights.z;
}

vec2 sableFoamPattern(sampler2D foamTexture, vec3 worldPos, float vertexDistance, float time, vec4 params, vec3 wind, vec4 dynamics) {
    // Dominant wave propagation and perpendicular cross-wave directions.
    vec2 waveDir = wind.xy;
    float dirLen = length(waveDir);
    if (dirLen > 0.001) {
        waveDir = waveDir / dirLen;
    } else {
        waveDir = vec2(0.8480481, 0.5299193);
    }
    vec2 perpDir = vec2(-waveDir.y, waveDir.x);

    float windSpeed = wind.z;
    float drift = dynamics.x;
    float mixing = dynamics.y;
    float stretch = dynamics.z;

    // Wave transport drift: foam advects across ocean surface along wave direction.
    float waveTravelSpeed = (0.50 + 0.03 * windSpeed) * drift;
    vec2 waveDrift = waveDir * (time * waveTravelSpeed);
    vec2 advectedWorld = worldPos.xz - waveDrift;

    // Anisotropic stretch and orbital harmonic distortion.
    float par = dot(advectedWorld, waveDir);
    float perp = dot(advectedWorld, perpDir);
    float stretchFactor = 1.0 + 0.40 * clamp(stretch, 0.0, 3.0);
    vec2 stretchedPos = waveDir * (par / stretchFactor) + perpDir * (perp * stretchFactor);
    float wavePhase = dot(waveDir, worldPos.xz) * 0.22 - time * 1.1;
    vec2 orbitalDistort = waveDir * (sin(wavePhase) * 0.40 * stretch)
                        + perpDir * (cos(wavePhase * 0.8) * 0.25 * stretch);
    vec2 dynamicPos = stretchedPos + orbitalDistort;

    // Sheared multi-velocity noise fields merge adjacent foam patches.
    vec2 flow1 = advectedWorld * 0.026 + waveDir * (time * 0.035 * mixing);
    vec2 flow2 = advectedWorld * 0.024 - waveDir * (time * 0.050 * mixing) + vec2(17.3, 41.8);
    float n1 = sableFoamNoise1(flow1);
    float n2 = sableFoamNoise1(flow2);
    float combinedNoise = max(n1, n2) * 0.75;
    float inverseNoise = 1.0 - clamp(combinedNoise, 0.0, 1.0);
    float macroMask = clamp(0.12 + pow(inverseNoise, 4.5), 0.0, 1.0);

    // Stochastic foam texture with dynamic UVs and distance mip bias.
    vec2 foamUv = dynamicPos * 0.05 * params.w;
    float mipBias = clamp(vertexDistance / 64.0, 0.0, 4.0);
    float textureFoam = sableFoamStochasticTexture(foamTexture, foamUv, mipBias);
    textureFoam = mix(textureFoam, 0.6, smoothstep(80.0, 200.0, vertexDistance));
    return vec2(textureFoam, macroMask);
}

float sableFoamAlpha(vec2 pattern, float temporal, float crest, vec4 params, vec4 dynamics) {
    if (temporal <= 0.002) {
        return 0.0;
    }

    float heightGain = dynamics.w;
    float crestFactor = clamp((crest + 0.15) * heightGain * 0.85, -0.6, 2.0);
    float heightMaskMultiplier = clamp(0.80 + 0.50 * crestFactor, 0.20, 2.20);
    float dynamicContrast = params.z * clamp(1.0 - 0.22 * crestFactor, 0.50, 1.60);
    float foamAmount = max(params.x, 0.0) * 1.25;
    float foamMask = clamp(temporal * 1.35 * foamAmount * heightMaskMultiplier * pattern.y, 0.0, 1.0);
    return clamp(pow(max(pattern.x, 0.0), dynamicContrast) - (1.0 - sqrt(foamMask)), 0.0, 1.0) * params.y;
}

// Equivalent to placing foam over translucent water, expressed as ONE material.
// Premultiplication avoids attenuating foam twice when the water is transparent.
vec4 sableFoamBlend(vec4 water, vec3 pigment, float amount) {
    if (amount <= 0.0) return water;
    float alpha = mix(water.a, 1.0, amount);
    vec3 colour = (water.rgb * water.a * (1.0 - amount) + pigment * amount) / max(alpha, 0.00001);
    return vec4(colour, alpha);
}

// Aerated shoulders persist independently of the wind-driven crest mask.
float sableTrailFoam(sampler2D tex, vec3 pos, float dist, float time, vec2 foamPattern, float trail, float opacity) {
    float foam = 0.0;
    // Bubble streaks persist in troughs independently of the wind-driven crest mask.
    // Reuse the stochastic foam sample and break up the edges with a finer moving scale.
    if (trail > 0.005) {
        vec2 uv = pos.xz * 0.14 + time * vec2(-0.018, 0.024);
        float bubbles = textureLod(tex, uv, clamp(log2(max(1.0,dist * 0.045)),0.0,3.0)).r;
        float turbulence = mix(foamPattern.x, bubbles, 0.61);
        float broken = smoothstep(0.64, 0.99, turbulence + 0.40 * trail);
        foam = max(foam, clamp(opacity * (0.055 + 0.945 * broken) * sqrt(trail), 0.0, 1.0));
    }
    return foam;
}
