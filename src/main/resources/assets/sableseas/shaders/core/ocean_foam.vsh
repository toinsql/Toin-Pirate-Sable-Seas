#version 150

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;

uniform sampler2D Sampler2;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 CameraPosition;
uniform float SeaLevel;

out float vertexDistance;
out vec4 vertexColor;
out vec2 texCoord0;
out float crestHeight;
out vec3 worldPos;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexDistance = length((ModelViewMat * vec4(Position, 1.0)).xyz);
    // rgb = lightmap light, alpha = accumulated foam amount (temporal foam)
    vertexColor = Color * texelFetch(Sampler2, UV2 / 16, 0);
    texCoord0 = UV0;

    // Exact world position of displaced surface vertex:
    worldPos = Position + CameraPosition;
    // Displaced wave crest height relative to sea level:
    crestHeight = worldPos.y - SeaLevel;
}
