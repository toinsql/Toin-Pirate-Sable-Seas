// Shared by the surf passes. The numbers marked in SurfMath.java must match.
const float SURF_SPAN = 7.5;
const float SURF_UP = 1.5;
const float SURF_DOWN = 3.7;

// The phase carries the part of the sum that comes from the tile's place in the world, where a float would run out of digits.
float surfUneven(vec2 p, vec3 phase, float seed) {
    return 1.0 + 0.17 * sin(phase.x + p.x * 0.083 + p.y * 0.047 + seed * 2.1)
               + 0.15 * sin(phase.y + p.y * 0.091 - p.x * 0.039 + seed * 3.7)
               + 0.09 * sin(phase.z + (p.x + p.y) * 0.23 + seed * 5.3);
}

float surfReach(float height) {
    return height <= 0.12 ? 0.0 : 0.6 + 3.6 * height;
}

float surfRush(float age) {
    if (age <= 0.0 || age >= SURF_UP + SURF_DOWN) return 0.0;
    float t = age < SURF_UP ? 1.0 - age / SURF_UP : (age - SURF_UP) / SURF_DOWN;
    return 1.0 - t * t;
}

// Texture: r froth, g lace, b streaks, a bubbles.
// Thick foam is a solid mat. As it thins, only the net between the bubbles is left.
float surfFoam(vec4 coarse, vec4 fine, float density) {
    float net = max(coarse.g, fine.g * 0.72);
    float mat = 0.34 + 0.66 * mix(coarse.r, fine.r, 0.45);
    float body = mix(net, mat, smoothstep(0.5, 0.95, density));
    float cut = (1.0 - density) * 0.93;
    return smoothstep(cut, cut + 0.30, body) * smoothstep(0.0, 0.10, density);
}

// Lumps and hollows of the mat, lit from above.
vec3 surfWhite(vec4 coarse, vec4 fine) {
    float relief = 0.60 * coarse.r + 0.40 * fine.r;
    return mix(vec3(0.60, 0.74, 0.83), vec3(1.0), smoothstep(0.18, 0.78, relief));
}

// Light of the plankton: strongest where the water is torn, gone where it lies still.
vec3 surfGlow(vec4 coarse, vec4 fine, float stirred) {
    float grain = 0.35 + 0.9 * smoothstep(0.35, 0.85, max(coarse.g, fine.a));
    return vec3(0.05, 0.52, 0.95) * stirred * grain;
}
