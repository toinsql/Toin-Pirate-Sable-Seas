#version 150

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;

uniform sampler2D Sampler2;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec3 light;
out float density;
out float streaks;
out float shade;
out float mist;
out vec2 pattern;
out float vertexDistance;

void main() {
    vec4 view = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * view;
    vertexDistance = length(view.xyz);
    light = texture(Sampler2, clamp((vec2(UV2) + 8.0) / 256.0, vec2(0.5 / 16.0), vec2(15.5 / 16.0))).rgb;
    streaks = Color.r;
    shade = Color.g;
    mist = Color.b;
    density = Color.a;
    pattern = UV0;
}
