#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform float OceanFogRadius;
uniform float OceanHorizonEnd;
uniform vec3 OceanFogColour;
uniform vec3 OceanAirColour;

in float vertexDistance;
in float oceanDistance;
in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec4 color = texture(Sampler0, texCoord0) * vertexColor * ColorModulator;
    // Alpha one marks the optical continuation, beyond known terrain. Ordinary
    // water keeps its Fresnel alpha (at most 0.98), so nearby glassiness is intact.
    color.a = max(color.a, smoothstep(0.98, 1.0, vertexColor.a));
    float absorption = smoothstep(OceanFogRadius * 0.35, OceanFogRadius * 0.95, oceanDistance);
    color.rgb = mix(color.rgb, OceanFogColour, absorption * 0.35);
    color.a = mix(color.a, 1.0, absorption);
    vec4 fogged = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
    // Only existing water fragments participate. Fade into atmospheric haze at
    // the mesh boundary rather than exposing a submerged box/plane against sky.
    float horizon = smoothstep(OceanHorizonEnd * 0.5, OceanHorizonEnd, oceanDistance);
    fragColor = vec4(mix(fogged.rgb, OceanAirColour, horizon), max(color.a, horizon));
}
