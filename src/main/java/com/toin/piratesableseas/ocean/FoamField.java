package com.toin.piratesableseas.ocean;

import java.util.Random;

/**
 * High-performance 2D scalar foam field with camera-centric spatial scrolling,
 * exponential temporal decay, and active turbulence bubble particle generation.
 * <p>
 * Foam is dynamically generated from:
 * <ul>
 *   <li><b>Jacobian compression factor:</b> Gerstner wave surface folding at steep breaking crests.</li>
 *   <li><b>Wake gradient magnitude:</b> Spatial slope turbulence trailing behind ships and swimmers.</li>
 * </ul>
 * Foam lingers and decays smoothly over ~2.5 seconds, naturally drifting with water movement.
 */
public final class FoamField {

    @FunctionalInterface
    public interface BubbleSpawner {
        void spawnBubble(double x, double y, double z, double vx, double vy, double vz);
    }

    @FunctionalInterface
    public interface CollisionSpawner {
        void spawnCollision(double x, double y, double z, double foamFactor, WaveVec3 normal);
    }

    public static final int GRID_SIZE = 64; // 64x64 meter coverage (~16 KB heap)
    public static final float SPAWN_RATE = 3.0f; // Intensity injection per second
    public static final float DECAY_RATE = 0.45f; // Exponential decay per second (~1.8s lingering half-life)
    public static final float CAUSTICS_DECAY_RATE = 0.22f; // Slower dissipation (half-life ~4.0s)

    private final float[][] foamGrid = new float[GRID_SIZE][GRID_SIZE];
    private final float[][] causticsGrid = new float[GRID_SIZE][GRID_SIZE];
    private final float[][] rateOfIncrease = new float[GRID_SIZE][GRID_SIZE];
    private final Random rng = new Random();

    private int originX = Integer.MIN_VALUE;
    private int originZ = Integer.MIN_VALUE;
    private boolean initialized = false;

    public FoamField() {}

    /**
     * Updates the foam field around the viewer's current world position.
     * Automatically scrolls the internal grid when the viewer moves across block boundaries.
     *
     * @param centerWorldX Viewer/camera X coordinate
     * @param centerWorldZ Viewer/camera Z coordinate
     * @param deltaTime    Frame delta time in seconds
     * @param worldTime    Minecraft world time in ticks
     */
    public void update(double centerWorldX, double centerWorldZ, double deltaTime, long worldTime) {
        double dt = Math.min(0.1, Math.max(0.001, deltaTime));
        int targetOriginX = (int) Math.floor(centerWorldX) - GRID_SIZE / 2;
        int targetOriginZ = (int) Math.floor(centerWorldZ) - GRID_SIZE / 2;

        if (!initialized) {
            originX = targetOriginX;
            originZ = targetOriginZ;
            initialized = true;
        } else {
            int shiftX = targetOriginX - originX;
            int shiftZ = targetOriginZ - originZ;
            if (shiftX != 0 || shiftZ != 0) {
                shiftGrid(shiftX, shiftZ);
                originX = targetOriginX;
                originZ = targetOriginZ;
            }
        }

        FoamSettings settings = FoamSettings.get();
        float decayFactor = Math.max(0.0f, 1.0f - DECAY_RATE / (float) settings.lifetime() * (float) dt);
        float causticsDecayFactor = Math.max(0.0f, 1.0f - CAUSTICS_DECAY_RATE / (float) settings.lifetime() * (float) dt);
        float spawnRate = SPAWN_RATE * (float) settings.strength();

        // Move foam with the wave direction and current drift, and blend neighbouring foam patches together
        double centerX = originX + GRID_SIZE * 0.5;
        double centerZ = originZ + GRID_SIZE * 0.5;
        advectAndMix((float) dt, settings, centerX, centerZ, worldTime);

        for (int gx = 0; gx < GRID_SIZE; gx++) {
            double worldX = originX + gx;
            for (int gz = 0; gz < GRID_SIZE; gz++) {
                double worldZ = originZ + gz;

                // 1. Foam from Gerstner wave breaking crests (height-gated, stochastic patches)
                double waveFoam = GerstnerOcean.getFoamFactor(worldX, worldZ, worldTime);

                // Pure natural wave foam injection
                double totalInput = waveFoam;

                float prev = foamGrid[gx][gz];
                float current = prev;

                // Accumulate new foam when breaking crests or active vessel churn is present
                if (totalInput > 0.025) {
                    current = Math.min(1.0f, current + (float) (totalInput * spawnRate * dt));
                }

                // Smooth exponential dissipation
                current *= decayFactor;
                if (current < 1e-3f) {
                    current = 0.0f;
                }

                foamGrid[gx][gz] = current;

                // Rate of increase (rising turbulence) drives bubble generation
                float rate = Math.max(0.0f, (current - prev) / (float) dt);
                rateOfIncrease[gx][gz] = rate;

                // 2. Trailing caustics and dissolving foam lace
                float prevCaustic = causticsGrid[gx][gz];
                float currentCaustic = prevCaustic;

                if (totalInput > 0.05) {
                    currentCaustic = Math.min(1.0f, currentCaustic + (float) (totalInput * spawnRate * dt));
                }

                currentCaustic *= causticsDecayFactor;
                if (currentCaustic < 1e-3f) {
                    currentCaustic = 0.0f;
                }
                causticsGrid[gx][gz] = currentCaustic;
            }
        }
    }

