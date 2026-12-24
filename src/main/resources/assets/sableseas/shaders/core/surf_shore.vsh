#version 150

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

uniform sampler2D Sampler2;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
// Corner of the tile from the camera, and its share of the phases in surfUneven.
uniform vec3 Origin;
uniform vec3 Phase;
uniform mat4 WaveAge;
uniform mat4 WaveHeight;
uniform mat4 WaveSeed;
uniform vec3 Swell;

out vec3 light;
out vec4 look;
out vec2 atlas;
out vec3 ground;
out vec3 eye;
out float run;
out float vertexDistance;
flat out int kind;
out vec2 inland;
out vec4 farthest0;
out vec4 farthest1;
out vec2 farthest2;
out float thickness;
out float most;

#moj_import <sableseas:surf.glsl>

void main() {
    kind = UV1.y;
    run = float(UV1.x) / 256.0;
    inland = Normal.xz;
    float energy = Color.r * (0.79 + 0.21 * dot(inland, Swell.xy));
    float reach[10];
    thickness = 0.0;
    most = 0.0;
    for (int i = 0; i < 10; i++) {
        reach[i] = 0.0;
        float age = WaveAge[i / 4][i % 4];
        if (age <= 0.0) continue;
        float height = WaveHeight[i / 4][i % 4] * energy * surfUneven(Position.xz, Phase, WaveSeed[i / 4][i % 4]);
        reach[i] = surfReach(height);
        most = max(most, reach[i]);
        float edge = reach[i] * surfRush(age);
        if (edge > max(run, 0.0)) {
            float deep = min(0.40, 0.27 * height) * (1.0 - 0.75 * age / (SURF_UP + SURF_DOWN));
            thickness = max(thickness, deep * pow(1.0 - max(run, 0.0) / edge, 0.7));
        }
    }
    farthest0 = vec4(reach[0], reach[1], reach[2], reach[3]);
    farthest1 = vec4(reach[4], reach[5], reach[6], reach[7]);
    farthest2 = vec2(reach[8], reach[9]);
    // Level with the sea where they meet, so no gap opens under the sheet.
    thickness *= kind == 2 ? 0.0 : smoothstep(-0.3, 1.4, run);
    ground = Position;
    // The wet ground is painted on the same sheet, so near the edge of the land it has to stay down on it.
    if (kind % 2 == 0) ground.y += thickness * 0.6 * smoothstep(0.4, 2.6, run) + 0.004;
    eye = Origin + ground;
    // Lifted a little with distance, where the depth buffer gets coarse.
    if (kind % 2 == 0) eye.y += length(eye) * 0.0006;
    vec4 view = ModelViewMat * vec4(eye, 1.0);
    gl_Position = ProjMat * view;
    vertexDistance = length(view.xyz);
    light = texture(Sampler2, clamp((vec2(UV2) + 8.0) / 256.0, vec2(0.5 / 16.0), vec2(15.5 / 16.0))).rgb;
    look = Color;
    atlas = UV0;
}
