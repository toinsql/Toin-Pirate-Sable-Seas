#version 150

// ============================================================================
// ocean_wave.vsh - Physics Mod Ocean Vertex Shader
//
// Matches Physics Mod Ocean (Image 2): authentic pixelated Minecraft water
// texture mapping, rolling wave spectrum, analytical normals, lockstep time parity.
// ============================================================================

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;
in vec3 Normal;

uniform mat4 OceanModelViewMat;
uniform mat4 OceanProjMat;

// Continuous animation time in lockstep with CPU physics: (gameTime + partialTick) / 20.0
uniform float OceanTime;
uniform vec3 CameraPosition;
uniform float SeaLevel;
uniform float WeatherIntensity;

out vec4 vertexColor;
out vec2 texCoord0;
out vec3 worldPosition;
out vec3 surfaceNormal;
out vec3 viewVector;
out float waveHeightFactor;

// ----------------------------------------------------------------------------
// Analytical Gerstner Octave Definition (Identical to GerstnerOcean.java)
// ----------------------------------------------------------------------------
struct WaveOctave {
    float amplitude;
    float wavelength;
    float waveNumber;
    float frequency;
    float steepness;
    vec2 direction;
    float qA;
    float kA;
    float kQA;
    float widthBeta;
};

const int NUM_OCTAVES = 4;
const float GRAVITY = 9.81;

WaveOctave getOctave(int index) {
    WaveOctave oct;
    if (index == 0) {
        // Octave 1: Primary swell (L=22m, A=0.50m, angle=32 deg, S=0.65)
        oct.amplitude = 0.50;
        oct.wavelength = 22.0;
        oct.direction = normalize(vec2(0.8480481, 0.5299193));
        oct.steepness = 0.65;
    } else if (index == 1) {
        // Octave 2: Secondary swell (L=14m, A=0.32m, angle=68 deg, S=0.60)
        oct.amplitude = 0.32;
        oct.wavelength = 14.0;
        oct.direction = normalize(vec2(0.3746066, 0.9271839));
        oct.steepness = 0.60;
    } else if (index == 2) {
        // Octave 3: Wind chop (L=7.5m, A=0.18m, angle=-22 deg, S=0.55)
        oct.amplitude = 0.18;
        oct.wavelength = 7.5;
        oct.direction = normalize(vec2(0.9271839, -0.3746066));
        oct.steepness = 0.55;
    } else {
        // Octave 4: Capillary ripples (L=3.8m, A=0.08m, angle=85 deg, S=0.50)
        oct.amplitude = 0.08;
        oct.wavelength = 3.8;
        oct.direction = normalize(vec2(0.0871557, 0.9961947));
        oct.steepness = 0.50;
    }

    oct.waveNumber = 6.28318530718 / oct.wavelength;
    oct.frequency = sqrt(GRAVITY * oct.waveNumber);
    float qMax = 1.0 / max(0.0001, oct.waveNumber * oct.amplitude * float(NUM_OCTAVES));
    float q = oct.steepness * qMax;

    oct.qA = q * oct.amplitude;
    oct.kA = oct.waveNumber * oct.amplitude;
    oct.kQA = oct.waveNumber * oct.qA;
    oct.widthBeta = 0.0;

    return oct;
}

void main() {
    vec2 worldXZ = Position.xz + CameraPosition.xz;

    float timeSec = OceanTime;
    float intensity = (WeatherIntensity > 0.0) ? WeatherIntensity : 1.0;
    float currentSeaLevel = (SeaLevel > 0.0) ? SeaLevel : 63.0;

    float dispX = 0.0;
    float dispZ = 0.0;
    float dispY = 0.0;

    // Partial derivatives for analytical normal
    float dX_dx = 0.0;
    float dX_dz = 0.0;
    float dZ_dz = 0.0;
    float dY_dx = 0.0;
    float dY_dz = 0.0;

    for (int i = 0; i < NUM_OCTAVES; i++) {
        WaveOctave oct = getOctave(i);

        float a = oct.amplitude * intensity;
        float qa = oct.qA * intensity;
        float ka = oct.kA * intensity;
        float kqa = oct.kQA * intensity;

        // Phase theta = k * (D dot P) + omega * t
        float theta = oct.waveNumber * dot(oct.direction, worldXZ) + oct.frequency * timeSec;
        float sinTheta, cosTheta, mFactor;
        if (abs(oct.widthBeta) > 0.0001) {
            float sinRaw = sin(theta);
            float cosRaw = cos(theta);
            float thetaStar = theta + oct.widthBeta * sinRaw * (1.0 - cosRaw);
            sinTheta = sin(thetaStar);
            cosTheta = cos(thetaStar);
            float cos2Theta = 2.0 * cosRaw * cosRaw - 1.0;
            mFactor = 1.0 + oct.widthBeta * (cosRaw - cos2Theta);
        } else {
            sinTheta = sin(theta);
            cosTheta = cos(theta);
            mFactor = 1.0;
        }

        // Vertical displacement
        dispY += a * cosTheta;

        // Subtle horizontal displacement (scaled to preserve crisp texture mapping without distortion)
        dispX -= qa * oct.direction.x * sinTheta * 0.35;
        dispZ -= qa * oct.direction.y * sinTheta * 0.35;

        // Partial Derivatives
        float cosFactor = kqa * cosTheta * 0.35 * mFactor;
        dX_dx += cosFactor * oct.direction.x * oct.direction.x;
        dX_dz += cosFactor * oct.direction.x * oct.direction.y;
        dZ_dz += cosFactor * oct.direction.y * oct.direction.y;

        float sinFactor = ka * sinTheta * mFactor;
        dY_dx += sinFactor * oct.direction.x;
        dY_dz += sinFactor * oct.direction.y;
    }

    // Smooth boundary distance taper between 64m and 80m from camera
    float distFromCam = length(Position.xz);
    float taper = 1.0 - smoothstep(64.0, 80.0, distFromCam);
    dispX *= taper;
    dispZ *= taper;
    dispY *= taper;

    // Tangent T and Binormal B
    vec3 T = vec3(1.0 - dX_dx * taper, -dY_dx * taper, -dX_dz * taper);
    vec3 B = vec3(-dX_dz * taper, -dY_dz * taper, 1.0 - dZ_dz * taper);

    // Exact Surface Normal: N = normalize(B x T)
    vec3 normal = normalize(cross(B, T));

    // World position of displaced surface point
    vec3 worldPos = vec3(worldXZ.x + dispX, currentSeaLevel + dispY, worldXZ.y + dispZ);

    // Camera-relative view position
    vec3 viewPos;
    viewPos.x = Position.x + dispX;
    viewPos.z = Position.z + dispZ;
    viewPos.y = (currentSeaLevel + dispY) - CameraPosition.y;

    gl_Position = OceanProjMat * OceanModelViewMat * vec4(viewPos, 1.0);

    // Texture UVs and attributes
    texCoord0 = UV0;
    vertexColor = Color;
    worldPosition = worldPos;
    surfaceNormal = normal;

    vec3 viewDir = normalize(CameraPosition - worldPos);
    viewVector = viewDir;

    // Height factor for subtle wave crest froth
    float maxAmp = 1.08 * intensity;
    waveHeightFactor = clamp(dispY / max(0.001, maxAmp), -1.0, 1.0);
}
