#version 120
// A água reconhecida pelo pack fica esverdeada e com luz pela normal: dá para ver se a onda chegou como água de verdade.
uniform sampler2D texture;
uniform sampler2D lightmap;
varying vec2 uv, lm;
varying vec4 color;
varying vec3 normal;
varying float water;
void main() {
    vec4 c = texture2D(texture, uv) * color * texture2D(lightmap, lm);
    if (water > 0.5) c.rgb = c.rgb * vec3(0.55, 1.0, 0.85) * (0.55 + 0.75 * max(dot(normalize(normal), normalize(vec3(0.5, 0.7, 0.3))), 0.0));
    /* DRAWBUFFERS:0 */
    gl_FragData[0] = c;
}
