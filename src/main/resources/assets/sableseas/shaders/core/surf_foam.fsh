#version 150

#moj_import <sableseas:surf.glsl>

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform float SurfTime;
uniform float NightGlow;

in vec3 light;
in float density;
in float streaks;
in float shade;
in float mist;
in vec2 pattern;
in float vertexDistance;

out vec4 fragColor;

void main() {
    if (max(density, streaks) < 0.01) discard;
    vec4 coarse = texture(Sampler0, pattern + vec2(0.006, -0.004) * SurfTime);
    vec4 fine = texture(Sampler0, pattern * 2.7 + vec2(0.37, 0.71) - vec2(0.011, 0.007) * SurfTime);
    float cover = surfFoam(coarse, fine, density);
    float lines = smoothstep(0.62, 0.95, max(coarse.g, fine.g) * (0.75 + 0.5 * fine.b)) * streaks * 0.55;
    cover = max(cover, lines);
    // Spray has no net to hold it together: a soft cloud with grains of water in it.
    float cloud = density * (0.30 + 0.70 * smoothstep(0.30, 0.75, 0.55 * coarse.r + 0.45 * fine.r));
    float grains = smoothstep(1.02 - 0.55 * density, 1.10 - 0.55 * density, texture(Sampler0, pattern * 6.1).a);
    cover = mix(cover, clamp(cloud * 0.92 + grains * 0.55 * smoothstep(0.0, 0.2, density), 0.0, 1.0), mist);
    if (cover < 0.01) discard;
    vec3 white = mix(surfWhite(coarse, fine), vec3(0.98, 1.0, 1.0), mist * 0.8);
    vec3 color = white * light * (0.55 + 0.45 * shade) * ColorModulator.rgb;
    if (NightGlow > 0.0) color += surfGlow(coarse, fine, NightGlow * (0.75 * density * density + 0.5 * streaks));
    float fog = smoothstep(FogStart, FogEnd, vertexDistance);
    fragColor = vec4(mix(color, FogColor.rgb, fog), cover * 0.96 * (1.0 - fog));
}