    private final float[][] scratch = new float[GRID_SIZE][GRID_SIZE];

    /**
     * Semi-Lagrangian advection of foam along the wave/wind direction plus diffusion that
     * blends neighbouring foam patches together (foam clumps merge and smear as they travel).
     */
    private void advectAndMix(float dt, FoamSettings settings, double centerX, double centerZ, long worldTime) {
        OceanConfig cfg = GerstnerOcean.getConfig();
        float weather = (float) Math.min(1.0, GerstnerOcean.getWeatherIntensity());
        float speed = (float) ((0.30 + 0.03 * cfg.windSpeed()) * settings.drift() * weather); // blocks per second
        float vx = (float) cfg.windDirX() * speed;
        float vz = (float) cfg.windDirZ() * speed;

        if (OceanCurrents.isEnabled()) {
            long seed = cfg.seed();
            OceanCurrents.Current current = OceanCurrents.sample(seed, centerX, centerZ, worldTime);
            float driftScale = (float) (settings.drift() * weather);
            vx += (float) (current.vx() * GerstnerOcean.TICKS_PER_SECOND * driftScale);
            vz += (float) (current.vz() * GerstnerOcean.TICKS_PER_SECOND * driftScale);
        }

        float mix = Math.min(0.5f, 0.9f * (float) settings.mixing() * dt * weather);

        for (int gx = 0; gx < GRID_SIZE; gx++) {
            for (int gz = 0; gz < GRID_SIZE; gz++) {
                float sx = gx - vx * dt;
                float sz = gz - vz * dt;
                float advected = sampleGrid(sx, sz);
                if (mix > 0.0f) {
                    float avg = 0.25f * (cell(gx - 1, gz) + cell(gx + 1, gz) + cell(gx, gz - 1) + cell(gx, gz + 1));
                    advected += (avg - advected) * mix;
                }
                scratch[gx][gz] = advected;
            }
        }
        for (int i = 0; i < GRID_SIZE; i++) {
            System.arraycopy(scratch[i], 0, foamGrid[i], 0, GRID_SIZE);
        }

        // Advect trailing caustics slightly with wind and current drift
        for (int gx = 0; gx < GRID_SIZE; gx++) {
            for (int gz = 0; gz < GRID_SIZE; gz++) {
                float sx = gx - vx * dt;
                float sz = gz - vz * dt;
                float advected = sampleCausticsGrid(sx, sz);
                if (mix > 0.0f) {
                    float avg = 0.25f * (causticsCell(gx - 1, gz) + causticsCell(gx + 1, gz) + causticsCell(gx, gz - 1) + causticsCell(gx, gz + 1));
                    advected += (avg - advected) * (mix * 0.5f);
                }
                scratch[gx][gz] = advected;
            }
        }
        for (int i = 0; i < GRID_SIZE; i++) {
            System.arraycopy(scratch[i], 0, causticsGrid[i], 0, GRID_SIZE);
        }
    }

