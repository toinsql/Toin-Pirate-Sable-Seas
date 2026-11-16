// Per-ray native SDV water mode. No global camera-state or whole-screen underwater override.
uniform vec4 sableseasMarine; // enabled, sea level, partial tick, camera world Y
uniform vec3 sableseasHullCamera;
uniform vec3 sableseasHullSize;
uniform vec3 sableseasWaterFog;
uniform vec2 sableseasGridOrigin;
uniform mat4 sableseasToHull;
uniform int sableseasBoxCount;
uniform int sableseasGlassCount;
uniform sampler2D sableseasHullBoxes;
uniform sampler2D sableseasWaveField;
uniform sampler2D depthtex1;
uniform sampler2D sableseasOceanDepth;

vec3 sableseasCorner(int index) {
    vec3 high = texelFetch(sableseasHullBoxes, ivec2(index % 256, index / 256), 0).rgb;
    index++;
    vec3 low = texelFetch(sableseasHullBoxes, ivec2(index % 256, index / 256), 0).rgb;
    return (high * 65280.0 + low * 255.0) / 65535.0 * sableseasHullSize;
}

vec2 sableseasWave(vec2 relativeXZ) {
    vec2 grid = (relativeXZ - sableseasGridOrigin) / 128.0;
    if (any(lessThan(grid, vec2(0))) || any(greaterThan(grid, vec2(1)))) return vec2(sableseasMarine.y, 0);
    vec2 uv = (grid * 32.0 + 0.5) / vec2(33, 66);
    vec3 value = mix(texture(sableseasWaveField, uv).rgb,
            texture(sableseasWaveField, uv + vec2(0, 0.5)).rgb, sableseasMarine.z);
    return vec2((value.r * 65280.0 + value.g * 255.0) / 65535.0 * 128.0 - 64.0 + sableseasMarine.y, value.b);
}

// Returns water distance and the dry distance to its entry. The existing packed hull
// and wave textures are reused; no additional scene render or GPU readback is needed.
vec2 sableseasWaterRay(vec3 endpoint, vec3 oceanEndpoint, bool oceanReady) {
    if (sableseasMarine.x < 0.5) return vec2(0);
    #ifdef DISTANT_HORIZONS
        return vec2(0); // Its separate depth projection needs its own adapter.
    #endif
    // Compare opaque scenery with the actual ocean pass, captured before glass.
    // Depth alone cannot distinguish a wave top from its transparent underside.
    if (oceanReady) {
        ivec2 pixel = ivec2(gl_FragCoord.xy);
        float opaqueDepth = texelFetch(depthtex1, pixel, 0).r;
        // Sky beyond loaded scenery is still water when the glass/ray intervals
        // below say so. Do not bypass the marine mask solely because depth is one.
        if (texelFetch(sableseasOceanDepth, pixel, 0).r < opaqueDepth - 1e-7) {
            vec3 approach = oceanEndpoint - normalize(oceanEndpoint) * 0.15;
            vec2 surface = sableseasWave(approach.xz);
            if (surface.y <= 0.0 || sableseasMarine.w + approach.y >= surface.x - 0.02) return vec2(0);
        }
    }
    float rayLength = min(length(endpoint), 96.0);
    if (rayLength < 0.001) return vec2(0);
    vec3 direction = normalize(endpoint);
    vec3 localDirection = mat3(sableseasToHull) * direction;
    float glassExit = 1e20;
    for (int i = 0; i < sableseasGlassCount; i++) {
        vec3 lo = sableseasCorner((sableseasBoxCount + i) * 4) - vec3(0.002);
        vec3 hi = sableseasCorner((sableseasBoxCount + i) * 4 + 2) + vec3(0.002);
        float enter = 0.0, exit = rayLength;
        bool hit = true;
        for (int axis = 0; axis < 3; axis++) {
            if (abs(localDirection[axis]) < 1e-8) {
                if (sableseasHullCamera[axis] < lo[axis] || sableseasHullCamera[axis] > hi[axis]) hit = false;
            } else {
                float a = (lo[axis] - sableseasHullCamera[axis]) / localDirection[axis];
                float b = (hi[axis] - sableseasHullCamera[axis]) / localDirection[axis];
                enter = max(enter, min(a, b)); exit = min(exit, max(a, b));
            }
        }
        if (hit && exit >= enter && exit > 0.0) glassExit = min(glassExit, exit);
    }
    if (glassExit + 0.03 >= rayLength) return vec2(0);
    float stepLength = rayLength / 32.0;
    uint dry = 0u;
    for (int i = 0; i < sableseasBoxCount; i++) {
        vec3 lo = sableseasCorner(i * 4) - vec3(0.005);
        vec3 hi = sableseasCorner(i * 4 + 2) + vec3(0.005);
        float enter = 0.0, exit = rayLength;
        bool hit = true;
        for (int axis = 0; axis < 3; axis++) {
            if (abs(localDirection[axis]) < 1e-8) {
                if (sableseasHullCamera[axis] < lo[axis] || sableseasHullCamera[axis] > hi[axis]) hit = false;
            } else {
                float a = (lo[axis] - sableseasHullCamera[axis]) / localDirection[axis];
                float b = (hi[axis] - sableseasHullCamera[axis]) / localDirection[axis];
                enter = max(enter, min(a, b));
                exit = min(exit, max(a, b));
            }
        }
        if (hit && exit >= enter) {
            int first = max(0, int(ceil(enter / stepLength - 0.5)));
            int last = min(31, int(floor(exit / stepLength - 0.5)));
            int count = last - first + 1;
            if (count >= 32) dry = 0xffffffffu;
            else if (count > 0) dry |= ((1u << uint(count)) - 1u) << uint(first);
        }
        if (dry == 0xffffffffu) return vec2(0);
    }
    float wet = 0.0, entry = -1.0;
    for (int i = 0; i < 32; i++) {
        if ((float(i) + 0.5) * stepLength <= glassExit || (dry & (1u << uint(i))) != 0u) continue;
        vec3 relative = direction * ((float(i) + 0.5) * stepLength);
        vec2 surface = sableseasWave(relative.xz);
        float submerged = surface.x - (sableseasMarine.w + relative.y);
        if (entry < 0.0) {
            // A dry camera can look through air before the ray enters exterior water.
            if (submerged <= 0.0 || surface.y <= 0.0) continue;
            entry = float(i) * stepLength;
        }
        wet += clamp(0.5 + submerged / max(0.16, abs(direction.y) * stepLength), 0.0, 1.0) * surface.y * stepLength;
    }
    return vec2(wet, max(0.0, entry));
}

vec2 sableseasWaterRay(vec3 endpoint, vec3 oceanEndpoint) {
    return sableseasWaterRay(endpoint, oceanEndpoint, true);
}
