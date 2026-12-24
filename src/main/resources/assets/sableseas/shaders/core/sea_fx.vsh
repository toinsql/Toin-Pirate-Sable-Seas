#version 150

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec2 uv;
out vec4 tint;
out float far;
flat out int kind;
flat out float seed;
out vec2 info;
out vec3 normal;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    uv = UV0;
    tint = Color;
    far = length(Position);
    kind = UV1.x;
    seed = float(UV1.y);
    info = vec2(UV2) / 1000.0;
    normal = Normal;
}