    private float cell(int x, int z) {
        int cx = Math.max(0, Math.min(GRID_SIZE - 1, x));
        int cz = Math.max(0, Math.min(GRID_SIZE - 1, z));
        return foamGrid[cx][cz];
    }

    private float sampleGrid(float x, float z) {
        int x0 = (int) Math.floor(x);
        int z0 = (int) Math.floor(z);
        float fx = x - x0;
        float fz = z - z0;
        float top = cell(x0, z0) * (1.0f - fx) + cell(x0 + 1, z0) * fx;
        float btm = cell(x0, z0 + 1) * (1.0f - fx) + cell(x0 + 1, z0 + 1) * fx;
        return top * (1.0f - fz) + btm * fz;
    }

    private float causticsCell(int x, int z) {
        int cx = Math.max(0, Math.min(GRID_SIZE - 1, x));
        int cz = Math.max(0, Math.min(GRID_SIZE - 1, z));
        return causticsGrid[cx][cz];
    }

    private float sampleCausticsGrid(float x, float z) {
        int x0 = (int) Math.floor(x);
        int z0 = (int) Math.floor(z);
        float fx = x - x0;
        float fz = z - z0;
        float top = causticsCell(x0, z0) * (1.0f - fx) + causticsCell(x0 + 1, z0) * fx;
        float btm = causticsCell(x0, z0 + 1) * (1.0f - fx) + causticsCell(x0 + 1, z0 + 1) * fx;
        return top * (1.0f - fz) + btm * fz;
    }

    /**
     * Shifts existing grid values when the camera/player moves to preserve world-space coordinates.
     */
    private void shiftGrid(int shiftX, int shiftZ) {
        if (Math.abs(shiftX) >= GRID_SIZE || Math.abs(shiftZ) >= GRID_SIZE) {
            // Moved completely beyond the current grid: clear everything
            for (int i = 0; i < GRID_SIZE; i++) {
                for (int j = 0; j < GRID_SIZE; j++) {
                    foamGrid[i][j] = 0.0f;
                    causticsGrid[i][j] = 0.0f;
                    rateOfIncrease[i][j] = 0.0f;
                }
            }
            return;
        }

        float[][] tempFoam = new float[GRID_SIZE][GRID_SIZE];
        float[][] tempCaustics = new float[GRID_SIZE][GRID_SIZE];
        for (int x = 0; x < GRID_SIZE; x++) {
            int srcX = x + shiftX;
            if (srcX < 0 || srcX >= GRID_SIZE) continue;
            for (int z = 0; z < GRID_SIZE; z++) {
                int srcZ = z + shiftZ;
                if (srcZ < 0 || srcZ >= GRID_SIZE) continue;
                tempFoam[x][z] = foamGrid[srcX][srcZ];
                tempCaustics[x][z] = causticsGrid[srcX][srcZ];
            }
        }

        for (int i = 0; i < GRID_SIZE; i++) {
            System.arraycopy(tempFoam[i], 0, foamGrid[i], 0, GRID_SIZE);
            System.arraycopy(tempCaustics[i], 0, causticsGrid[i], 0, GRID_SIZE);
        }
    }

