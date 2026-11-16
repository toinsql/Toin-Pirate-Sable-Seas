#version 150
// Visible nearby window: reveal submerged scenery only where the ocean is clipped.
uniform sampler2D SceneColor, SceneDepth, OceanDepth, HullBoxes, WaveField;
uniform mat4 InverseView, ToHull;
uniform vec3 HullCamera, HullSize, WaterColor;
uniform vec2 GridOrigin;
uniform float CameraY, SeaLevel, PartialTick;
uniform int BoxCount, GlassCount;
in vec2 screenUv;
out vec4 fragColor;

vec3 corner(int index) {
    vec3 high = texelFetch(HullBoxes, ivec2(index % 256, index / 256), 0).rgb;
    index++;
    vec3 low = texelFetch(HullBoxes, ivec2(index % 256, index / 256), 0).rgb;
    return (high * 65280.0 + low * 255.0) / 65535.0 * HullSize;
}

vec2 surfaceAt(vec2 xz) {
    vec2 grid = (xz - GridOrigin) / 128.0;
    if (any(lessThan(grid, vec2(0))) || any(greaterThan(grid, vec2(1)))) return vec2(SeaLevel, 0);
    vec2 uv = (grid * 32.0 + 0.5) / vec2(33, 66);
    vec3 data = mix(texture(WaveField, uv).rgb, texture(WaveField, uv + vec2(0, 0.5)).rgb, PartialTick);
    return vec2((data.r * 65280.0 + data.g * 255.0) / 65535.0 * 128.0 - 64.0 + SeaLevel, data.b);
}

vec3 positionAt(float depth) {
    vec4 p = InverseView * vec4(screenUv * 2.0 - 1.0, depth * 2.0 - 1.0, 1);
    return p.xyz / p.w;
}

void main() {
    vec4 scene = texture(SceneColor, screenUv);

    if (CameraY < SeaLevel) discard; // Below-sea occluded interiors belong exclusively to M7.
    float depth = texture(SceneDepth, screenUv).r;
    float oceanDepth = texture(OceanDepth, screenUv).r;
    vec3 oceanPoint = positionAt(oceanDepth);
    // Reconstruct the facing of the actual rasterized mesh, rather than infer
    // it from the coarser wave-height grid at a moving crest.
    vec3 oceanNormal = cross(dFdx(oceanPoint), dFdy(oceanPoint));
    vec3 endpoint = positionAt(depth);
    float distance = min(length(endpoint), 96.0);
    if (distance < 0.01) discard;
    vec3 direction = normalize(endpoint);
    vec3 localDirection = mat3(ToHull) * direction;
    float windowEntry = 1e20, windowExit = 1e20;
    for (int i = 0; i < GlassCount; i++) {
        vec3 lo = corner((BoxCount + i) * 4) - 0.002;
        vec3 hi = corner((BoxCount + i) * 4 + 2) + 0.002;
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
        if (hit && exit >= enter && exit > 0.0 && enter < windowEntry) {
            windowEntry = enter;
            windowExit = exit;
        }
    }
    if (windowEntry > 20.0 || windowExit + 0.04 >= distance) discard;
    // A ray can leave the pane through air and then see submerged scenery
    // below a crest farther away. Test the whole exterior path, not just the
    // height at the pane; otherwise that scenery intermittently stays black.

    // A wave top drawn in front stays untouched. A clipped crest has no added
    // depth; its exposed seabed gets the optics instead. Undersides are water-side.
    bool underside = false;
    if (oceanDepth < depth - 1e-7) {
        if (dot(oceanNormal, oceanNormal) > 1e-12 && abs(oceanNormal.y) > 1e-8) {
            if (oceanNormal.y > 0.0) discard;
            underside = true;
        } else {
            vec3 approach = oceanPoint - normalize(oceanPoint) * 0.15;
            if (CameraY + approach.y >= surfaceAt(approach.xz).x - 0.02) discard;
            underside = true;
        }
    }
    float wetDistance = 0.0, depthSum = 0.0;
    float stepLength = (distance - windowExit) / 24.0;
    for (int i = 0; i < 24; i++) {
        vec3 p = direction * (windowExit + (float(i) + 0.5) * stepLength);
        vec2 surface = surfaceAt(p.xz);
        float submerged = surface.x - (CameraY + p.y);
        if (surface.y > 0.0 && submerged > 0.0) {
            wetDistance += stepLength;
            depthSum += submerged * stepLength;
        }
    }
    // Seeing a mesh underside proves a water-side path even when a narrow
    // crest falls between height-field samples during this frame.
    if (underside) wetDistance = max(wetDistance, max(0.0, min(distance, length(oceanPoint)) - windowExit));
    if (wetDistance <= 0.0) discard;
    gl_FragDepth = windowEntry / 21.0; // Closest eligible window wins, independently of ship order.
    // M7-inspired absorption and distance fog, with the waves' darkened biome
    // palette throughout; no blend toward the player's fixed underwater blue.
    vec3 transmission = exp(-vec3(0.055, 0.035, 0.025) * wetDistance);
    float averageDepth = depthSum / max(wetDistance, 0.001);
    vec3 fogColor = WaterColor * (0.8 + 0.2 * exp(-averageDepth * 0.025));
    vec3 water = scene.rgb * transmission + fogColor * (1.0 - transmission);
    float fogAmount = smoothstep(4.0, 64.0, wetDistance);
    fragColor = vec4(mix(water, fogColor, fogAmount), scene.a);
}
