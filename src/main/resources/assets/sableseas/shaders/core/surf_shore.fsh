#version 150

#moj_import <sableseas:surf.glsl>

uniform sampler2D Sampler0; // foam
uniform sampler2D Sampler1; // blocks
// Corner of the tile in the world, wrapped where every pattern below repeats.
uniform vec3 World;
uniform mat4 WaveAge;
uniform vec4 WaterTint;
uniform vec4 SkyTint;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform float SurfTime;
uniform float NightGlow;

in vec3 light;
in vec4 look; // energy, darkening, replacement, gloss
in vec2 atlas;
in vec3 ground;
in vec3 eye;
in float run;
in float vertexDistance;
flat in int kind;
in vec2 inland;
in vec4 farthest0;
in vec4 farthest1;
in vec2 farthest2;
in float thickness;
in float most; // the farthest any wave got here

out vec4 fragColor;

// Premultiplied "over".
void lay(inout vec4 under, vec3 color, float alpha) {
    alpha = clamp(alpha, 0.0, 1.0);
    under = vec4(color * alpha, alpha) + under * (1.0 - alpha);
}

void main() {
    // Ground no wave reached lately. The ragged edge never strays farther than this.
    if (run > most + 1.3) discard;
    vec2 world = World.xz + ground.xz;
    vec4 broad = texture(Sampler0, world / 24.0);
    vec4 close = texture(Sampler0, world / 5.0 + broad.rg * 0.05);
    // The edge of the water is never a straight line.
    float wobble = (broad.r - 0.5) * 1.5 + (close.r - 0.5) * 0.45;
    bool side = kind == 1 || kind == 3;
    float ragged = side ? wobble * 0.5 : wobble;
    float here = run + ragged;

    float film = 0.0, foam = 0.0, damp = 0.0, fresh = 0.0, mark = 0.0, carried = 0.0;
    for (int i = 0; i < 10; i++) {
        float age = WaveAge[i / 4][i % 4];
        if (age <= 0.0) continue;
        float far = i < 4 ? farthest0[i] : i < 8 ? farthest1[i - 4] : farthest2[i - 8];
        float edge = far * surfRush(age) - here;
        if (edge > 0.0) {
            float fill = smoothstep(0.0, 0.22, edge);
            if (fill >= film) carried = far * surfRush(age);
            film = max(film, fill);
            float rising = 1.0 - smoothstep(SURF_UP * 0.8, SURF_UP * 1.6, age);
            float lip = exp(-edge * mix(1.6, 0.75, rising)) * mix(0.62, 0.98, rising);
            foam = max(foam, max(lip, 0.80 * exp(-age / 2.6)) * fill);
        }
        if (far > here && kind != 2) {
            float turn = sqrt(1.0 - max(here, 0.0) / far);
            float left = age - (SURF_UP + SURF_DOWN * turn);
            float came = age - SURF_UP * (1.0 - turn);
            if (came > 0.0) {
                damp = max(damp, left < 0.0 ? 1.0 : exp(-left / 26.0));
                fresh = max(fresh, left < 0.0 ? 1.0 : exp(-left / 3.2));
            }
            // The line of bubbles a wave leaves where it stopped.
            float rest = age - SURF_UP;
            if (rest > 0.0) mark = max(mark, (1.0 - smoothstep(0.03, 0.34, far - here)) * exp(-rest / 5.5));
        }
    }
    if (kind == 3) {
        float end = 1.0 - smoothstep(0.35, 1.25, ground.y + (broad.r - 0.5) * 0.9);
        film *= end;
        foam *= end;
        damp *= end;
        mark = 0.0;
    }
    vec3 toEye = normalize(-eye);
    float grazing = pow(1.0 - clamp(toEye.y, 0.0, 1.0), 4.0);
    vec3 sky = SkyTint.rgb;
    vec4 color = vec4(0.0);

    // What the water left on the ground.
    if (kind != 2 && max(damp, mark) > 0.01) {
        float patchy = smoothstep(0.10, 0.62, damp * (0.72 + 0.55 * close.r));
        lay(color, vec3(0.02, 0.018, 0.012) * light, look.g * patchy);
        if (look.b > 0.0) {
            vec4 other = texture(Sampler1, atlas);
            float grip = smoothstep(0.32, 0.60, damp * (0.55 + 0.75 * broad.r));
            lay(color, other.rgb * light * mix(1.0, 0.82, fresh), look.b * grip * other.a);
        }
        if (kind == 0) {
            // Puddles stay in the low spots and turn into mirrors at a low angle.
            float pool = fresh * smoothstep(0.62, 0.30, close.r) + 0.45 * fresh;
            lay(color, sky, look.a * pool * (0.05 + 0.80 * grazing));
        }
        float bubbles = mark * smoothstep(0.42, 0.80, 0.6 * close.a + 0.55 * texture(Sampler0, world / 2.4).g);
        lay(color, vec3(0.97, 0.99, 1.0) * light, bubbles * 0.85);
        // A few grains stay lit on the sand for a moment.
        if (NightGlow > 0.0) color.rgb += vec3(0.05, 0.52, 0.95) * NightGlow * fresh * smoothstep(0.72, 0.95, close.a) * 0.8;
    }
    // The water itself, over it.
    if (film > 0.01) {
        vec2 moving = (world - inland * carried * 0.75) / SURF_SPAN;
        // Down a wall the water hangs in streaks instead of lying flat.
        if (side) moving = vec2(world.x + world.y, ground.y * 0.55 + carried * 0.12) / SURF_SPAN;
        vec4 coarse = texture(Sampler0, moving);
        vec4 fine = texture(Sampler0, moving * 2.7 + vec2(0.37, 0.71));
        float depth = clamp(thickness * 3.2, 0.0, 1.0);
        vec3 water = mix(WaterTint.rgb * light, sky, 0.12 + 0.55 * grazing);
        float sheet = film * (0.13 + 0.40 * depth + 0.24 * grazing);
        if (side) sheet = film * 0.30;
        if (kind == 2) {
            float reach = smoothstep(-4.0, -0.8, run);
            sheet *= 0.35 * reach;
            foam *= reach;
        }
        lay(color, water, sheet);
        float cover = surfFoam(coarse, fine, clamp(foam, 0.0, 1.0)) * smoothstep(0.0, 0.35, film);
        lay(color, surfWhite(coarse, fine) * light, cover * 0.95);
        float shine = kind == 2 ? 0.4 : 1.0;
        if (NightGlow > 0.0) color.rgb += surfGlow(coarse, fine, NightGlow * film * (0.10 + 0.70 * foam * foam)) * shine;
    }

    if (color.a < 0.01) discard;
    float fog = smoothstep(FogStart, FogEnd, vertexDistance);
    fragColor = color * (1.0 - fog);
}