    /**
     * Samples bilinear interpolated foam intensity [0.0, 1.0] at world coordinate (worldX, worldZ).
     */
    public float getFoam(double worldX, double worldZ) {
        if (!initialized) return 0.0f;

        double localX = worldX - originX;
        double localZ = worldZ - originZ;

        if (localX < 0.0 || localX >= GRID_SIZE - 1 || localZ < 0.0 || localZ >= GRID_SIZE - 1) {
            return 0.0f;
        }

        int x0 = (int) localX;
        int z0 = (int) localZ;
        int x1 = x0 + 1;
        int z1 = z0 + 1;

        float fx = (float) (localX - x0);
        float fz = (float) (localZ - z0);

        float v00 = foamGrid[x0][z0];
        float v10 = foamGrid[x1][z0];
        float v01 = foamGrid[x0][z1];
        float v11 = foamGrid[x1][z1];

        float top = v00 * (1.0f - fx) + v10 * fx;
        float btm = v01 * (1.0f - fx) + v11 * fx;

        return top * (1.0f - fz) + btm * fz;
    }

    /**
     * Samples bilinear interpolated caustics intensity [0.0, 1.0] at world coordinate (worldX, worldZ).
     */
    public float getCaustics(double worldX, double worldZ) {
        if (!initialized) return 0.0f;

        double localX = worldX - originX;
        double localZ = worldZ - originZ;

        if (localX < 0.0 || localX >= GRID_SIZE - 1 || localZ < 0.0 || localZ >= GRID_SIZE - 1) {
            return 0.0f;
        }

        int x0 = (int) localX;
        int z0 = (int) localZ;
        int x1 = x0 + 1;
        int z1 = z0 + 1;

        float fx = (float) (localX - x0);
        float fz = (float) (localZ - z0);

        float v00 = causticsGrid[x0][z0];
        float v10 = causticsGrid[x1][z0];
        float v01 = causticsGrid[x0][z1];
        float v11 = causticsGrid[x1][z1];

        float top = v00 * (1.0f - fx) + v10 * fx;
        float btm = v01 * (1.0f - fx) + v11 * fx;

        return top * (1.0f - fz) + btm * fz;
    }

    /**
     * Samples the foam field's rate of increase (rising turbulence) at world coordinate (worldX, worldZ).
     */
    public float getRateOfIncrease(double worldX, double worldZ) {
        if (!initialized) return 0.0f;

        int gx = (int) Math.floor(worldX) - originX;
        int gz = (int) Math.floor(worldZ) - originZ;

        if (gx < 0 || gx >= GRID_SIZE || gz < 0 || gz >= GRID_SIZE) {
            return 0.0f;
        }

        return rateOfIncrease[gx][gz];
    }

    /**
     * Spawns bubble particles driven by rising foam turbulence (rate of increase).
     *
     * @param spawner   Particle spawner callback
     * @param camX      Camera X
     * @param camY      Camera Y
     * @param camZ      Camera Z
     * @param worldTime Minecraft world time in ticks
     */
    public void spawnBubbleParticles(BubbleSpawner spawner, double camX, double camY, double camZ, long worldTime) {
        if (spawner == null || !initialized) return;

        int r = 18; // 36m diameter around player
        int startX = Math.max(0, (int) Math.floor(camX - r) - originX);
        int endX = Math.min(GRID_SIZE - 1, (int) Math.floor(camX + r) - originX);
        int startZ = Math.max(0, (int) Math.floor(camZ - r) - originZ);
        int endZ = Math.min(GRID_SIZE - 1, (int) Math.floor(camZ + r) - originZ);

        for (int gx = startX; gx <= endX; gx += 2) {
            for (int gz = startZ; gz <= endZ; gz += 2) {
                float rate = rateOfIncrease[gx][gz];
                float foam = foamGrid[gx][gz];

                // Spawn bubbles on active rising turbulence or rich persistent foam
                if ((rate > 0.08f || foam > 0.25f) && rng.nextFloat() < 0.28f) {
                    double worldX = originX + gx + rng.nextDouble();
                    double worldZ = originZ + gz + rng.nextDouble();

                    float surfY = GerstnerOcean.getVisualSurfaceHeight(worldX, worldZ, worldTime);
                    if (Math.abs(surfY - camY) > 25.0) continue;

                    double vx = (rng.nextDouble() - 0.5) * 0.04;
                    double vy = 0.01 + rng.nextDouble() * 0.03;
                    double vz = (rng.nextDouble() - 0.5) * 0.04;

                    spawner.spawnBubble(worldX, surfY - 0.02, worldZ, vx, vy, vz);
                }
            }
        }
    }

