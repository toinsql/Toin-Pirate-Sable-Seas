#version 120
uniform sampler2D colortex0;
varying vec2 uv;
void main() { vec3 c = texture2D(colortex0, uv).rgb; gl_FragColor = vec4(c * vec3(1.05, 1.0, 0.92), 1.0); }
