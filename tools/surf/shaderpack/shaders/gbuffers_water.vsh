#version 120
attribute vec4 mc_Entity;
varying vec2 uv, lm;
varying vec4 color;
varying vec3 normal;
varying float water;
void main() {
    gl_Position = ftransform();
    uv = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    lm = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
    color = gl_Color;
    normal = gl_Normal;
    water = mc_Entity.x == 10008.0 ? 1.0 : 0.0;
}