    private long lastCollisionSpawnTick = -1;

    /**
     * Scans for localized wave-on-wave collisions (constructive crest interference)
     * and triggers splash bursts (Jacobian < 0.88 and foam factor > 0.45).
     *
     * @param spawner   Collision burst spawner callback
     * @param camX      Camera X
     * @param camY      Camera Y
     * @param camZ      Camera Z
     * @param worldTime Minecraft world time in ticks
     */
    public void spawnWaveCollisionParticles(CollisionSpawner spawner, double camX, double camY, double camZ, long worldTime) {
        if (spawner == null || !initialized) return;

        // Rate limit: evaluate wave-on-wave collisions at most once per world tick
        if (worldTime == lastCollisionSpawnTick) return;
        lastCollisionSpawnTick = worldTime;

        int r = 18; // 36m diameter around player
        int startX = Math.max(0, (int) Math.floor(camX - r) - originX);
        int endX = Math.min(GRID_SIZE - 1, (int) Math.floor(camX + r) - originX);
        int startZ = Math.max(0, (int) Math.floor(camZ - r) - originZ);
        int endZ = Math.min(GRID_SIZE - 1, (int) Math.floor(camZ + r) - originZ);

        for (int gx = startX; gx <= endX; gx += 3) {
            for (int gz = startZ; gz <= endZ; gz += 3) {
                double worldX = originX + gx + rng.nextDouble();
                double worldZ = originZ + gz + rng.nextDouble();

                // 1. Check Jacobian compression threshold (< 0.88 indicates intense constructive folding)
                double jacobian = GerstnerOcean.getJacobian(worldX, worldZ, worldTime);
                if (jacobian < 0.88) {
                    // 2. Check foam factor threshold (> 0.45 indicates active whitecap crest)
                    double foam = GerstnerOcean.getFoamFactor(worldX, worldZ, worldTime);
                    if (foam > 0.45 && rng.nextFloat() < 0.22f) {
                        float surfY = GerstnerOcean.getVisualSurfaceHeight(worldX, worldZ, worldTime);
                        if (Math.abs(surfY - camY) > 25.0) continue;

                        WaveVec3 normal = GerstnerOcean.getSurfaceNormal(worldX, worldZ, worldTime, 0.0f);
                        spawner.spawnCollision(worldX, surfY, worldZ, foam, normal);
                    }
                }
            }
        }
    }

    /**
     * Directly injects foam intensity into the grid (e.g. for unit tests or scripted events).
     */
    public void injectFoam(double worldX, double worldZ, float amount) {
        if (!initialized) {
            originX = (int) Math.floor(worldX) - GRID_SIZE / 2;
            originZ = (int) Math.floor(worldZ) - GRID_SIZE / 2;
            initialized = true;
        }

        int gx = (int) Math.floor(worldX) - originX;
        int gz = (int) Math.floor(worldZ) - originZ;

        if (gx >= 0 && gx < GRID_SIZE && gz >= 0 && gz < GRID_SIZE) {
            foamGrid[gx][gz] = Math.min(1.0f, foamGrid[gx][gz] + amount);
        }
    }

    /**
     * Directly injects caustics intensity into the grid (e.g. for unit tests or scripted events).
     */
    public void injectCaustics(double worldX, double worldZ, float amount) {
        if (!initialized) {
            originX = (int) Math.floor(worldX) - GRID_SIZE / 2;
            originZ = (int) Math.floor(worldZ) - GRID_SIZE / 2;
            initialized = true;
        }

        int gx = (int) Math.floor(worldX) - originX;
        int gz = (int) Math.floor(worldZ) - originZ;

        if (gx >= 0 && gx < GRID_SIZE && gz >= 0 && gz < GRID_SIZE) {
            causticsGrid[gx][gz] = Math.min(1.0f, causticsGrid[gx][gz] + amount);
        }
    }
}
