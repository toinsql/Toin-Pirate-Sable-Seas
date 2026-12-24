#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler3;
uniform vec4 ColorModulator;
uniform vec3 Light0_Direction;
uniform vec3 Light1_Direction;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
// Height of the sea seen from the camera, seconds, and the camera on the world grid.
uniform vec4 Sea;
// Shine of wet skin, strength of its own light, light that comes through the body, how far the body is from this world.
uniform vec4 Hide;

in vec3 at;
in vec3 normal;
in vec2 uv;
in vec4 tint;
in vec4 light;
in vec4 overlay;

out vec4 fragColor;

float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * .1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float caustics(vec2 at, float t) {
    vec2 p = mod(at, 6.2831853) - 250.0, q = p;
    float c = 1.0;
    for (int i = 0; i < 4; i++) {
        float k = t * (1.0 - 3.5 / float(i + 1));
        q = p + vec2(cos(k - q.x) + sin(k + q.y), sin(k - q.y) + cos(k + q.x));
        c += 1.0 / length(vec2(p.x / (sin(q.x + k) / .005), p.y / (cos(q.y + k) / .005)));
    }
    c = 1.17 - pow(c / 4.0, 1.4);
    return min(pow(abs(c), 8.0), 1.6);
}

void main() {
    vec4 skin = texture(Sampler0, uv);
    if (skin.a < .05) discard;
    vec3 n = normalize(normal);
    if (!gl_FrontFacing) n = -n;
    vec3 v = normalize(-at);
    float far = length(at);
    // Half-size grain, so that skin a player walks on doesn't look like large flat pixels.
    float grain = hash(floor(uv * vec2(textureSize(Sampler0, 0)) * 2.0));
    vec3 base = skin.rgb * tint.rgb * mix(.93 + .14 * grain, 1.0, smoothstep(24.0, 60.0, far));
    float facing = max(dot(n, v), 0.0);
    float a = max(dot(Light0_Direction, n), 0.0), b = max(dot(Light1_Direction, n), 0.0);
    float lit = min(1.0, (a + b) * .6 + .4);
    vec3 c = base * lit;
    // Thin or soft bodies let light through.
    c += base * Hide.z * (.35 + .65 * pow(1.0 - facing, 2.0)) * .6;
    c = mix(overlay.rgb, c, overlay.a);
    c *= light.rgb;
    float above = at.y - Sea.x;
    float under = smoothstep(.35, -.35, above);
    vec3 h = normalize(Light0_Direction + v);
    float shine = pow(max(dot(n, h), 0.0), 46.0) * .85 + pow(1.0 - facing, 5.0) * .32;
    c += light.rgb * vec3(.86, .94, 1.0) * shine * Hide.x * (1.0 - under * .85) * (.55 + .45 * grain);
    if (under > 0.0) {
        float deep = clamp(-above, 0.0, 60.0);
        float web = caustics((at.xz + Sea.zw) * .7853982, Sea.y * .5) * exp(-deep * .11) * max(n.y * .8 + .2, 0.0);
        c += base * light.rgb * web * .9 * under * (1.0 - smoothstep(40.0, 90.0, far));
        c *= mix(vec3(1.0), vec3(.76, .91, .98) * exp(-deep * vec3(.028, .012, .007)), under);
    }
    c += texture(Sampler3, uv).rgb * Hide.y;
    float alpha = skin.a * tint.a;
    if (Hide.w > 0.0) {
        // A ghost: lit from within, clearer where it faces the eye, with bands of mist going up. Above one it fades away.
        float there = min(Hide.w, 1.0), rim = pow(1.0 - facing, 1.6);
        float lum = dot(skin.rgb, vec3(.35, .5, .15));
        vec2 w = at.xz + Sea.zw;
        float mist = .5 + .5 * sin((at.y - Sea.x) * 1.7 + sin(w.x * .31 + Sea.y) + sin(w.y * .27 - Sea.y * .7) - Sea.y * 1.1);
        vec3 pale = mix(vec3(.06, .34, .36), vec3(.62, 1.0, .90), clamp(lum * 1.25 + rim * .35, 0.0, 1.0)) * (.55 + .30 * mist);
        c = mix(c, pale + texture(Sampler3, uv).rgb * Hide.y, there * .92);
        alpha *= mix(1.0, .40 + .30 * lum + .30 * rim + .10 * mist, there);
        if (Hide.w > 1.0) {
            float gone = Hide.w - 1.0, bit = hash(floor(uv * vec2(textureSize(Sampler0, 0)) * .5));
            if (bit < gone * 1.05 - .05) discard;
            alpha *= 1.0 - gone * .7;
        }
    }
    fragColor = linear_fog(vec4(c, alpha) * ColorModulator, length(at), FogStart, FogEnd, FogColor);
}
