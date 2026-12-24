#version 150

// Everything the giants throw, burn and charge, in one draw. Colours leave already multiplied by their opacity, so a
// light (opacity zero) and a cloud can share the same blending.
uniform float FogStart;
uniform float FogEnd;
uniform float Seconds;

in vec2 uv;
in vec4 tint;
in float far;
flat in int kind;
flat in float seed;
in vec2 info;
in vec3 normal;

out vec4 fragColor;

float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * .1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}
float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
}
float fbm(vec2 p) {
    float s = 0.0, a = .5;
    for (int i = 0; i < 4; i++) {
        s += a * noise(p);
        p = p * 2.03 + vec2(17.3, 9.1);
        a *= .5;
    }
    return s;
}
vec4 cover(vec3 c, float a) { return vec4(c * a, a); }
vec4 light(vec3 c, float a) { return vec4(c * a, 0.0); }

void main() {
    float age = info.x, extra = info.y;
    vec3 c = tint.rgb;
    float a = tint.a;
    vec4 o;
    vec2 s = vec2(seed * .37, seed * .71);
    if (kind == 0) {
        // Cloud of anything: smoke, ink, spray hanging in the air.
        float n = fbm(uv * 1.7 + s + vec2(0.0, -Seconds * .25));
        float body = smoothstep(1.0, .15, length(uv) + (n - .5) * 1.1 + age * age * .55);
        o = cover(c * (.62 + .75 * n + .18 * uv.y), a * body);
    } else if (kind == 1) {
        // A ball of light.
        float r = length(uv), ray = pow(abs(sin(atan(uv.y, uv.x) * 5.0 + seed)), 6.0) * .22;
        float g = exp(-r * r * 9.0) * 1.2 + exp(-r * 3.2) * (.45 + ray);
        g *= smoothstep(1.0, .6, r);
        o = light(mix(c, vec3(1.0), exp(-r * r * 22.0)), a * g);
    } else if (kind == 2) {
        // Sheet of water: solid at the foot, torn into lace and drops towards the rim.
        float n = fbm(vec2(uv.x * 26.0 + seed, uv.y * 3.4 - age * 5.0)), lace = fbm(vec2(uv.x * 70.0 - seed, uv.y * 11.0 - age * 9.0));
        float edge = uv.y * 1.15 + age * .75 - .22;
        float solid = smoothstep(edge - .2, edge + .14, n * .75 + lace * .42);
        float foot = smoothstep(0.0, .1, uv.y);
        vec3 w = mix(c * vec3(.42, .68, .80), c, smoothstep(.25, .85, lace + uv.y * .45));
        o = cover(w, a * solid * (.35 + .65 * foot) * (1.0 - age * age));
    } else if (kind == 3) {
        // Foam lying on the sea, eaten away as it ages.
        float n = fbm(uv * 1.3 + s) * .6 + fbm(uv * 4.1 - s) * .5;
        float band = 1.0 - pow(abs(extra * 2.0 - 1.0), 2.0);
        float k = smoothstep(.40 + age * .42, .62 + age * .42, n * (.45 + .75 * band));
        o = cover(c, a * k * band);
    } else if (kind == 4) {
        // Lightning: white thread, coloured halo.
        float d = abs(uv.y);
        float flick = .72 + .28 * noise(vec2(Seconds * 34.0, seed));
        o = light(mix(c, vec3(1.0), exp(-d * d * 40.0)), a * flick * (exp(-d * d * 60.0) * 1.7 + exp(-d * 4.0) * .55 * (1.0 - d)));
    } else if (kind == 5) {
        // Shaft of light with dust in it.
        float d = abs(uv.y);
        float dust = .6 + .8 * fbm(vec2(uv.x * 9.0 - Seconds * 1.6, uv.y * 2.6 + seed));
        o = light(c, a * pow(1.0 - d, 1.7) * dust * smoothstep(0.0, .04, uv.x) * (1.0 - .55 * uv.x));
    } else if (kind == 6) {
        // Shell of pressure: only the rim shows.
        float r = length(uv), w = mix(.24, .05, age);
        float rim = smoothstep(1.0 - w * 2.0, 1.0 - w * .35, r) * smoothstep(1.0, .97, r);
        float n = .55 + .7 * fbm(uv * 5.0 + s);
        o = vec4(c * (rim * n + .10 * (1.0 - age) * smoothstep(1.0, .2, r)) * a, rim * a * .16);
    } else if (kind == 7) {
        // Drop.
        float r = length(uv * vec2(1.0, 1.0));
        float k = smoothstep(1.0, .55, r);
        o = cover(c * (.72 + .5 * smoothstep(.2, -.6, uv.y + uv.x * .5)), a * k * .82);
    } else if (kind == 8) {
        // Column of water or steam going up fast.
        float d = abs(uv.y), n = fbm(vec2(uv.y * 3.0 + seed, uv.x * 5.0 - Seconds * 3.4)), m = fbm(vec2(uv.y * 7.0 - seed, uv.x * 12.0 - Seconds * 6.0));
        float body = smoothstep(.95, .1, d + (n - .5) * .9 + uv.x * uv.x * .35);
        o = cover(c * (.7 + .5 * m), a * body * (.35 + .65 * smoothstep(.2, .7, m + .3 * (1.0 - uv.x))) * (1.0 - smoothstep(.7, 1.0, uv.x + (n - .5) * .5)));
    } else if (kind == 9) {
        // Splinter, chip of shell or bone.
        float lit = .62 + .38 * abs(normal.y);
        if (abs(uv.x) + abs(uv.y) * .8 > 1.0) discard;
        o = cover(c * lit, a);
    } else if (kind == 11) {
        // Paper lantern: a box of light on its own little raft.
        vec2 q = uv;
        float wide = .50 + .10 * q.y;
        float box = smoothstep(.03, 0.0, max(abs(q.x) - wide, max(q.y - .72, -.62 - q.y)));
        float raft = smoothstep(.03, 0.0, max(abs(q.x) - .72, abs(q.y + .72) - .10));
        float rib = step(.90, fract(q.x * 2.6 + .5) ) + step(.93, fract(q.y * 2.4)) + smoothstep(wide - .07, wide - .02, abs(q.x));
        float flame = exp(-dot(q - vec2(0.0, -.28), q - vec2(0.0, -.28)) * 5.0) * (.85 + .15 * noise(vec2(Seconds * 7.0, seed)));
        vec3 paper = c * (.42 + .75 * flame) + vec3(1.0, .92, .7) * flame * .55;
        paper *= 1.0 - .45 * clamp(rib, 0.0, 1.0);
        o = mix(cover(vec3(.20, .12, .07), a * raft), vec4(paper * a, a * .92), box);
        if (box < .5 && raft < .5) discard;
    } else if (kind == 12) {
        // A fish out of the water, nose first.
        float y = uv.y, x = uv.x * 1.0;
        float body = .52 * sqrt(max(0.0, 1.0 - pow(abs(y - .18) / .80, 2.0)));
        float tail = y < -.42 ? (-.42 - y) * 1.15 + .06 : 0.0;
        float inside = step(abs(x), max(body, tail));
        if (inside < .5) discard;
        float scale_ = .82 + .30 * step(.5, fract(y * 7.0 + step(.5, fract(x * 5.0)) * .5));
        vec3 f = mix(c, vec3(1.0, .96, .72), smoothstep(-.1, .45, x + .1)) * scale_;
        if (length(vec2(x - .16, y - .66)) < .10) f = vec3(.06);
        o = cover(f, a);
    } else if (kind == 13) {
        // Hailstone.
        float r = length(uv);
        if (r > 1.0) discard;
        o = cover(c * (.74 + .36 * (1.0 - r) + .16 * uv.y), a * smoothstep(1.0, .7, r) * .95);
    } else {
        // Fire: from white to its colour to soot.
        float n = fbm(uv * 2.1 + s + vec2(0.0, -Seconds * 1.3));
        float r = length(uv) + (n - .5) * .9;
        float body = smoothstep(1.0, .3, r + age * .5);
        float heat = clamp(1.25 - age * 1.7 - r * .55 + n * .3, 0.0, 1.0);
        vec3 f = mix(vec3(.10, .09, .09), c, smoothstep(0.0, .45, heat));
        f = mix(f, vec3(1.0, .97, .86), smoothstep(.55, 1.0, heat));
        o = vec4(f * body * a, body * a * (1.0 - heat * .85));
    }
    o *= 1.0 - smoothstep(FogStart, FogEnd, far);
    if (o.a + o.r + o.g + o.b < .004) discard;
    fragColor = o;
}
