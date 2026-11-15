#version 150
uniform mat4 InverseView;
uniform float Height;
uniform float Radius;
uniform vec3 HazeColour;
in vec2 screenUv;
out vec4 fragColor;
void main() {
    vec4 projected = InverseView * vec4(screenUv * 2.0 - 1.0, 1.0, 1.0);
    vec3 ray = normalize(projected.xyz / projected.w);
    // Only rays entering the ocean plane, never air/sky above the waterline.
    if (ray.y >= 0.0) discard;
    float distance = Height * length(ray.xz) / -ray.y;
    float coverage = smoothstep(Radius * 0.35, Radius * 0.7, distance);
    fragColor = vec4(HazeColour, coverage);
}
