#version 150
uniform sampler2D SceneColor;
uniform sampler2D SceneDepth;
uniform sampler2D OceanDepth;
uniform sampler2D HullBoxes;
uniform sampler2D WaveField;
uniform mat4 InverseView;
uniform mat4 ToHull;
uniform vec3 HullCamera;
uniform vec3 HullSize;
uniform vec3 CameraPosition;
uniform vec2 GridOrigin;
uniform float SeaLevel;
uniform float PartialTick;
uniform float ViewDepth;
uniform vec3 WaterColor;
uniform int BoxCount;
uniform int GlassCount;
in vec2 screenUv;
out vec4 fragColor;

vec3 boxCorner(int index) {
    vec3 high = texelFetch(HullBoxes, ivec2(index % 256, index / 256), 0).rgb;
    index++;
    vec3 low = texelFetch(HullBoxes, ivec2(index % 256, index / 256), 0).rgb;
    return (high * 65280.0 + low * 255.0) / 65535.0 * HullSize;
}

vec2 wave(vec2 relativeXZ) {
    vec2 grid = (relativeXZ - GridOrigin) / 128.0;
    if (any(lessThan(grid, vec2(0.0))) || any(greaterThan(grid, vec2(1.0)))) return vec2(SeaLevel, 0.0);
    vec2 uv = (grid * 32.0 + 0.5) / vec2(33.0, 66.0);
    vec3 a = texture(WaveField, uv).rgb;
    vec3 b = texture(WaveField, uv + vec2(0.0, 0.5)).rgb;
    vec3 sampleValue = mix(a, b, PartialTick);
    float height = (sampleValue.r * 65280.0 + sampleValue.g * 255.0) / 65535.0 * 128.0 - 64.0 + SeaLevel;
    return vec2(height, sampleValue.b);
}

void main() {
    vec4 scene = texture(SceneColor, screenUv);
    if (ViewDepth <= 0.0) { fragColor = scene; return; }
    float depth = texture(SceneDepth, screenUv).r;
    if (depth >= 1.0) { fragColor = scene; return; }
    float oceanDepth = texture(OceanDepth, screenUv).r;
    if (oceanDepth < depth - 1e-7) {
        // A surface approached through water is the underside, not a wave top.
        vec4 oceanProjected = InverseView * vec4(screenUv * 2.0 - 1.0, oceanDepth * 2.0 - 1.0, 1.0);
        vec3 oceanEndpoint = oceanProjected.xyz / oceanProjected.w;
        vec3 approach = oceanEndpoint - normalize(oceanEndpoint) * 0.15;
        vec2 surface = wave(approach.xz);
        if (surface.y <= 0.0 || CameraPosition.y + approach.y >= surface.x - 0.02) { fragColor = scene; return; }
    }
    vec4 projected = InverseView * vec4(screenUv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    vec3 endpoint = projected.xyz / projected.w;
    float distance = min(length(endpoint), 96.0);
    if (distance < 0.001) { fragColor = scene; return; }
    vec3 direction = normalize(endpoint);
    vec3 localDirection = mat3(ToHull) * direction;
    float glassExit = 1e20;
    for (int i = 0; i < GlassCount; i++) {
        vec3 lo = boxCorner((BoxCount + i) * 4) - vec3(0.002);
        vec3 hi = boxCorner((BoxCount + i) * 4 + 2) + vec3(0.002);
        float enter = 0.0, exit = distance;
        bool hit = true;
        for (int axis = 0; axis < 3; axis++) {
            if (abs(localDirection[axis]) < 1e-8) {
                if (HullCamera[axis] < lo[axis] || HullCamera[axis] > hi[axis]) hit = false;
            } else {
                float a = (lo[axis] - HullCamera[axis]) / localDirection[axis];
                float b = (hi[axis] - HullCamera[axis]) / localDirection[axis];
                enter = max(enter, min(a, b)); exit = min(exit, max(a, b));
            }
        }
        if (hit && exit >= enter && exit > 0.0) glassExit = min(glassExit, exit);
    }
    if (glassExit + 0.03 >= distance) { fragColor = scene; return; }
    float stepLength = distance / 32.0;
    uint dry = 0u;
    // Each disjoint hull box marks sample centres in its ray interval. This costs
    // one box traversal per pixel, rather than traversing every box at every step.
    for (int i = 0; i < BoxCount; i++) {
        vec3 lo = boxCorner(i * 4) - vec3(0.005);
        vec3 hi = boxCorner(i * 4 + 2) + vec3(0.005);
        float enter = 0.0, exit = distance;
        bool hit = true;
        for (int axis = 0; axis < 3; axis++) {
            if (abs(localDirection[axis]) < 1e-8) {
                if (HullCamera[axis] < lo[axis] || HullCamera[axis] > hi[axis]) hit = false;
            } else {
                float a = (lo[axis] - HullCamera[axis]) / localDirection[axis];
                float b = (hi[axis] - HullCamera[axis]) / localDirection[axis];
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
        if (dry == 0xffffffffu) break;
    }
    if (dry == 0xffffffffu) { fragColor = scene; return; }
    float waterLength = 0.0, depthSum = 0.0;
    bool leftHull = false;
    for (int i = 0; i < 32; i++) {
        if ((float(i) + 0.5) * stepLength <= glassExit || (dry & (1u << uint(i))) != 0u) continue;
        vec3 relative = direction * ((float(i) + 0.5) * stepLength);
        vec2 surface = wave(relative.xz);
        float submersion = surface.x - (CameraPosition.y + relative.y);
        // Continue through exterior air until this ray actually enters water.
        if (!leftHull) {
            if (submersion <= 0.0 || surface.y <= 0.0) continue;
            leftHull = true;
        }
        float transition = max(0.16, abs(direction.y) * stepLength);
        float amount = clamp(0.5 + submersion / transition, 0.0, 1.0) * surface.y;
        waterLength += amount * stepLength;
        depthSum += max(0.0, submersion) * amount * stepLength;
    }
    // Beer-Lambert absorption removes red first; scattering approaches biome
    // underwater colour with distance and dims naturally at depth.
    vec3 transmission = exp(-vec3(0.135, 0.065, 0.035) * waterLength);
    float averageDepth = depthSum / max(waterLength, 0.001);
    vec3 scattered = WaterColor * (0.25 + 0.75 * exp(-averageDepth * 0.025));
    vec3 marine = scene.rgb * transmission + scattered * (1.0 - transmission);
    fragColor = vec4(mix(scene.rgb, marine, smoothstep(0.0, 0.25, ViewDepth)), scene.a);
}
