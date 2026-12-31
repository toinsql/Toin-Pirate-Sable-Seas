package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.toin.piratesableseas.SableSeasConfig;
import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.ocean.CoastalWaveField;
import com.toin.piratesableseas.ocean.CoastalWaveMath;
import com.toin.piratesableseas.ocean.FoamField;
import com.toin.piratesableseas.ocean.FoamSettings;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.SeaSwell;
import com.toin.piratesableseas.ocean.OceanConfig;
import com.toin.piratesableseas.ocean.RegionalSea;
import com.toin.piratesableseas.ocean.OceanEnvironment;
import com.toin.piratesableseas.ocean.OceanFoamMath;
import com.toin.piratesableseas.ocean.OceanSamplingWorker;
import com.toin.piratesableseas.ocean.StormFoamMath;
import com.toin.piratesableseas.ocean.ShoreFoamMath;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Dynamic ocean wave renderer replicating Physics Mod Ocean.
 * <p>
 * - Renders continuous undulating 3D wave geometry matching Physics Mod visuals.
 * - Dynamically matches the player's full render distance via 3 concentric snap-aligned LOD rings:
 *     Ring 0 (0..32m): fine 1m step, full wakes, foam overlay, underside face, C0 border continuity.
 *     Ring 1 (32..80m): 2m step, wave crests, top face, C0 border continuity.
 *     Ring 2 (80..renderDistance): 4m step, fast Gerstner evaluation, smooth horizon fog taper.
 * - Uses authentic animated Minecraft water texture from the block texture atlas.
 * - Tints all vertices with the local biome water color.
 * - Troughs sit at sea level ensuring flat vanilla water never cuts through.
 * - Uses standard RenderType.translucent() for 100% Sodium/Iris/Veil compatibility.
 */
public class OceanRenderer {

    /** The ocean grid uses stored terrain water; dry hulls are clipped only after wave sampling. */
    static boolean hasSourceWaterColumn(LevelReader level, BlockPos pos) {
        int chunkX = pos.getX() >> 4, chunkZ = pos.getZ() >> 4;
        if (!level.hasChunk(chunkX, chunkZ)) return false;
        var chunk = level.getChunkForCollisions(chunkX, chunkZ);
        return chunk != null && chunk.getFluidState(pos).is(FluidTags.WATER);
    }

    /** Reuse a chunk while walking its row. Tag membership is constant for a fluid
     * during a draw, but must be queried again after a resource or tag reload. */
    static final class WaterColumns {
        private int cx = Integer.MIN_VALUE, cz;
        private net.minecraft.world.level.BlockGetter chunk;
        private net.minecraft.world.level.material.Fluid last;
        private boolean water;

        boolean read(LevelReader level, BlockPos pos) {
            int x = pos.getX() >> 4, z = pos.getZ() >> 4;
            if (cx != x || cz != z) {
                cx = x;
                cz = z;
                chunk = level.hasChunk(x, z) ? level.getChunkForCollisions(x, z) : null;
            }
            if (chunk == null) return false;
            var fluid = chunk.getFluidState(pos);
            if (last != fluid.getType()) {
                last = fluid.getType();
                water = fluid.is(FluidTags.WATER);
            }
            return water;
        }
    }

    // Ring 0 (Near LOD): runtime-configurable radius up to 48m, step 1m -> max 97x97 vertices
    private static final int MAX_RADIUS_0 = 48;
    private static final int STEP_0 = 1;
    private static final int MIN_PARALLEL_NEAR_SAMPLES = 512;
    private static final int TOTAL_VERT_0_MAX = (MAX_RADIUS_0 * 2 + 1) * (MAX_RADIUS_0 * 2 + 1); // (2*48+1)^2 = 9409

    // Ring 1 (Mid LOD): runtime-configurable radius up to 128m, step 4m -> max 64 steps, 65x65 vertices
    private static final int MAX_RADIUS_1 = 128;
    private static final int STEP_1 = 4;
    private static final int TOTAL_VERT_1_MAX = ((MAX_RADIUS_1 * 2) / STEP_1 + 1) * ((MAX_RADIUS_1 * 2) / STEP_1 + 1); // 65 * 65 = 4225

    // Ring 2 (Far LOD): max radius up to 512m, step 16m -> max 64 steps, 65x65 vertices
    private static final int MAX_STEPS_2 = 64;
    private static final int COUNT_2_1D = MAX_STEPS_2 + 1;      // 65
    private static final int TOTAL_VERT_2 = COUNT_2_1D * COUNT_2_1D; // 4225

    private static final float WATER_ALPHA = OceanMeshMath.WATER_MAX_OPACITY;
    private static final double FOAM_UV_SCALE = 0.05; // matches Physics Mod: world * 0.05 * textureScale
    private static final double WHITECAPS_UV_SCALE = 0.25; // small tight foam pattern for whitecaps
    private static final float FOAM_Y_OFFSET = 0.018f; // lifts base foam overlay above the water quad

    // Pre-allocated flat buffers for Ring 0
    private static final float[] vertY0 = new float[TOTAL_VERT_0_MAX];
    private static final float[] foamVal0 = new float[TOTAL_VERT_0_MAX];
    private static final float[] stormFoam0 = new float[TOTAL_VERT_0_MAX];
    private static final float[] whitecapVal0 = new float[TOTAL_VERT_0_MAX];
    private static final float[] factorVal0 = new float[TOTAL_VERT_0_MAX];
    private static final int[] vertLight0 = new int[TOTAL_VERT_0_MAX];
    private static final float[] vertR0 = new float[TOTAL_VERT_0_MAX];
    private static final float[] vertG0 = new float[TOTAL_VERT_0_MAX];
    private static final float[] vertB0 = new float[TOTAL_VERT_0_MAX];
    private static final float[] vertA0 = new float[TOTAL_VERT_0_MAX];
    private static final boolean[] isWaterCol0 = new boolean[TOTAL_VERT_0_MAX];

    // Pre-allocated flat buffers for Ring 1
    private static final float[] vertY1 = new float[TOTAL_VERT_1_MAX];
    private static final float[] foamVal1 = new float[TOTAL_VERT_1_MAX];
    private static final float[] stormFoam1 = new float[TOTAL_VERT_1_MAX];
    private static final float[] whitecapVal1 = new float[TOTAL_VERT_1_MAX];
    private static final float[] factorVal1 = new float[TOTAL_VERT_1_MAX];
    private static final int[] vertLight1 = new int[TOTAL_VERT_1_MAX];
    private static final float[] vertR1 = new float[TOTAL_VERT_1_MAX];
    private static final float[] vertG1 = new float[TOTAL_VERT_1_MAX];
    private static final float[] vertB1 = new float[TOTAL_VERT_1_MAX];
    private static final float[] vertA1 = new float[TOTAL_VERT_1_MAX];
    private static final boolean[] isWaterCol1 = new boolean[TOTAL_VERT_1_MAX];
    private static HullInteriorQuery.RenderHulls renderHulls;
    private static final HullSurfaceMask HULL_MASK = new HullSurfaceMask();
    private static final OceanVisibility VISIBILITY = new OceanVisibility();
    private static final OceanTileVisibility VISIBLE_TILES = new OceanTileVisibility();
    private static final HullClippedQuadConsumer CLIPPED_WATER = new HullClippedQuadConsumer(true);
    private static final HullClippedQuadConsumer CLIPPED_FOAM = new HullClippedQuadConsumer(false);
    private static final HullClippedQuadConsumer CLIPPED_WHITECAPS = new HullClippedQuadConsumer(false);
    private static final ShaderFoamConsumer SHADER_FOAM = new ShaderFoamConsumer();
    private static final ShaderFoamConsumer SHADER_WHITECAPS = new ShaderFoamConsumer();
    private static final ShaderWaterFoamConsumer SHADER_WATER_FOAM = new ShaderWaterFoamConsumer();
    private static boolean integratedFoam;
    private static boolean nativeFoam;

    // Native foam carries the crest and aeration masks in the otherwise white RG channels.
    // Shader packs keep the original RGB and receive the combined density in alpha.
    private static float foamRed(double x, double z) {
        return nativeFoam ? 1f - OceanTrails.FIELD.foam((int)x,(int)z) : 1f;
    }
    private static boolean aerated(double x, double z, double step) {
        if (!nativeFoam) return false;
        var field = OceanTrails.FIELD;
        return field.wash((int)x,(int)z)>0 || field.wash((int)(x+step),(int)z)>0
                || field.wash((int)x,(int)(z+step))>0 || field.wash((int)(x+step),(int)(z+step))>0;
    }

    private static float foamGreen(double x, double z) {
        return nativeFoam ? 1f - OceanTrails.FIELD.wash((int)x,(int)z) : 1f;
    }

    private static final FoamSurfaceNormals FOAM_NORMALS0 = new FoamSurfaceNormals(TOTAL_VERT_0_MAX);
    private static final FoamSurfaceNormals FOAM_NORMALS1 = new FoamSurfaceNormals(TOTAL_VERT_1_MAX);
    private static final FoamSurfaceNormals FOAM_NORMALS2 = new FoamSurfaceNormals(TOTAL_VERT_2);
    private static boolean shaderOceanPending, shaderFoamPending, shaderWhitecapsPending;
    /** True from the moment the sea is meshed until a shader pack draws it: the surf is drawn right after. */
    static boolean oceanBatchOpen() { return shaderOceanPending; }
    private static boolean orientContactForCulling;
    private static final RenderedOceanSurface DISPLAYED_SURFACE = new RenderedOceanSurface();
    private static ClientLevel displayedSurfaceLevel;

    static double displayedSurfaceHeight(ClientLevel level, double x, double z) {
        return displayedSurfaceLevel == level ? DISPLAYED_SURFACE.heightAt(x, z) : Double.NaN;
    }
    static double displayedSurfaceLocalHeight(ClientLevel level, double[] pose, double x, double y, double z, double[] world) {
        return displayedSurfaceLevel == level ? DISPLAYED_SURFACE.localHeightAt(pose, x, y, z, world) : Double.NaN;
    }
    static java.util.Map<com.toin.piratesableseas.hull.HullCrestMask.Rim, HullWaveContact.Contact> rimContacts(ClientLevel level, Object ship) {
        return displayedSurfaceLevel == level ? DISPLAYED_SURFACE.contact.contacts(ship) : java.util.Map.of();
    }

    static boolean isSubmergedHull(ClientLevel level, Object ship) {
        return displayedSurfaceLevel == level && DISPLAYED_SURFACE.contact.submerged().contains(ship);
    }

    // Pre-allocated flat buffers for Ring 2
    private static final float[] vertY2 = new float[TOTAL_VERT_2];
    private static final float[] foamVal2 = new float[TOTAL_VERT_2];
    private static final float[] stormFoam2 = new float[TOTAL_VERT_2];
    private static final float[] whitecapVal2 = new float[TOTAL_VERT_2];
    private static final float[] factorVal2 = new float[TOTAL_VERT_2];
    private static final int[] vertLight2 = new int[TOTAL_VERT_2];
    private static final float[] vertR2 = new float[TOTAL_VERT_2];
    private static final float[] vertG2 = new float[TOTAL_VERT_2];
    private static final float[] vertB2 = new float[TOTAL_VERT_2];
    private static final float[] vertA2 = new float[TOTAL_VERT_2];

    private static final OceanSeam NEAR_SEAM = new OceanSeam(vertY0, foamVal0, stormFoam0, whitecapVal0, vertA0, vertLight0, vertR0, vertG0, vertB0);
    private static final OceanSeam MID_SEAM = new OceanSeam(vertY1, foamVal1, stormFoam1, whitecapVal1, vertA1, vertLight1, vertR1, vertG1, vertB1);
    private static final OceanSeam FAR_SEAM = new OceanSeam(vertY2, foamVal2, stormFoam2, whitecapVal2, vertA2, vertLight2, vertR2, vertG2, vertB2);

    private static final OuterMeshPrepass FAR_PREPASS = new OuterMeshPrepass(TOTAL_VERT_2);
    private static final OuterMeshPrepass MID_PREPASS = new OuterMeshPrepass(TOTAL_VERT_1_MAX);
    private static java.util.concurrent.CompletableFuture<Void> outerWork;
    private static GerstnerOcean.MeshSpectrum outerSpectrum;
    private static double outerTime;

    /** Waves of a coarse ring, worked out ahead of time for the vertices that needed them last. */
    private static final class OuterMeshPrepass {
        private final boolean[] mask;
        private final float[] heights;
        private final float[] crest;
        private final GerstnerOcean.MeshSample scratch = new GerstnerOcean.MeshSample();
        private int x, z, width, step;
        private boolean active;

        OuterMeshPrepass(int capacity) {
            mask = new boolean[capacity];
            heights = new float[capacity];
            crest = new float[capacity];
        }

        void fill(GerstnerOcean.MeshSpectrum spectrum, double time, int lodOctaves, int foamOctaves) {
            if (!active) return;
            for (int row = 0; row < width; row++) {
                double wx = x + row * step;
                for (int column = 0; column < width; column++) {
                    int index = row * width + column;
                    if (!mask[index]) continue;
                    spectrum.sampleOuter(wx, z + column * step, time, lodOctaves, foamOctaves, scratch);
                    heights[index] = scratch.height();
                    crest[index] = scratch.crestFoam();
                }
            }
        }

        boolean covers(int minX, int minZ, int count, int stride) {
            return active && minX == x && minZ == z && count == width && stride == step;
        }

        boolean read(int index, GerstnerOcean.MeshSample result) {
            if (!mask[index]) return false;
            result.set(heights[index], crest[index]);
            return true;
        }

        void remember(int minX, int minZ, int count, int stride, boolean[] water, float[] factor, boolean enabled) {
            active = enabled;
            if (!enabled) return;
            for (int i = 0; i < count * count; i++) mask[i] = water[i] && !(factor[i] <= 0.0f);
            x = minX; z = minZ; width = count; step = stride;
        }
    }

    private static void finishOuterWork() {
        if (outerWork == null) return;
        try {
            outerWork.join();
        } finally {
            outerWork = null;
        }
    }

    private static final boolean[] isWaterCol2 = new boolean[TOTAL_VERT_2];

    private static final BiomeWaterColorGrid biomeColors = new BiomeWaterColorGrid(OceanRenderer::readBiomeWaterColor);
    private static final BlockPos.MutableBlockPos biomePos = new BlockPos.MutableBlockPos();
    private static ClientLevel lastFillLevel = null;
    private static double lastFillX = Double.NaN;
    private static double lastFillZ = Double.NaN;
    private static int framesSinceLastFill = 0;
    private static int lastFillRadius;
    private static BiomeManager loadedBiomes;
    private static int biomeSampleY;

    private static final BlockPos.MutableBlockPos mutPos = new BlockPos.MutableBlockPos();
    private static final FoamField FOAM_FIELD = new FoamField();
    private static final float[] colorBuffer = new float[4];
    private static final OceanFoamMath.WhitecapCells WHITECAP_CELLS = new OceanFoamMath.WhitecapCells();
    private static boolean reuseWhitecapCells;
    private static final double[] coastalSample = new double[CoastalWaveMath.SAMPLE_SIZE];
    private static final ShoreFoamStabilizer SHORE_FOAM_STABILIZER = new ShoreFoamStabilizer();
    private static final ShoreFoamStabilizer MID_SHORE_FOAM_STABILIZER = new ShoreFoamStabilizer();
    private static final ShoreFoamStabilizer FAR_SHORE_FOAM_STABILIZER = new ShoreFoamStabilizer();
    private static ClientLevel shoreFoamLevel;
    private static final double[] restCoordinates = new double[2];
    private static final GerstnerOcean.MeshSample meshSample = new GerstnerOcean.MeshSample();
    private static final double[] workerRest = new double[2];
    private static final GerstnerOcean.MeshSample workerSample = new GerstnerOcean.MeshSample();
    private static final float[] nearFactors = new float[TOTAL_VERT_0_MAX];
    private static final float[] nearShore = new float[TOTAL_VERT_0_MAX];
    private static final float[] nearHeight = new float[TOTAL_VERT_0_MAX];
    private static final float[] nearCrest = new float[TOTAL_VERT_0_MAX];
    private static final int[] nearRowTotals = new int[MAX_RADIUS_0 * 2 + 1];
    private static final NearWavePrepass NEAR_PREPASS = new NearWavePrepass(TOTAL_VERT_0_MAX);
    private static double lastSampleTick = Double.NaN;
    private static TextureAtlasSprite cachedWaterSprite = null;

    /**
     * Safely samples water surface lighting at world position (wx, wz).
     * Steps upward if inside solid beach/cliff terrain to sample open air light,
     * and ensures vertices never receive 0 light or full torch block-light at night.
     */
    private static float sampleWhitecap(ClientLevel level, BlockPos pos, float time, float density,
            float quantity, float concentration, float separation) {
        float intensity = reuseWhitecapCells
                ? WHITECAP_CELLS.sample(pos.getX(), pos.getZ(), time, density, quantity, concentration, separation)
                : OceanFoamMath.sampleAmbientWhitecap(pos.getX(), pos.getZ(), time, density, quantity, concentration, separation);
        return intensity != 0.0f && OceanEnvironment.isStrictOceanBiome(level, pos) ? intensity : 0.0f;
    }

    private static float sampleMeshWaveFactor(ClientLevel level, int worldX, int worldZ) {
        float factor = FOAM_FIELD.getSampledWaveFactor(worldX, worldZ);
        return Float.isNaN(factor) ? OceanEnvironment.getWaveFactor(level, worldX, worldZ) : factor;
    }

    private static final CoastalWaveField.MeshShore MESH_SHORE = new CoastalWaveField.MeshShore(MAX_RADIUS_0 * 2 + 1);

    private static float nearShoreFoam(int x, int z, long tick, float partial,
            double speed, double height) {
        float value = MESH_SHORE.sampleLowShore(x, z, coastalSample)
                ? ShoreFoamMath.sample(x, z, coastalSample[10], coastalSample[11], coastalSample[12],
                        coastalSample[5], coastalSample[6], tick + partial, speed, height)
                : 0.0f;
        return SHORE_FOAM_STABILIZER.sample(x, z, tick + (double) partial, value);
    }

    // Capture world-facing inputs on the render thread before visiting the pure spectrum in parallel.
    private static int prepareNearSamples(ClientLevel level, int minX, int minZ, int count, int waterY,
            long tick, float partial, double speed, double height) {
        int needed = 0;
        WaterColumns columns = new WaterColumns();
        for (int row = 0; row < count; row++) {
            int worldX = minX + row;
            for (int col = 0; col < count; col++) {
                int index = row * count + col;
                int worldZ = minZ + col;
                mutPos.set(worldX, waterY, worldZ);
                boolean wet = columns.read(level, mutPos);
                isWaterCol0[index] = wet;
                if (!wet) {
                    SHORE_FOAM_STABILIZER.forget(worldX, worldZ);
                    continue;
                }
                nearFactors[index] = sampleMeshWaveFactor(level, worldX, worldZ);
                nearShore[index] = nearShoreFoam(worldX, worldZ, tick, partial, speed, height);
                if (!(Math.max(nearFactors[index], nearShore[index]) <= 0.0f)) needed++;
            }
            nearRowTotals[row] = needed;
        }
        return needed;
    }

    static void prepareFrame(net.neoforged.neoforge.client.event.RenderFrameEvent.Pre event) {
        WaterRenderVisibility.beginFrame();
    }

    private static boolean computeNearSamples(int minX, int minZ, int count, int needed, int octaves, double time) {
        if (needed < MIN_PARALLEL_NEAR_SAMPLES) return false;
        if (NEAR_PREPASS.copyIfReady(minX, minZ, count, time, octaves,
                isWaterCol0, nearFactors, nearShore, nearHeight, nearCrest)) return true;
        var spectrum = new GerstnerOcean.MeshSpectrum();
        if (!spectrum.isCurrent(octaves)) return false;
        int rows = 1;
        while (nearRowTotals[rows - 1] < needed / 2) rows++;
        int split = rows;
        OceanSamplingWorker.runPair(
                () -> computeNearRows(minX, minZ, count, time, spectrum, 0, split, restCoordinates, meshSample),
                () -> computeNearRows(minX, minZ, count, time, spectrum, split, count, workerRest, workerSample));
        return spectrum.isCurrent(octaves);
    }

    private static void computeNearRows(int minX, int minZ, int count, double time, GerstnerOcean.MeshSpectrum spectrum,
            int first, int end, double[] rest, GerstnerOcean.MeshSample output) {
        for (int i = first; i < end; i++) {
            int x = minX + i;
            for (int j = 0; j < count; j++) {
                int index = i * count + j;
                if (!isWaterCol0[index] || Math.max(nearFactors[index], nearShore[index]) <= 0.0f) continue;
                spectrum.sample(x, minZ + j, time, rest, output);
                nearHeight[index] = output.height();
                nearCrest[index] = output.crestFoam();
            }
        }
    }

    // Border light and colour use the original heights, before seam interpolation.
    // Interior attributes do not change the sealed geometry read by hull contact.
    private record NearMaterials(ClientLevel level, int minX, int minZ, int count, double sea, double base,
            double camX, double camY, double camZ, double time, boolean textured, boolean caps,
            float density, float quantity, float concentration, float separation) {
        void border() {
            int last = count - 1;
            for (int i = 0; i < count; i++) {
                shade(i, 0);
                shade(i, last);
            }
            for (int j = 1; j < last; j++) {
                shade(0, j);
                shade(last, j);
            }
        }

        void interior() {
            for (int i = 1; i < count - 1; i++)
                for (int j = 1; j < count - 1; j++) shade(i, j);
        }

        // Both seams need the original samples. Other material attributes are
        // independent of geometry and can run while contact is being built.
        void shadeMid(int x0, int z0, int width, boolean seams) {
            int center = width / 2;
            int inner = (count - 1) / (2 * STEP_1);
            for (int i = 0; i < width; i++) for (int j = 0; j < width; j++) {
                int distance = Math.max(Math.abs(i - center), Math.abs(j - center));
                if ((distance == center || distance == inner) != seams) continue;
                int idx = i * width + j;
                int x = x0 + i * STEP_1, z = z0 + j * STEP_1;
                float y = vertY1[idx];
                whitecapVal1[idx] = caps && isWaterCol1[idx]
                        ? sampleWhitecap(level, mutPos.set(x, (int) (sea - 1), z), (float) time,
                                density, quantity, concentration, separation) : 0;
                if (!turn(idx)) continue;
                MID_SEAM.setColor(idx, sampleWaterColor(x, z));
                vertLight1[idx] = sampleWaterLight(level, x, z, y, (int) sea);
            }
        }

        private void shade(int i, int j) {
            int idx = i * count + j;
            int x = minX + i, z = minZ + j;
            float y = vertY0[idx];
            whitecapVal0[idx] = caps && isWaterCol0[idx]
                    ? sampleWhitecap(level, mutPos.set(x, (int) (sea - 1), z), (float) time,
                            density, quantity, concentration, separation) : 0;
            if (textured && !turn(idx)) return;
            int rgb = sampleWaterColor(x, z);
            float r = ((rgb >> 16) & 255) / 255.0f;
            float g = ((rgb >> 8) & 255) / 255.0f;
            float b = (rgb & 255) / 255.0f;
            vertLight0[idx] = sampleWaterLight(level, x, z, y, (int) sea);
            float alpha = OceanMeshMath.computeFresnelAlpha(x, z, y, camX, camY, camZ);
            if (!textured && factorVal0[idx] > 0) {
                computeFoamVertexColor(r, g, b, foamVal0[idx], stormFoam0[idx], x, z, y - (float) base, time, colorBuffer);
                r = colorBuffer[0];
                g = colorBuffer[1];
                b = colorBuffer[2];
                if (colorBuffer[3] >= 0.99f) alpha = 1;
            }
            vertR0[idx] = r;
            vertG0[idx] = g;
            vertB0[idx] = b;
            vertA0[idx] = alpha;
        }
    }

    /** Light and colour hardly change, so each vertex looks them up on one key out of four. */
    private static boolean turn(int index) { return freshAttributes || ((index ^ index >> 7) & 3) == attributeTurn; }
    private static boolean freshAttributes = true;
    private static int attributeTurn;

    private static int sampleWaterLight(ClientLevel level, double wx, double wz, float surfaceY, int seaLevel) {
        int targetY = Math.max((int) Math.ceil(surfaceY + 0.25f), seaLevel);
        mutPos.set(wx, targetY, wz);
        var state = level.getBlockState(mutPos);
        int maxSteps = 6;
        while (maxSteps-- > 0 && targetY < seaLevel + 16 && state.canOcclude()) {
            targetY++;
            mutPos.set(wx, targetY, wz);
            state = level.getBlockState(mutPos);
        }
        int light = LevelRenderer.getLightColor(level, state, mutPos);
        if (light == 0) {
            mutPos.set(wx, seaLevel, wz);
            light = LevelRenderer.getLightColor(level, mutPos);
            if (light == 0) {
                // Natural sky light fallback (sky=15, block=0).
                // Do NOT use 0x00F000F0 here: that has blockLight=15 which makes water glow like torches at night!
                light = 0x00F00000;
            }
        }
        return com.toin.piratesableseas.client.giants.SeaMoods.light(light);
    }

    /**
     * Bilinearly interpolates the 4 nearest biome color grid cells for world coordinate (wx, wz).
     * Zero allocations. Returns packed RGB int (0xRRGGBB).
     */
    static int sampleWaterColor(float wx, float wz) {
        return com.toin.piratesableseas.client.giants.SeaMoods.water(biomeColors.sample(wx, wz));
    }

    private static int readBiomeWaterColor(int x, int z) {
        biomePos.set(x, biomeSampleY, z);
        var biomeHolder = loadedBiomes.getBiome(biomePos);
        return biomeHolder == null ? BiomeWaterColorGrid.MISSING : biomeHolder.value().getWaterColor();
    }

    private static boolean lateFoamPending;

    private static void flushFoam(MultiBufferSource.BufferSource buffers) {
        if (shaderFoamPending) buffers.endBatch(OceanFoamRenderType.shaderFoam());
        if (shaderWhitecapsPending) buffers.endBatch(OceanFoamRenderType.shaderWhitecaps());
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (IrisCompat.isShadowPass()) return;
        // Photon replaces the entity foam during water composition. Reuse the clipped
        // batch after its final pass, before the hand clears the world depth.
        if (lateFoamPending && event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            lateFoamPending = false;
            var stack = com.mojang.blaze3d.systems.RenderSystem.getModelViewStack();
            stack.pushMatrix().set(event.getModelViewMatrix());
            com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
            try {
                if (nativeFoam) {
                    OceanFoamRenderType.composite(shaderFoamPending, shaderWhitecapsPending);
                } else flushFoam(OceanFoamRenderType.shaderBuffers());
            } finally {
                stack.popMatrix();
                com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
            }
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        try {
            renderOcean(event);
        } catch (RuntimeException broken) {
            KEYS.forget();
            throw broken;
        }
    }

    /** Which part of the sea the three meshes cover, and what they carry. A change starts over. */
    private record Rings(int snapX, int snapZ, int radius0, int radius1, int r2, boolean caps, boolean textured, boolean pack) {}

    /**
     * The sea is read a moment ahead, a few times per second, and each frame blends the last two readings. Between two ticks
     * the difference from the exact wave stays under a millimetre, and nothing here takes part in the physics.
     */
    private static final Keys KEYS = new Keys();
    private static final class Keys {
        private float[][] from = arrays(), to = arrays();
        private double begin = Double.NaN, end = Double.NaN;
        private Rings rings;
        private ClientLevel level;

        private static float[][] arrays() {
            var all = new float[12][];
            for (int i = 0; i < 4; i++) {
                all[i] = new float[TOTAL_VERT_0_MAX];
                all[4 + i] = new float[TOTAL_VERT_1_MAX];
                all[8 + i] = new float[TOTAL_VERT_2];
            }
            return all;
        }
        private static final float[][] SHOWN = {vertY0, foamVal0, stormFoam0, whitecapVal0, vertY1, foamVal1, stormFoam1, whitecapVal1,
                vertY2, foamVal2, stormFoam2, whitecapVal2};

        void forget() { rings = null; level = null; }

        void show(ClientLevel world, Rings now, double tick, double camX, double camY, double camZ) {
            int count0 = now.radius0 * 2 / STEP_0 + 1, count1 = now.radius1 * 2 / STEP_1 + 1;
            int count2 = Math.min(MAX_STEPS_2, now.r2 * 2 / 16) + 1;
            int[] sizes = {count0 * count0, now.r2 > now.radius0 ? count1 * count1 : 0, now.r2 > now.radius1 ? count2 * count2 : 0};
            double period = Quality.now().seaTicks();
            boolean same = world == level && now.equals(rings);
            if (!same || tick < begin - 1e-6 || tick > end + period) {
                // Nothing to blend with. One exact reading, and the next frame starts to look ahead.
                freshAttributes = !same;
                sampleSea(world, now, tick, tick + period, camX, camY, camZ);
                keep(to, sizes);
                begin = end = tick;
                rings = now;
                level = world;
            } else if (tick > end) {
                var spare = from;
                from = to;
                to = spare;
                begin = end;
                end = begin + period;
                freshAttributes = false;
                attributeTurn = attributeTurn + 1 & 3;
                sampleSea(world, now, end, end + period, camX, camY, camZ);
                keep(to, sizes);
            }
            float part = end > begin ? (float) Math.clamp((tick - begin) / (end - begin), 0, 1) : 1;
            for (int i = 0; i < 12; i++) blend(from[i], to[i], SHOWN[i], sizes[i / 4], part);
            // How much shows through depends on where the eye is, so this follows every frame.
            if (sizes[2] > 0) fresnel(vertA2, vertY2, count2, now.snapX - (count2 - 1) / 2 * 16, now.snapZ - (count2 - 1) / 2 * 16, 16, camX, camY, camZ);
            if (sizes[1] > 0) {
                fresnel(vertA1, vertY1, count1, now.snapX - now.radius1, now.snapZ - now.radius1, STEP_1, camX, camY, camZ);
                if (sizes[2] > 0) MID_SEAM.sealAlpha(count1, FAR_SEAM, count2);
            }
            if (now.textured) {
                fresnel(vertA0, vertY0, count0, now.snapX - now.radius0, now.snapZ - now.radius0, STEP_0, camX, camY, camZ);
                if (sizes[1] > 0) NEAR_SEAM.sealAlpha(count0, MID_SEAM, count1);
            }
        }
        private static void keep(float[][] key, int[] sizes) {
            for (int i = 0; i < 12; i++) System.arraycopy(SHOWN[i], 0, key[i], 0, sizes[i / 4]);
        }
        private static void blend(float[] from, float[] to, float[] out, int size, float part) {
            if (part >= 1) { System.arraycopy(to, 0, out, 0, size); return; }
            for (int i = 0; i < size; i++) out[i] = from[i] + (to[i] - from[i]) * part;
        }
        private static void fresnel(float[] alpha, float[] height, int count, int minX, int minZ, int step, double camX, double camY, double camZ) {
            for (int i = 0, index = 0; i < count; i++) for (int j = 0; j < count; j++, index++)
                alpha[index] = OceanMeshMath.computeFresnelAlpha(minX + i * step, minZ + j * step, height[index], camX, camY, camZ);
        }
    }

    /**
     * Fills the three meshes with the sea of one moment.
     * @param next the moment that comes after this one, for the workers to start on
     */
    private static void sampleSea(ClientLevel level, Rings rings, double tick, double next, double camX, double camY, double camZ) {
        int snapX = rings.snapX, snapZ = rings.snapZ, radius0 = rings.radius0, radius1 = rings.radius1, r2 = rings.r2;
        boolean caps = rings.caps, texturedFoam = rings.textured, shaderPack = rings.pack;
        long gameTime = (long) Math.floor(tick);
        float partialTick = (float) (tick - gameTime);
        double seaLevel = GerstnerOcean.getSeaLevel();
        int steps0 = radius0 * 2 / STEP_0, count0 = steps0 + 1;
        int steps1 = radius1 * 2 / STEP_1, count1 = steps1 + 1;
        int step2 = 16, steps2 = Math.min(MAX_STEPS_2, r2 * 2 / step2), count2 = steps2 + 1;

        double dt = (tick - lastSampleTick) / GerstnerOcean.TICKS_PER_SECOND;
        if (!(dt >= 0.001 && dt <= 0.2)) dt = 0.05;
        lastSampleTick = tick;
        FOAM_FIELD.update(level, camX, camZ, dt, gameTime);

        int colorRadius = r2 > radius0 ? Math.max(radius1, r2) : radius0;
        double dFillX = camX - lastFillX;
        double dFillZ = camZ - lastFillZ;
        boolean moved = lastFillLevel != level || Double.isNaN(lastFillX) || dFillX * dFillX + dFillZ * dFillZ >= 16.0;
        framesSinceLastFill++;
        if (moved || colorRadius > lastFillRadius || framesSinceLastFill >= 10) {
            if (lastFillLevel != level) {
                lastFillLevel = level;
                // Keep vanilla biome selection, including cross-chunk lookups, but
                // distinguish missing data from the client's plains fallback.
                loadedBiomes = level.getBiomeManager().withDifferentSource((qx, qy, qz) -> {
                    var chunk = level.getChunkSource().getChunkNow(QuartPos.toSection(qx), QuartPos.toSection(qz));
                    return chunk == null ? null : chunk.getNoiseBiome(qx, qy, qz);
                });
            }
            lastFillX = camX;
            lastFillZ = camZ;
            lastFillRadius = colorRadius;
            biomeSampleY = (int) (seaLevel - 1);
            framesSinceLastFill = 0;
            biomeColors.refresh(snapX, snapZ, colorRadius);
        }

        int totalOctaves = GerstnerOcean.getActiveOctaveCount();
        int farOctaves = Math.max(1, Math.min(totalOctaves, SableSeasConfig.Resolved.farOctaves()));
        int midOctaves = Math.max(farOctaves, (totalOctaves + farOctaves) / 2);

        double weather = GerstnerOcean.getWeatherIntensity();
        double timeSec = tick / GerstnerOcean.TICKS_PER_SECOND;
        double coastalTick = tick;
        double baseWaterLevel = GerstnerOcean.getRestSurfaceHeight() + 0.015;
        OceanConfig cfg = RegionalSea.config(camX, camZ);
        double heightMultiplier = cfg.heightScale() * weather;
        double stormThreshold = StormFoamMath.getTriggerThreshold();
        float whitecapsDensity = (float) ((float) FoamSettings.get().density() * SableSeasConfig.Resolved.whitecapsDensity());
        float whitecapsQuantity = (float) SableSeasConfig.Resolved.whitecapsQuantity();
        float whitecapsConcentration = (float) SableSeasConfig.Resolved.whitecapsConcentration();
        float whitecapsSeparation = (float) SableSeasConfig.Resolved.whitecapsSeparation();
        reuseWhitecapCells = !shaderPack && caps
                && WHITECAP_CELLS.prepare(snapX, snapZ, colorRadius, (float) timeSec, whitecapsDensity,
                        whitecapsQuantity, whitecapsConcentration, whitecapsSeparation);

        /* =====================================================================
         * PASS 1: Sample Ring 2 (Far LOD, radius1..r2, 16m step)
         * ===================================================================== */
        int minX2 = snapX - (steps2 / 2) * step2;
        WaterColumns columns = new WaterColumns();
        int minZ2 = snapZ - (steps2 / 2) * step2;
        int minX1 = snapX - radius1, minZ1 = snapZ - radius1;
        finishOuterWork();
        boolean ahead = outerSpectrum != null && outerTime == timeSec && outerSpectrum.isCurrent(totalOctaves);
        boolean farAhead = ahead && FAR_PREPASS.covers(minX2, minZ2, count2, step2);
        boolean midAhead = ahead && MID_PREPASS.covers(minX1, minZ1, count1, STEP_1);

        if (r2 > radius1) {
            double fogFadeStart = Math.max(radius1, r2 - 32.0);

            for (int i = 0; i <= steps2; i++) {
                double wx = minX2 + i * step2;
                for (int j = 0; j <= steps2; j++) {
                    int idx = i * count2 + j;
                    double wz = minZ2 + j * step2;
                    boolean look = turn(idx);
                    if (look) FAR_SEAM.setColor(idx, sampleWaterColor((float) wx, (float) wz));

                    mutPos.set(wx, (int) (seaLevel - 1), wz);
                    boolean water = columns.read(level, mutPos);
                    isWaterCol2[idx] = water;

                    if (!water) {
                        FAR_SHORE_FOAM_STABILIZER.forget((int) wx >> 4, (int) wz >> 4);
                        vertY2[idx] = (float) baseWaterLevel;
                        factorVal2[idx] = 0.0f;
                        foamVal2[idx] = 0.0f;
                        stormFoam2[idx] = 0.0f;
                        whitecapVal2[idx] = 0.0f;
                        if (look) vertLight2[idx] = sampleWaterLight(level, wx, wz, (float) baseWaterLevel, (int) seaLevel);
                        continue;
                    }

                    whitecapVal2[idx] = !caps ? 0.0f : sampleWhitecap(level, mutPos, (float) timeSec,
                            whitecapsDensity, whitecapsQuantity, whitecapsConcentration, whitecapsSeparation);

                    float factor = sampleMeshWaveFactor(level, (int) wx, (int) wz);
                    float shoreFoam = CoastalWaveField.sampleLowShore(level, wx, wz, coastalTick, coastalSample)
                            ? ShoreFoamMath.sample(wx, wz, coastalSample[10], coastalSample[11], coastalSample[12],
                                    coastalSample[5], coastalSample[6], gameTime + partialTick, cfg.speedScale(), heightMultiplier)
                            : 0.0f;
                    shoreFoam = FAR_SHORE_FOAM_STABILIZER.sample((int) wx >> 4, (int) wz >> 4, gameTime + (double) partialTick, shoreFoam);
                    factorVal2[idx] = Math.max(factor, shoreFoam);

                    if (factorVal2[idx] <= 0.0f) {
                        vertY2[idx] = (float) baseWaterLevel;
                        foamVal2[idx] = 0.0f;
                        stormFoam2[idx] = 0.0f;
                        if (look) vertLight2[idx] = sampleWaterLight(level, wx, wz, (float) baseWaterLevel, (int) seaLevel);
                        continue;
                    }

                    // Smooth horizon fog taper over the last 32 meters of render distance
                    double dist = Math.hypot(wx - camX, wz - camZ);
                    double fogFade;
                    if (dist >= r2) {
                        fogFade = 0.0;
                    } else if (dist > fogFadeStart) {
                        double t = (dist - fogFadeStart) / (r2 - fogFadeStart);
                        fogFade = 1.0 - (t * t * (3.0 - 2.0 * t)); // smoothstep fade into fog
                    } else {
                        fogFade = 1.0;
                    }
                    // Ships ride the giant wave as far out as they are drawn, so it only comes down at the very edge.
                    double swellFade = Math.clamp((r2 - dist) / 12.0, 0.0, 1.0);

                    if (!farAhead || !FAR_PREPASS.read(idx, meshSample)) {
                        GerstnerOcean.sampleOuterMesh(wx, wz, timeSec, farOctaves, totalOctaves, meshSample);
                    }
                    vertY2[idx] = GerstnerOcean.toVisualSurfaceHeight(meshSample.height(), factor * fogFade) + 0.015f + (float) (SeaSwell.height(level, wx, wz, coastalTick) * factor * swellFade);
                    foamVal2[idx] = Math.max(meshSample.crestFoam() * factor, shoreFoam);

                    stormFoam2[idx] = stormFoam(vertY2[idx] - baseWaterLevel, weather, timeSec, wx, wz, stormThreshold) * factor;

                    if (look) vertLight2[idx] = sampleWaterLight(level, wx, wz, vertY2[idx], (int) seaLevel);
                }
            }
        }

        /* =====================================================================
         * PASS 2: Sample Ring 1 (Mid LOD, radius0..radius1, 4m step)
         * ===================================================================== */


        if (r2 > radius0) {
            double blendWidth1 = 16.0;
            double blendStart1 = radius1 - blendWidth1;

            for (int i = 0; i <= steps1; i++) {
                double wx = minX1 + i * STEP_1;
                for (int j = 0; j <= steps1; j++) {
                    int idx = i * count1 + j;
                    double wz = minZ1 + j * STEP_1;

                    mutPos.set(wx, (int) (seaLevel - 1), wz);
                    boolean water = columns.read(level, mutPos);
                    isWaterCol1[idx] = water;

                    if (!water) {
                        MID_SHORE_FOAM_STABILIZER.forget((int) wx >> 2, (int) wz >> 2);
                        vertY1[idx] = (float) baseWaterLevel;
                        factorVal1[idx] = 0.0f;
                        foamVal1[idx] = 0.0f;
                        stormFoam1[idx] = 0.0f;
                        whitecapVal1[idx] = 0.0f;
                        continue;
                    }


                    float factor = sampleMeshWaveFactor(level, (int) wx, (int) wz);
                    float shoreFoam = CoastalWaveField.sampleLowShore(level, wx, wz, coastalTick, coastalSample)
                            ? ShoreFoamMath.sample(wx, wz, coastalSample[10], coastalSample[11], coastalSample[12],
                                    coastalSample[5], coastalSample[6], gameTime + partialTick, cfg.speedScale(), heightMultiplier)
                            : 0.0f;
                    shoreFoam = MID_SHORE_FOAM_STABILIZER.sample((int) wx >> 2, (int) wz >> 2, gameTime + (double) partialTick, shoreFoam);
                    factorVal1[idx] = Math.max(factor, shoreFoam);

                    if (factorVal1[idx] <= 0.0f) {
                        vertY1[idx] = (float) baseWaterLevel;
                        foamVal1[idx] = 0.0f;
                        stormFoam1[idx] = 0.0f;
                        continue;
                    }

                    if (!midAhead || !MID_PREPASS.read(idx, meshSample)) {
                        GerstnerOcean.sampleOuterMesh(wx, wz, timeSec, midOctaves, totalOctaves, meshSample);
                    }
                    float midY = GerstnerOcean.toVisualSurfaceHeight(meshSample.height(), factor) + 0.015f + (float) SeaSwell.height(level, wx, wz, coastalTick) * factor;

                    float fieldFoam1 = Math.max(FOAM_FIELD.getFoam(wx, wz), OceanTrails.FIELD.foam((int)wx, (int)wz));
                    foamVal1[idx] = Math.max(Math.max(meshSample.crestFoam(), fieldFoam1) * factor, shoreFoam);

                    // Morph Ring 1 vertices in outer transition band directly to connect to Ring 2 faces
                    if (r2 > radius1) {
                        double cDist = Math.max(Math.abs(wx - snapX), Math.abs(wz - snapZ));
                        float faceY2 = OceanMeshMath.sampleFaceHeight(vertY2, wx, wz, minX2, minZ2, step2, steps2, count2);
                        vertY1[idx] = OceanMeshMath.morphToFace(midY, faceY2, cDist, blendStart1, blendWidth1);
                    } else {
                        vertY1[idx] = midY;
                    }

                    stormFoam1[idx] = stormFoam(vertY1[idx] - baseWaterLevel, weather, timeSec, wx, wz, stormThreshold) * factor;
                }
            }
        }

        /* =====================================================================
         * PASS 3: Sample Ring 0 (Near LOD, 0..radius0, 1m step)
         * ===================================================================== */
        int minX0 = snapX - radius0;
        int minZ0 = snapZ - radius0;

        double blendWidth0 = Math.min(16.0, Math.max(4.0, (radius0 / 8) * 4.0));
        double blendStart0 = radius0 - blendWidth0;
        boolean prepareNear = count0 * count0 >= MIN_PARALLEL_NEAR_SAMPLES;
        boolean sampledNear = false;
        MESH_SHORE.capture(level, minX0, minZ0, count0, coastalTick);
        if (prepareNear) {
            int needed = prepareNearSamples(level, minX0, minZ0, count0, (int) (seaLevel - 1),
                    gameTime, partialTick, cfg.speedScale(), heightMultiplier);
            sampledNear = computeNearSamples(minX0, minZ0, count0, needed, totalOctaves, timeSec);
        }

        for (int i = 0; i <= steps0; i++) {
            double wx = minX0 + i * STEP_0;
            for (int j = 0; j <= steps0; j++) {
                int idx = i * count0 + j;
                double wz = minZ0 + j * STEP_0;

                mutPos.set(wx, (int) (seaLevel - 1), wz);
                boolean water = prepareNear ? isWaterCol0[idx] : hasSourceWaterColumn(level, mutPos);
                isWaterCol0[idx] = water;

                if (!water) {
                    if (!prepareNear) SHORE_FOAM_STABILIZER.forget((int) wx, (int) wz);
                    vertY0[idx] = (float) baseWaterLevel;
                    foamVal0[idx] = 0.0f;
                    stormFoam0[idx] = 0.0f;
                    whitecapVal0[idx] = 0.0f;
                    factorVal0[idx] = 0.0f;
                    continue;
                }

                float factor = prepareNear ? nearFactors[idx] : sampleMeshWaveFactor(level, (int) wx, (int) wz);
                float shoreFoam = prepareNear ? nearShore[idx] : nearShoreFoam((int) wx, (int) wz, gameTime,
                        partialTick, cfg.speedScale(), heightMultiplier);
                factorVal0[idx] = Math.max(factor, shoreFoam);

                if (factorVal0[idx] <= 0.0f) {
                    vertY0[idx] = (float) baseWaterLevel;
                    foamVal0[idx] = 0.0f;
                    stormFoam0[idx] = 0.0f;
                    continue;
                }

                if (!sampledNear) GerstnerOcean.sampleNearMesh(wx, wz, timeSec, totalOctaves, restCoordinates, meshSample);
                float fieldFoam0 = Math.max(FOAM_FIELD.getFoam(wx, wz), OceanTrails.FIELD.foam((int)wx, (int)wz));
                foamVal0[idx] = Math.max(Math.max(sampledNear ? nearCrest[idx] : meshSample.crestFoam(), fieldFoam0) * factor, shoreFoam);
                float fineY = GerstnerOcean.toVisualSurfaceHeight(sampledNear ? nearHeight[idx] : meshSample.height(), factor) + 0.015f + (float) SeaSwell.height(level, wx, wz, coastalTick) * factor;

                // Morph Ring 0 vertices in border/transition zone directly to connect to Ring 1 faces
                if (r2 > radius0) {
                    double cDist = Math.max(Math.abs(wx - snapX), Math.abs(wz - snapZ));
                    float faceY1 = OceanMeshMath.sampleFaceHeight(vertY1, wx, wz, minX1, minZ1, STEP_1, steps1, count1);
                    vertY0[idx] = OceanMeshMath.morphToFace(fineY, faceY1, cDist, blendStart0, blendWidth0);
                } else {
                    vertY0[idx] = fineY;
                }

                stormFoam0[idx] = stormFoam(vertY0[idx] - baseWaterLevel, weather, timeSec, wx, wz, stormThreshold) * factor;
            }
        }

        NearMaterials materials = new NearMaterials(level, minX0, minZ0, count0, seaLevel, baseWaterLevel,
                camX, camY, camZ, timeSec, texturedFoam, caps,
                whitecapsDensity, whitecapsQuantity, whitecapsConcentration, whitecapsSeparation);
        if (r2 > radius0) {
            materials.shadeMid(minX1, minZ1, count1, true);
            if (r2 > radius1) MID_SEAM.seal(count1, FAR_SEAM, count2, true);
        }
        materials.border();
        materials.interior();
        if (r2 > radius0) materials.shadeMid(minX1, minZ1, count1, false);
        // The untextured path has already baked foam into the near RGB values.
        if (r2 > radius0) NEAR_SEAM.seal(count0, MID_SEAM, count1, texturedFoam);

        // The workers have until the next reading to find its waves.
        double nextSec = next / GerstnerOcean.TICKS_PER_SECOND;
        NEAR_PREPASS.start(minX0, minZ0, count0, nextSec, isWaterCol0, factorVal0);
        FAR_PREPASS.remember(minX2, minZ2, count2, step2, isWaterCol2, factorVal2, r2 > radius1);
        MID_PREPASS.remember(minX1, minZ1, count1, STEP_1, isWaterCol1, factorVal1, r2 > radius0);
        var captured = new GerstnerOcean.MeshSpectrum();
        outerSpectrum = captured.isCurrent(totalOctaves) ? captured : null;
        outerTime = nextSec;
        if (outerSpectrum != null) {
            int far = farOctaves, mid = midOctaves;
            outerWork = OceanSamplingWorker.prefetch(() -> {
                FAR_PREPASS.fill(captured, nextSec, far, totalOctaves);
                MID_PREPASS.fill(captured, nextSec, mid, totalOctaves);
            });
        }
    }

    private static void renderOcean(RenderLevelStageEvent event) {
        // Draw before glass writes its depth, so the water remains visible behind windows.
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        displayedSurfaceLevel = null;
        DISPLAYED_SURFACE.clear();
        if (level == null || level.dimension() != Level.OVERWORLD) {
            return;
        }
        if (shoreFoamLevel != level) {
            SHORE_FOAM_STABILIZER.clear();
            MID_SHORE_FOAM_STABILIZER.clear();
            FAR_SHORE_FOAM_STABILIZER.clear();
            shoreFoamLevel = level;
        }

        Camera camera = event.getCamera();
        Vec3 camPos = camera.getPosition();
        double seaLevel = GerstnerOcean.getSeaLevel();

        // Only render when camera is within ocean altitude range
        if (camPos.y < seaLevel - 30.0 || camPos.y > seaLevel + 100.0) {
            return;
        }

        // Match the rendered square LODs, including the final vertices on chunk borders.
        int snapX = ((int) Math.floor(camPos.x / 16.0)) * 16;
        int snapZ = ((int) Math.floor(camPos.z / 16.0)) * 16;
        int rawRadius0 = SableSeasConfig.Resolved.nearRadius();
        int radius0 = Math.max(4, Math.min(MAX_RADIUS_0, (rawRadius0 / 4) * 4));
        int rawRadius1 = SableSeasConfig.Resolved.midRadius();
        int minR1 = ((radius0 + 16 + 15) / 16) * 16;
        int radius1 = Math.min(MAX_RADIUS_1, Math.max(minR1, (rawRadius1 / 16) * 16));
        int rawFarDist = SableSeasConfig.Resolved.farDistance();
        int effectiveFar = Math.min(rawFarDist, Math.min(mc.options.getEffectiveRenderDistance() * 16, 512));
        int r2 = Math.max(16, (effectiveFar / 16) * 16);
        int meshRadius = r2 > radius1 ? r2 : r2 > radius0 ? radius1 : radius0;
        double restY = GerstnerOcean.getRestSurfaceHeight();
        int waterY = (int) (seaLevel - 1);
        WaterRenderVisibility waterView = WaterRenderVisibility.forStage(event, level);
        if (waterView.sealedBelowSea(waterY)
                || !VISIBLE_TILES.prepare(level, waterView, snapX, snapZ, meshRadius,
                        waterY, restY - 6.0, restY + GerstnerOcean.maxVisualSwell() + 6.0 + SeaSwell.peak(level))) return;

        PoseStack poseStack = event.getPoseStack();
        Matrix4f poseMatrix = poseStack.last().pose();

        // Retrieve authentic animated water sprite from block texture atlas
        TextureAtlasSprite waterSprite = cachedWaterSprite;
        if (waterSprite == null) {
            try {
                waterSprite = mc.getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS)
                        .getSprite(ResourceLocation.withDefaultNamespace("block/water_still"));
                if (waterSprite != null && !waterSprite.contents().name().getPath().contains("missing")) {
                    cachedWaterSprite = waterSprite;
                }
            } catch (Throwable ignored) {
                waterSprite = null;
            }
        }
        if (waterSprite == null) {
            try {
                waterSprite = mc.getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                        .apply(ResourceLocation.withDefaultNamespace("block/water_still"));
                if (waterSprite != null && !waterSprite.contents().name().getPath().contains("missing")) {
                    cachedWaterSprite = waterSprite;
                }
            } catch (Throwable ignored) {
                waterSprite = null;
            }
        }

        // Failsafe: if water sprite cannot be resolved, abort to never render the entire atlas sheet
        if (waterSprite == null) {
            return;
        }

        float u0 = waterSprite.getU0();
        float u1 = waterSprite.getU1();
        float v0 = waterSprite.getV0();
        float v1 = waterSprite.getV1();

        float partialTick = mc.getTimer().getGameTimeDeltaPartialTick(false);
        GerstnerOcean.setCurrentPartialTick(partialTick);
        long gameTime = level.getGameTime();

        // Shared 16-block grid snap center to eliminate mesh jitter and swimming during camera motion
        double camX = camPos.x;
        double camY = camPos.y;
        double camZ = camPos.z;

        int steps0 = (radius0 * 2) / STEP_0;
        int count0 = steps0 + 1;

        int steps1 = (radius1 * 2) / STEP_1;
        int count1 = steps1 + 1;

        int step2 = 16;
        int steps2 = Math.min(MAX_STEPS_2, (r2 * 2) / step2);
        int count2 = steps2 + 1;

        double timeSec = (gameTime + partialTick) / GerstnerOcean.TICKS_PER_SECOND;
        double baseWaterLevel = GerstnerOcean.getRestSurfaceHeight() + 0.015;

        OceanConfig cfg = RegionalSea.config(camX,camZ);
        double stormSurgeSpeed = 1.50 + 0.05 * cfg.windSpeed();
        double stormDriftX = cfg.windDirX() * (timeSec * stormSurgeSpeed);
        double stormDriftZ = cfg.windDirZ() * (timeSec * stormSurgeSpeed);

        boolean shaderPack = IrisCompat.isShaderPackActive(gameTime);
        orientContactForCulling = false;
        if (!shaderPack) OceanFoamRenderType.releaseShaderResources();
        // Iris's global fully-buffered source defers endBatch(RenderType). Keep
        // ocean/foam ordered here so water cannot be blended over the foam later.
        MultiBufferSource.BufferSource bufferSource = shaderPack
                ? OceanFoamRenderType.shaderBuffers() : OceanFoamRenderType.oceanBuffers();
        RenderType waterType = shaderPack ? RenderType.translucent() : OceanWaterRenderType.get();
        VertexConsumer consumer = bufferSource.getBuffer(waterType);
        integratedFoam = shaderPack && SdvFoam.active();
        nativeFoam = !shaderPack || (!integratedFoam && OceanFoamRenderType.isReady());
        if (integratedFoam) consumer = SHADER_WATER_FOAM.bind(consumer, camX, camZ);

        // Iris shaderpack water detection
        Object irisBuilder = shaderPack ? IrisCompat.findBlockSensitiveBuilder(consumer) : null;
        int waterBlockId = (irisBuilder != null) ? IrisCompat.getWaterBlockId(gameTime) : 11102;

        // Textured foam overlay (Physics Mod foam)
        boolean texturedFoam = !nativeFoam ? OceanFoamRenderType.prepareShaderTexture() : OceanFoamRenderType.isReady();
        RenderType foamType = !nativeFoam ? OceanFoamRenderType.shaderFoam() : OceanFoamRenderType.get();
        RenderType whitecapsType = !nativeFoam ? OceanFoamRenderType.shaderWhitecaps() : OceanFoamRenderType.getWhitecaps();
        var overlays = nativeFoam ? OceanFoamRenderType.oceanBuffers() : bufferSource;
        VertexConsumer foamConsumer = texturedFoam ? overlays.getBuffer(foamType) : null;
        VertexConsumer whitecapsConsumer = (texturedFoam && SableSeasConfig.Resolved.enableWhitecaps()) ? overlays.getBuffer(whitecapsType) : null;
        if (!nativeFoam && texturedFoam) {
            FoamSettings settings = FoamSettings.get();
            foamConsumer = SHADER_FOAM.bind(foamConsumer, settings, timeSec, cfg.windDirX(), cfg.windDirZ(),
                    cfg.windSpeed(), FOAM_UV_SCALE, camY, seaLevel);
            if (whitecapsConsumer != null) whitecapsConsumer = SHADER_WHITECAPS.bind(whitecapsConsumer, settings,
                    timeSec, cfg.windDirX(), cfg.windDirZ(), cfg.windSpeed(), WHITECAPS_UV_SCALE, camY, seaLevel);
        }
        int foamDist = SableSeasConfig.Resolved.foamDistance();
        int minX0 = snapX - radius0, minZ0 = snapZ - radius0;
        int minX1 = snapX - radius1, minZ1 = snapZ - radius1;
        int minX2 = snapX - (steps2 / 2) * step2, minZ2 = snapZ - (steps2 / 2) * step2;
        KEYS.show(level, new Rings(snapX, snapZ, radius0, radius1, r2, whitecapsConsumer != null, texturedFoam, shaderPack),
                gameTime + (double) partialTick, camX, camY, camZ);

        renderHulls = HullInteriorQuery.renderHulls(level, partialTick);
        if (!nativeFoam && texturedFoam) {
            FOAM_NORMALS0.update(vertY0, count0, minX0, minZ0, STEP_0);
            if (r2 > radius0) FOAM_NORMALS1.update(vertY1, count1, minX1, minZ1, STEP_1);
            if (r2 > radius1) FOAM_NORMALS2.update(vertY2, count2, minX2, minZ2, step2);
            SHADER_FOAM.surface(FOAM_NORMALS0, camX, camZ);
            SHADER_WHITECAPS.surface(FOAM_NORMALS0, camX, camZ);
        }

        DISPLAYED_SURFACE.set(0, vertY0, isWaterCol0, minX0, minZ0, STEP_0, steps0, count0);
        if (r2 > radius0) DISPLAYED_SURFACE.set(1, vertY1, isWaterCol1, minX1, minZ1, STEP_1, steps1, count1);
        if (r2 > radius1) DISPLAYED_SURFACE.set(2, vertY2, isWaterCol2, minX2, minZ2, step2, steps2, count2);
        DISPLAYED_SURFACE.contact.prepare(DISPLAYED_SURFACE, renderHulls, camX, camY, camZ,
                Math.max(r2, radius0) * Math.sqrt(2) + 20, level, gameTime, partialTick, null);
        displayedSurfaceLevel = level;
        // Runoff draws before the water surface, including while the crest is covering the deck.
        WaveImpactRenderer.render(event);
        // Choose the mesh face from the displayed contact height when the camera crosses the rim.
        boolean isCameraUnderwater;
        if (DISPLAYED_SURFACE.contact.at(camX, camZ) < 0) {
            isCameraUnderwater = OceanMeshMath.isViewBelowSurface(false, camY, DISPLAYED_SURFACE.heightAt(camX, camZ));
        } else {
            isCameraUnderwater = camera.getFluidInCamera() == FogType.WATER
                    || OceanMeshMath.isViewBelowSurface(false, camY, GerstnerOcean.getVisualSurfaceHeight(
                            (float) camX, (float) camZ, gameTime, partialTick));
        }

        VISIBILITY.prepare(shaderPack, com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix(),
                com.mojang.blaze3d.systems.RenderSystem.getModelViewMatrix(), poseMatrix);
        // Disable Iris flat face normal overwrite for smooth vertex normals
        boolean prevFaceNormalOverwrite = IrisCompat.disableFaceNormalOverwrite();

        try {
            /* =================================================================
             * PASS 4: Render Ring 0 (Near LOD, 0..radius0) Quads (Front-to-Back from Camera)
             * ================================================================= */
            int camI0 = (int) Math.floor((camX - minX0) / STEP_0);
            int camJ0 = (int) Math.floor((camZ - minZ0) / STEP_0);
            camI0 = Math.max(0, Math.min(steps0 - 1, camI0));
            camJ0 = Math.max(0, Math.min(steps0 - 1, camJ0));

            // Shell 0: quad directly containing the camera
            renderRing0Quad(camI0, camJ0, consumer, foamConsumer, whitecapsConsumer, poseMatrix, irisBuilder, waterBlockId, level, count0, minX0, minZ0, u0, u1, v0, v1, isCameraUnderwater, stormDriftX, stormDriftZ, camX, camY, camZ);

            int maxR0 = Math.max(Math.max(camI0, steps0 - 1 - camI0), Math.max(camJ0, steps0 - 1 - camJ0));
            for (int r = 1; r <= maxR0; r++) {
                int minI = camI0 - r;
                int maxI = camI0 + r;
                int minJ = camJ0 - r;
                int maxJ = camJ0 + r;

                int clampedMinI = Math.max(0, minI);
                int clampedMaxI = Math.min(steps0 - 1, maxI);

                // Top & Bottom edges
                if (minJ >= 0 && minJ < steps0) {
                    for (int i = clampedMinI; i <= clampedMaxI; i++) {
                        renderRing0Quad(i, minJ, consumer, foamConsumer, whitecapsConsumer, poseMatrix, irisBuilder, waterBlockId, level, count0, minX0, minZ0, u0, u1, v0, v1, isCameraUnderwater, stormDriftX, stormDriftZ, camX, camY, camZ);
                    }
                }
                if (maxJ >= 0 && maxJ < steps0) {
                    for (int i = clampedMinI; i <= clampedMaxI; i++) {
                        renderRing0Quad(i, maxJ, consumer, foamConsumer, whitecapsConsumer, poseMatrix, irisBuilder, waterBlockId, level, count0, minX0, minZ0, u0, u1, v0, v1, isCameraUnderwater, stormDriftX, stormDriftZ, camX, camY, camZ);
                    }
                }
                // Left & Right edges (excluding corners already rendered in Top/Bottom)
                int leftStartJ = Math.max(0, minJ + 1);
                int leftEndJ = Math.min(steps0 - 1, maxJ - 1);
                if (minI >= 0 && minI < steps0) {
                    for (int j = leftStartJ; j <= leftEndJ; j++) {
                        renderRing0Quad(minI, j, consumer, foamConsumer, whitecapsConsumer, poseMatrix, irisBuilder, waterBlockId, level, count0, minX0, minZ0, u0, u1, v0, v1, isCameraUnderwater, stormDriftX, stormDriftZ, camX, camY, camZ);
                    }
                }
                if (maxI >= 0 && maxI < steps0) {
                    for (int j = leftStartJ; j <= leftEndJ; j++) {
                        renderRing0Quad(maxI, j, consumer, foamConsumer, whitecapsConsumer, poseMatrix, irisBuilder, waterBlockId, level, count0, minX0, minZ0, u0, u1, v0, v1, isCameraUnderwater, stormDriftX, stormDriftZ, camX, camY, camZ);
                    }
                }
            }

            /* =================================================================
             * PASS 5: Render Ring 1 (Mid LOD, radius0..radius1) Quads (Front-to-Back from Camera)
             * ================================================================= */
            if (r2 > radius0) {
                if (!nativeFoam && texturedFoam) {
                    SHADER_FOAM.surface(FOAM_NORMALS1, camX, camZ);
                    SHADER_WHITECAPS.surface(FOAM_NORMALS1, camX, camZ);
                }
                int camI1 = (int) Math.floor((camX - minX1) / STEP_1);
                int camJ1 = (int) Math.floor((camZ - minZ1) / STEP_1);
                camI1 = Math.max(0, Math.min(steps1 - 1, camI1));
                camJ1 = Math.max(0, Math.min(steps1 - 1, camJ1));

                int r0InnerI0 = (radius1 - radius0) / STEP_1;
                int r0InnerI1 = (radius1 + radius0) / STEP_1;
                int r0InnerJ0 = (radius1 - radius0) / STEP_1;
                int r0InnerJ1 = (radius1 + radius0) / STEP_1;

                if (camI1 < r0InnerI0 || camI1 >= r0InnerI1 || camJ1 < r0InnerJ0 || camJ1 >= r0InnerJ1) {
                    renderRing1Quad(camI1, camJ1, consumer, foamConsumer, whitecapsConsumer, poseMatrix, irisBuilder, waterBlockId, count1, minX1, minZ1, (float) baseWaterLevel, timeSec, u0, u1, v0, v1, texturedFoam, foamDist, radius1, isCameraUnderwater, stormDriftX, stormDriftZ, camX, camY, camZ);
                }

                int maxR1 = Math.max(Math.max(camI1, steps1 - 1 - camI1), Math.max(camJ1, steps1 - 1 - camJ1));
                for (int r = 1; r <= maxR1; r++) {
                    int minI = camI1 - r;
                    int maxI = camI1 + r;
                    int minJ = camJ1 - r;
                    int maxJ = camJ1 + r;

                    int clampedMinI = Math.max(0, minI);
                    int clampedMaxI = Math.min(steps1 - 1, maxI);

                    // Top & Bottom edges
                    if (minJ >= 0 && minJ < steps1) {
                        for (int i = clampedMinI; i <= clampedMaxI; i++) {
                            if (i >= r0InnerI0 && i < r0InnerI1 && minJ >= r0InnerJ0 && minJ < r0InnerJ1) continue;
                            renderRing1Quad(i, minJ, consumer, foamConsumer, whitecapsConsumer, poseMatrix, irisBuilder, waterBlockId, count1, minX1, minZ1, (float) baseWaterLevel, timeSec, u0, u1, v0, v1, texturedFoam, foamDist, radius1, isCameraUnderwater, stormDriftX, stormDriftZ, camX, camY, camZ);
                        }
                    }
                    if (maxJ >= 0 && maxJ < steps1) {
                        for (int i = clampedMinI; i <= clampedMaxI; i++) {
                            if (i >= r0InnerI0 && i < r0InnerI1 && maxJ >= r0InnerJ0 && maxJ < r0InnerJ1) continue;
                            renderRing1Quad(i, maxJ, consumer, foamConsumer, whitecapsConsumer, poseMatrix, irisBuilder, waterBlockId, count1, minX1, minZ1, (float) baseWaterLevel, timeSec, u0, u1, v0, v1, texturedFoam, foamDist, radius1, isCameraUnderwater, stormDriftX, stormDriftZ, camX, camY, camZ);
                        }
                    }
                    // Left & Right edges (excluding corners already rendered in Top/Bottom)
                    int leftStartJ = Math.max(0, minJ + 1);
                    int leftEndJ = Math.min(steps1 - 1, maxJ - 1);
                    if (minI >= 0 && minI < steps1) {
                        for (int j = leftStartJ; j <= leftEndJ; j++) {
                            if (minI >= r0InnerI0 && minI < r0InnerI1 && j >= r0InnerJ0 && j < r0InnerJ1) continue;
                            renderRing1Quad(minI, j, consumer, foamConsumer, whitecapsConsumer, poseMatrix, irisBuilder, waterBlockId, count1, minX1, minZ1, (float) baseWaterLevel, timeSec, u0, u1, v0, v1, texturedFoam, foamDist, radius1, isCameraUnderwater, stormDriftX, stormDriftZ, camX, camY, camZ);
                        }
                    }
                    if (maxI >= 0 && maxI < steps1) {
                        for (int j = leftStartJ; j <= leftEndJ; j++) {
                            if (maxI >= r0InnerI0 && maxI < r0InnerI1 && j >= r0InnerJ0 && j < r0InnerJ1) continue;
                            renderRing1Quad(maxI, j, consumer, foamConsumer, whitecapsConsumer, poseMatrix, irisBuilder, waterBlockId, count1, minX1, minZ1, (float) baseWaterLevel, timeSec, u0, u1, v0, v1, texturedFoam, foamDist, radius1, isCameraUnderwater, stormDriftX, stormDriftZ, camX, camY, camZ);
                        }
                    }
                }
            }

            /* =================================================================
             * PASS 6: Render Ring 2 (Far LOD, radius1..r2) Quads (Front-to-Back from Camera)
             * ================================================================= */
            if (r2 > radius1) {
                if (!nativeFoam && texturedFoam) {
                    SHADER_FOAM.surface(FOAM_NORMALS2, camX, camZ);
                    SHADER_WHITECAPS.surface(FOAM_NORMALS2, camX, camZ);
                }
                int camI2 = (int) Math.floor((camX - minX2) / step2);
                int camJ2 = (int) Math.floor((camZ - minZ2) / step2);
                camI2 = Math.max(0, Math.min(steps2 - 1, camI2));
                camJ2 = Math.max(0, Math.min(steps2 - 1, camJ2));

                int r1InnerI0 = (steps2 / 2) - (radius1 / step2);
                int r1InnerI1 = (steps2 / 2) + (radius1 / step2);
                int r1InnerJ0 = (steps2 / 2) - (radius1 / step2);
                int r1InnerJ1 = (steps2 / 2) + (radius1 / step2);

                if (camI2 < r1InnerI0 || camI2 >= r1InnerI1 || camJ2 < r1InnerJ0 || camJ2 >= r1InnerJ1) {
                    renderRing2Quad(camI2, camJ2, consumer, foamConsumer, whitecapsConsumer, poseMatrix, irisBuilder, waterBlockId, count2, minX2, minZ2, step2, (float) baseWaterLevel, timeSec, u0, u1, v0, v1, texturedFoam, foamDist, radius1, r2, isCameraUnderwater, stormDriftX, stormDriftZ, camX, camY, camZ);
                }

                int maxR2 = Math.max(Math.max(camI2, steps2 - 1 - camI2), Math.max(camJ2, steps2 - 1 - camJ2));
                for (int r = 1; r <= maxR2; r++) {
                    int minI = camI2 - r;
                    int maxI = camI2 + r;
                    int minJ = camJ2 - r;
                    int maxJ = camJ2 + r;

                    int clampedMinI = Math.max(0, minI);
                    int clampedMaxI = Math.min(steps2 - 1, maxI);

                    // Top & Bottom edges
                    if (minJ >= 0 && minJ < steps2) {
                        for (int i = clampedMinI; i <= clampedMaxI; i++) {
                            if (i >= r1InnerI0 && i < r1InnerI1 && minJ >= r1InnerJ0 && minJ < r1InnerJ1) continue;
                            renderRing2Quad(i, minJ, consumer, foamConsumer, whitecapsConsumer, poseMatrix, irisBuilder, waterBlockId, count2, minX2, minZ2, step2, (float) baseWaterLevel, timeSec, u0, u1, v0, v1, texturedFoam, foamDist, radius1, r2, isCameraUnderwater, stormDriftX, stormDriftZ, camX, camY, camZ);
                        }
                    }
                    if (maxJ >= 0 && maxJ < steps2) {
                        for (int i = clampedMinI; i <= clampedMaxI; i++) {
                            if (i >= r1InnerI0 && i < r1InnerI1 && maxJ >= r1InnerJ0 && maxJ < r1InnerJ1) continue;
                            renderRing2Quad(i, maxJ, consumer, foamConsumer, whitecapsConsumer, poseMatrix, irisBuilder, waterBlockId, count2, minX2, minZ2, step2, (float) baseWaterLevel, timeSec, u0, u1, v0, v1, texturedFoam, foamDist, radius1, r2, isCameraUnderwater, stormDriftX, stormDriftZ, camX, camY, camZ);
                        }
                    }
                    // Left & Right edges (excluding corners already rendered in Top/Bottom)
                    int leftStartJ = Math.max(0, minJ + 1);
                    int leftEndJ = Math.min(steps2 - 1, maxJ - 1);
                    if (minI >= 0 && minI < steps2) {
                        for (int j = leftStartJ; j <= leftEndJ; j++) {
                            if (minI >= r1InnerI0 && minI < r1InnerI1 && j >= r1InnerJ0 && j < r1InnerJ1) continue;
                            renderRing2Quad(minI, j, consumer, foamConsumer, whitecapsConsumer, poseMatrix, irisBuilder, waterBlockId, count2, minX2, minZ2, step2, (float) baseWaterLevel, timeSec, u0, u1, v0, v1, texturedFoam, foamDist, radius1, r2, isCameraUnderwater, stormDriftX, stormDriftZ, camX, camY, camZ);
                        }
                    }
                    if (maxI >= 0 && maxI < steps2) {
                        for (int j = leftStartJ; j <= leftEndJ; j++) {
                            if (maxI >= r1InnerI0 && maxI < r1InnerI1 && j >= r1InnerJ0 && j < r1InnerJ1) continue;
                            renderRing2Quad(maxI, j, consumer, foamConsumer, whitecapsConsumer, poseMatrix, irisBuilder, waterBlockId, count2, minX2, minZ2, step2, (float) baseWaterLevel, timeSec, u0, u1, v0, v1, texturedFoam, foamDist, radius1, r2, isCameraUnderwater, stormDriftX, stormDriftZ, camX, camY, camZ);
                        }
                    }
                }
            }
            if (!CalmHullWater.isEmpty()) {
                VertexConsumer water = consumer;
                CalmHullWater.forEach((x, z) -> {
                    if (x >= minX0 && x < minX0 + steps0 && z >= minZ0 && z < minZ0 + steps0) return;
                    renderCalmHullQuad(x, z, water, poseMatrix, irisBuilder, waterBlockId, level, (float) baseWaterLevel,
                            (int) seaLevel, u0, u1, v0, v1, isCameraUnderwater, camX, camY, camZ);
                });
            }
        } finally {
            if (irisBuilder != null) {
                IrisCompat.endWaterBlock(irisBuilder);
            }
            IrisCompat.restoreFaceNormalOverwrite(prevFaceNormalOverwrite);
        }

        if (shaderPack) {
            // Iris has not copied opaque depth or run deferred lighting yet at
            // AFTER_BLOCK_ENTITIES. Keep the already-built geometry, then draw
            // after beginTranslucents and before glass, without another mesh pass.
            if (nativeFoam) OceanFoamRenderType.updateUniforms((float) timeSec, camX, camY, camZ);
            shaderOceanPending = true;
            shaderFoamPending = foamConsumer != null;
            shaderWhitecapsPending = whitecapsConsumer != null;
            return;
        }
        // Simulated emits winch strands into the deferred solid block batch.
        mc.renderBuffers().bufferSource().endBatch(RenderType.solid());
        bufferSource.endBatch(waterType);
        if (foamConsumer != null) {
            OceanFoamRenderType.updateUniforms((float) timeSec, camX, camY, camZ);
            bufferSource.endBatch(foamType);
        }
        if (whitecapsConsumer != null) bufferSource.endBatch(whitecapsType);
        WaveImpactRenderer.flushImpact();
        MarineViewRenderer.captureOceanDepth();
        ShipWindowViewRenderer.captureOceanDepth();
    }

    /** Iris render thread: opaque depth and deferred lighting are ready; glass is still undrawn. */
    public static void flushShaderOcean() {
        if (!shaderOceanPending) return;
        shaderOceanPending = false;
        var buffers = OceanFoamRenderType.shaderBuffers();
        try {
            OceanShaderPass.set(2);
            // A steep crest can face away from the eye even above mean sea level.
            boolean cull = org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_CULL_FACE);
            com.mojang.blaze3d.systems.RenderSystem.disableCull();
            try { buffers.endBatch(RenderType.translucent()); SurfRenderer.flushSkin(); }
            finally { if (cull) com.mojang.blaze3d.systems.RenderSystem.enableCull(); }
            OceanShaderPass.set(1);
            lateFoamPending = nativeFoam || OceanShaderPass.lateFoam();
            if (!lateFoamPending) flushFoam(buffers);
        } finally {
            ShaderFoamBlend.end();
            OceanShaderPass.set(0);
        }
        WaveImpactRenderer.flushImpact();
        MarineViewRenderer.captureOceanDepth();
        ShipWindowViewRenderer.captureOceanDepth();
    }

    private static void renderRing0Quad(
            int i, int j,
            VertexConsumer consumer, VertexConsumer foamConsumer,
            VertexConsumer whitecapsConsumer,
            Matrix4f poseMatrix, Object irisBuilder, int waterBlockId,
            ClientLevel level, int count0, int minX0, int minZ0,
            float u0, float u1, float v0, float v1,
            boolean isCameraUnderwater,
            double stormDriftX, double stormDriftZ,
            double camX, double camY, double camZ
    ) {
        int idx00 = i * count0 + j;
        int idx01 = i * count0 + (j + 1);
        int idx10 = (i + 1) * count0 + j;
        int idx11 = (i + 1) * count0 + (j + 1);

        double x0 = minX0 + i * STEP_0;
        double x1 = x0 + STEP_0;
        double z0 = minZ0 + j * STEP_0;
        double z1 = z0 + STEP_0;

        if (!isWaterCol0[idx00] && !isWaterCol0[idx10] && !isWaterCol0[idx11] && !isWaterCol0[idx01]) {
            return;
        }
        if ((VISIBLE_TILES.hidden((int) x0, (int) z0)
                || VISIBILITY.outside(x0 - camX, z0 - camZ, STEP_0, camY, vertY0, idx00, idx10))
                && !DISPLAYED_SURFACE.contact.affects((int) x0, (int) z0, STEP_0)) return;

        if (!renderHulls.isEmpty() && (renderHulls.mayClip(x0, x1, z0, z1)
                || DISPLAYED_SURFACE.contact.affects((int) x0, (int) z0, STEP_0))) {
            HULL_MASK.sampleOcean(DISPLAYED_SURFACE.contact, renderHulls, x0, x1, z0, z1, vertY0[idx00], vertY0[idx01],
                    vertY0[idx11], vertY0[idx10]);
            if (HULL_MASK.isEmpty()) return;
            if (!HULL_MASK.isFull()) {
                consumer = CLIPPED_WATER.bind(consumer, HULL_MASK, isCameraUnderwater, camY, orientContactForCulling);
            }
            if (foamConsumer != null) foamConsumer = CLIPPED_FOAM.bind(foamConsumer, HULL_MASK, false, camY);
            if (whitecapsConsumer != null) whitecapsConsumer = CLIPPED_WHITECAPS.bind(whitecapsConsumer, HULL_MASK, false, camY);
        }

        float wc00 = whitecapVal0[idx00];
        float wc01 = whitecapVal0[idx01];
        float wc11 = whitecapVal0[idx11];
        float wc10 = whitecapVal0[idx10];
        boolean hasWhitecaps0 = !isCameraUnderwater && whitecapsConsumer != null && (wc00 > 0.02f || wc01 > 0.02f || wc11 > 0.02f || wc10 > 0.02f);

        if (factorVal0[idx00] <= 0.0f && factorVal0[idx01] <= 0.0f
                && factorVal0[idx11] <= 0.0f && factorVal0[idx10] <= 0.0f
                && !(isWaterCol0[idx00] && (CalmHullWater.hidden((int) x0, (int) z0)
                        || StillSeaTops.SWEPT.out((int) x0, (int) z0)))) {
            if (hasWhitecaps0) {
                double cx = (x0 + x1) * 0.5;
                double cz = (z0 + z1) * 0.5;
                double distToCam = Math.hypot(cx - camX, cz - camZ);
                float distYOffset = (float) (distToCam * 0.0004);
                renderWhitecapsQuad(
                        whitecapsConsumer, poseMatrix,
                        x0, x1, z0, z1,
                        vertY0[idx00], vertY0[idx01], vertY0[idx11], vertY0[idx10],
                        vertLight0[idx00], vertLight0[idx01], vertLight0[idx11], vertLight0[idx10],
                        wc00, wc01, wc11, wc10,
                        distYOffset, camX, camY, camZ
                );
            }
            return;
        }

        if (integratedFoam) {
            SHADER_WATER_FOAM.quad(x0, z0, STEP_0, foamVal0, stormFoam0, whitecapVal0,
                    idx00, idx01, idx11, idx10, 1, isWaterCol0[idx00] && isWaterCol0[idx01] && isWaterCol0[idx11] && isWaterCol0[idx10],
                    whitecapsConsumer != null, !isCameraUnderwater);
            foamConsumer = null;
            whitecapsConsumer = null;
        }
        if (isCameraUnderwater) {
            renderQuadBottom(
                    consumer, poseMatrix, irisBuilder, waterBlockId,
                    x0, x1, z0, z1,
                    vertY0[idx00], vertY0[idx01], vertY0[idx11], vertY0[idx10],
                    vertLight0[idx00], vertLight0[idx01], vertLight0[idx11], vertLight0[idx10],
                    vertR0[idx00], vertG0[idx00], vertB0[idx00], vertA0[idx00],
                    vertR0[idx01], vertG0[idx01], vertB0[idx01], vertA0[idx01],
                    vertR0[idx11], vertG0[idx11], vertB0[idx11], vertA0[idx11],
                    vertR0[idx10], vertG0[idx10], vertB0[idx10], vertA0[idx10],
                    u0, u1, v0, v1, camX, camY, camZ
            );
        } else {
            renderQuadTop(
                    consumer, poseMatrix, irisBuilder, waterBlockId,
                    x0, x1, z0, z1,
                    vertY0[idx00], vertY0[idx01], vertY0[idx11], vertY0[idx10],
                    vertLight0[idx00], vertLight0[idx01], vertLight0[idx11], vertLight0[idx10],
                    vertR0[idx00], vertG0[idx00], vertB0[idx00], vertA0[idx00],
                    vertR0[idx01], vertG0[idx01], vertB0[idx01], vertA0[idx01],
                    vertR0[idx11], vertG0[idx11], vertB0[idx11], vertA0[idx11],
                    vertR0[idx10], vertG0[idx10], vertB0[idx10], vertA0[idx10],
                    u0, u1, v0, v1, camX, camY, camZ
            );
        }

        // Textured foam overlay (only when looking from above water)
        if (!isCameraUnderwater && foamConsumer != null && isWaterCol0[idx00] && isWaterCol0[idx01]
                && isWaterCol0[idx11] && isWaterCol0[idx10]
                && (aerated(x0,z0,STEP_0) || foamVal0[idx00] > 0.01f || foamVal0[idx01] > 0.01f
                || foamVal0[idx10] > 0.01f || foamVal0[idx11] > 0.01f)) {
            double cx = (x0 + x1) * 0.5;
            double cz = (z0 + z1) * 0.5;
            double distToCam = Math.hypot(cx - camX, cz - camZ);
            float distYOffset = (float) (distToCam * 0.0004);
            float fu0 = (float) (x0 * FOAM_UV_SCALE);
            float fu1 = (float) (x1 * FOAM_UV_SCALE);
            float fv0 = (float) (z0 * FOAM_UV_SCALE);
            float fv1 = (float) (z1 * FOAM_UV_SCALE);
            float yOff = (FOAM_Y_OFFSET + distYOffset) - (float) camY;
            float relX0 = (float) (x0 - camX);
            float relX1 = (float) (x1 - camX);
            float relZ0 = (float) (z0 - camZ);
            float relZ1 = (float) (z1 - camZ);

            foamConsumer.addVertex(poseMatrix, relX0, vertY0[idx00] + yOff, relZ0)
                    .setColor(foamRed(x0, z0), foamGreen(x0, z0), 1.0f, foamVal0[idx00])
                    .setUv(fu0, fv0)
                    .setLight(vertLight0[idx00]);
            foamConsumer.addVertex(poseMatrix, relX0, vertY0[idx01] + yOff, relZ1)
                    .setColor(foamRed(x0, z1), foamGreen(x0, z1), 1.0f, foamVal0[idx01])
                    .setUv(fu0, fv1)
                    .setLight(vertLight0[idx01]);
            foamConsumer.addVertex(poseMatrix, relX1, vertY0[idx11] + yOff, relZ1)
                    .setColor(foamRed(x1, z1), foamGreen(x1, z1), 1.0f, foamVal0[idx11])
                    .setUv(fu1, fv1)
                    .setLight(vertLight0[idx11]);
            foamConsumer.addVertex(poseMatrix, relX1, vertY0[idx10] + yOff, relZ0)
                    .setColor(foamRed(x1, z0), foamGreen(x1, z0), 1.0f, foamVal0[idx10])
                    .setUv(fu1, fv0)
                    .setLight(vertLight0[idx10]);
        }

        // Storm foam overlay (brilliant whitecaps on sharp peaked crests)
        float sf00 = stormFoam0[idx00];
        float sf01 = stormFoam0[idx01];
        float sf11 = stormFoam0[idx11];
        float sf10 = stormFoam0[idx10];
        if (!isCameraUnderwater && foamConsumer != null && (sf00 > 0.02f || sf01 > 0.02f || sf11 > 0.02f || sf10 > 0.02f)) {
            double cx = (x0 + x1) * 0.5;
            double cz = (z0 + z1) * 0.5;
            double distToCam = Math.hypot(cx - camX, cz - camZ);
            float distYOffset = (float) (distToCam * 0.0004);
            float stormYOff = FOAM_Y_OFFSET + 0.015f + distYOffset;
            renderStormFoamQuad(
                    foamConsumer, poseMatrix,
                    x0, x1, z0, z1,
                    vertY0[idx00], vertY0[idx01], vertY0[idx11], vertY0[idx10],
                    vertLight0[idx00], vertLight0[idx01], vertLight0[idx11], vertLight0[idx10],
                    sf00, sf01, sf11, sf10,
                    stormYOff, stormDriftX, stormDriftZ,
                    camX, camY, camZ
            );
        }

        // Ambient whitecaps overlay
        if (hasWhitecaps0) {
            double cx = (x0 + x1) * 0.5;
            double cz = (z0 + z1) * 0.5;
            double distToCam = Math.hypot(cx - camX, cz - camZ);
            float distYOffset = (float) (distToCam * 0.0004);
            renderWhitecapsQuad(
                    whitecapsConsumer, poseMatrix,
                    x0, x1, z0, z1,
                    vertY0[idx00], vertY0[idx01], vertY0[idx11], vertY0[idx10],
                    vertLight0[idx00], vertLight0[idx01], vertLight0[idx11], vertLight0[idx10],
                    wc00, wc01, wc11, wc10,
                    distYOffset, camX, camY, camZ
            );
        }
    }

    /** One calm top around a hull beyond the near mesh. */
    private static void renderCalmHullQuad(int x, int z, VertexConsumer consumer, Matrix4f poseMatrix,
            Object irisBuilder, int waterBlockId, ClientLevel level, float y, int sea,
            float u0, float u1, float v0, float v1, boolean below, double camX, double camY, double camZ) {
        if (sampleMeshWaveFactor(level, x, z) > 0 || sampleMeshWaveFactor(level, x + 1, z) > 0
                || sampleMeshWaveFactor(level, x, z + 1) > 0 || sampleMeshWaveFactor(level, x + 1, z + 1) > 0
                || !hasSourceWaterColumn(level, mutPos.set(x, sea - 1, z))) return;
        renderFlatTop(x, z, consumer, poseMatrix, irisBuilder, waterBlockId, level, y, sea, u0, u1, v0, v1, below, camX, camY, camZ);
    }

    /** Still water in a mesh that left it to the waves: close the hole until the section is rebuilt. */
    private static void renderSweptTops(int x0, int z0, int step, VertexConsumer consumer, Matrix4f poseMatrix,
            Object irisBuilder, int waterBlockId, float y, float u0, float u1, float v0, float v1,
            boolean below, double camX, double camY, double camZ) {
        ClientLevel level = Minecraft.getInstance().level;
        int sea = (int) GerstnerOcean.getSeaLevel();
        for (int sx = x0 & ~15; sx < x0 + step; sx += 16) for (int sz = z0 & ~15; sz < z0 + step; sz += 16) {
            long[] bits = StillSeaTops.SWEPT.bits(sx, sz);
            if (bits == null) continue;
            for (int x = Math.max(x0, sx); x < Math.min(x0 + step, sx + 16); x++)
                for (int z = Math.max(z0, sz); z < Math.min(z0 + step, sz + 16); z++)
                    if (SectionTops.has(bits, x, z) && !CalmHullWater.hidden(x, z) && hasSourceWaterColumn(level, mutPos.set(x, sea - 1, z)))
                        renderFlatTop(x, z, consumer, poseMatrix, irisBuilder, waterBlockId, level, y, sea, u0, u1, v0, v1, below, camX, camY, camZ);
        }
    }

    private static void renderFlatTop(int x, int z, VertexConsumer consumer, Matrix4f poseMatrix,
            Object irisBuilder, int waterBlockId, ClientLevel level, float y, int sea,
            float u0, float u1, float v0, float v1, boolean below, double camX, double camY, double camZ) {
        if (!renderHulls.isEmpty() && renderHulls.mayClip(x, x + 1, z, z + 1)) {
            HULL_MASK.sample(renderHulls, x, x + 1, z, z + 1, y, y, y, y);
            if (HULL_MASK.isEmpty()) return;
            if (!HULL_MASK.isFull()) consumer = CLIPPED_WATER.bind(consumer, HULL_MASK, below, camY, orientContactForCulling);
        }
        int rgb = sampleWaterColor(x, z), light = sampleWaterLight(level, x, z, y, sea);
        float r = (rgb >> 16 & 255) / 255f, g = (rgb >> 8 & 255) / 255f, b = (rgb & 255) / 255f;
        float a = OceanMeshMath.computeFresnelAlpha(x, z, y, camX, camY, camZ);
        if (below) renderQuadBottom(consumer, poseMatrix, irisBuilder, waterBlockId, x, x + 1, z, z + 1, y, y, y, y,
                light, light, light, light, r, g, b, a, r, g, b, a, r, g, b, a, r, g, b, a, u0, u1, v0, v1, camX, camY, camZ);
        else renderQuadTop(consumer, poseMatrix, irisBuilder, waterBlockId, x, x + 1, z, z + 1, y, y, y, y,
                light, light, light, light, r, g, b, a, r, g, b, a, r, g, b, a, r, g, b, a, u0, u1, v0, v1, camX, camY, camZ);
    }

    private static void renderRing1Quad(
            int i, int j,
            VertexConsumer consumer, VertexConsumer foamConsumer,
            VertexConsumer whitecapsConsumer,
            Matrix4f poseMatrix, Object irisBuilder, int waterBlockId,
            int count1, int minX1, int minZ1,
            float baseWaterLevel, double timeSec,
            float u0, float u1, float v0, float v1,
            boolean texturedFoam, int foamDist, int radius1,
            boolean isCameraUnderwater,
            double stormDriftX, double stormDriftZ,
            double camX, double camY, double camZ
    ) {
        int idx00 = i * count1 + j;
        int idx01 = i * count1 + (j + 1);
        int idx10 = (i + 1) * count1 + j;
        int idx11 = (i + 1) * count1 + (j + 1);

        double x0 = minX1 + i * STEP_1;
        double x1 = x0 + STEP_1;
        double z0 = minZ1 + j * STEP_1;
        double z1 = z0 + STEP_1;

        if (!isWaterCol1[idx00] && !isWaterCol1[idx10] && !isWaterCol1[idx11] && !isWaterCol1[idx01]) {
            return;
        }
        VertexConsumer water = consumer;
        if ((VISIBLE_TILES.hidden((int) x0, (int) z0)
                || VISIBILITY.outside(x0 - camX, z0 - camZ, STEP_1, camY, vertY1, idx00, idx10))
                && !DISPLAYED_SURFACE.contact.affects((int) x0, (int) z0, STEP_1)) return;

        if (!renderHulls.isEmpty() && (renderHulls.mayClip(x0, x1, z0, z1)
                || DISPLAYED_SURFACE.contact.affects((int) x0, (int) z0, STEP_1))) {
            HULL_MASK.sampleOcean(DISPLAYED_SURFACE.contact, renderHulls, x0, x1, z0, z1, vertY1[idx00], vertY1[idx01],
                    vertY1[idx11], vertY1[idx10]);
            if (HULL_MASK.isEmpty()) return;
            if (!HULL_MASK.isFull()) {
                consumer = CLIPPED_WATER.bind(consumer, HULL_MASK, isCameraUnderwater, camY, orientContactForCulling);
            }
            if (foamConsumer != null) foamConsumer = CLIPPED_FOAM.bind(foamConsumer, HULL_MASK, false, camY);
            if (whitecapsConsumer != null) whitecapsConsumer = CLIPPED_WHITECAPS.bind(whitecapsConsumer, HULL_MASK, false, camY);
        }

        float wc00 = whitecapVal1[idx00];
        float wc01 = whitecapVal1[idx01];
        float wc11 = whitecapVal1[idx11];
        float wc10 = whitecapVal1[idx10];
        boolean hasWhitecaps1 = !isCameraUnderwater && whitecapsConsumer != null && (wc00 > 0.02f || wc01 > 0.02f || wc11 > 0.02f || wc10 > 0.02f);

        if (factorVal1[idx00] <= 0.0f && factorVal1[idx01] <= 0.0f && factorVal1[idx10] <= 0.0f && factorVal1[idx11] <= 0.0f) {
            renderSweptTops((int) x0, (int) z0, STEP_1, water, poseMatrix, irisBuilder, waterBlockId, baseWaterLevel,
                    u0, u1, v0, v1, isCameraUnderwater, camX, camY, camZ);
            if (hasWhitecaps1) {
                double cx = (x0 + x1) * 0.5;
                double cz = (z0 + z1) * 0.5;
                double distToCam = Math.hypot(cx - camX, cz - camZ);
                double maxDist1 = Math.max(foamDist, radius1);
                double fadeStart1 = maxDist1 * 0.75;
                if (distToCam <= maxDist1) {
                    double fade = (distToCam > fadeStart1)
                            ? Math.max(0.0, (maxDist1 - distToCam) / (maxDist1 - fadeStart1))
                            : 1.0;
                    if (fade > 0.001) {
                        float fFade = (float) fade;
                        float distYOffset = (float) (distToCam * 0.0004);
                        renderWhitecapsQuad(
                                whitecapsConsumer, poseMatrix,
                                x0, x1, z0, z1,
                                vertY1[idx00], vertY1[idx01], vertY1[idx11], vertY1[idx10],
                                vertLight1[idx00], vertLight1[idx01], vertLight1[idx11], vertLight1[idx10],
                                wc00 * fFade, wc01 * fFade, wc11 * fFade, wc10 * fFade,
                                distYOffset, camX, camY, camZ
                        );
                    }
                }
            }
            return;
        }

        if (integratedFoam) {
            double distance = Math.hypot((x0 + x1) * 0.5 - camX, (z0 + z1) * 0.5 - camZ);
            double limit = Math.max(foamDist, radius1);
            float fade = (float) Math.clamp((limit - distance) / (limit * 0.25), 0, 1);
            SHADER_WATER_FOAM.quad(x0, z0, STEP_1, foamVal1, stormFoam1, whitecapVal1,
                    idx00, idx01, idx11, idx10, fade, isWaterCol1[idx00] && isWaterCol1[idx01] && isWaterCol1[idx11] && isWaterCol1[idx10],
                    whitecapsConsumer != null, !isCameraUnderwater);
            foamConsumer = null;
            whitecapsConsumer = null;
        }

        float f00 = foamVal1[idx00];
        float f01 = foamVal1[idx01];
        float f11 = foamVal1[idx11];
        float f10 = foamVal1[idx10];

        float sf00 = stormFoam1[idx00];
        float sf01 = stormFoam1[idx01];
        float sf11 = stormFoam1[idx11];
        float sf10 = stormFoam1[idx10];

        if (isCameraUnderwater) {
            renderQuadBottom(
                    consumer, poseMatrix, irisBuilder, waterBlockId,
                    x0, x1, z0, z1,
                    vertY1[idx00], vertY1[idx01], vertY1[idx11], vertY1[idx10],
                    vertLight1[idx00], vertLight1[idx01], vertLight1[idx11], vertLight1[idx10],
                    vertR1[idx00], vertG1[idx00], vertB1[idx00], vertA1[idx00],
                    vertR1[idx01], vertG1[idx01], vertB1[idx01], vertA1[idx01],
                    vertR1[idx11], vertG1[idx11], vertB1[idx11], vertA1[idx11],
                    vertR1[idx10], vertG1[idx10], vertB1[idx10], vertA1[idx10],
                    u0, u1, v0, v1, camX, camY, camZ
            );
        } else if (!texturedFoam && (f00 > 0.020f || f01 > 0.020f || f11 > 0.020f || f10 > 0.020f
                || sf00 > 0.020f || sf01 > 0.020f || sf11 > 0.020f || sf10 > 0.020f)) {
            float cr0 = vertR1[idx00], cg0 = vertG1[idx00], cb0 = vertB1[idx00], ca0 = vertA1[idx00];
            float cr1 = vertR1[idx01], cg1 = vertG1[idx01], cb1 = vertB1[idx01], ca1 = vertA1[idx01];
            float cr2 = vertR1[idx11], cg2 = vertG1[idx11], cb2 = vertB1[idx11], ca2 = vertA1[idx11];
            float cr3 = vertR1[idx10], cg3 = vertG1[idx10], cb3 = vertB1[idx10], ca3 = vertA1[idx10];

            if (f00 > 0.020f || sf00 > 0.020f) {
                computeFoamVertexColor(cr0, cg0, cb0, f00, sf00, x0, z0, vertY1[idx00] - baseWaterLevel, timeSec, colorBuffer);
                cr0 = colorBuffer[0]; cg0 = colorBuffer[1]; cb0 = colorBuffer[2]; ca0 = colorBuffer[3];
            }
            if (f01 > 0.020f || sf01 > 0.020f) {
                computeFoamVertexColor(cr1, cg1, cb1, f01, sf01, x0, z1, vertY1[idx01] - baseWaterLevel, timeSec, colorBuffer);
                cr1 = colorBuffer[0]; cg1 = colorBuffer[1]; cb1 = colorBuffer[2]; ca1 = colorBuffer[3];
            }
            if (f11 > 0.020f || sf11 > 0.020f) {
                computeFoamVertexColor(cr2, cg2, cb2, f11, sf11, x1, z1, vertY1[idx11] - baseWaterLevel, timeSec, colorBuffer);
                cr2 = colorBuffer[0]; cg2 = colorBuffer[1]; cb2 = colorBuffer[2]; ca2 = colorBuffer[3];
            }
            if (f10 > 0.020f || sf10 > 0.020f) {
                computeFoamVertexColor(cr3, cg3, cb3, f10, sf10, x1, z0, vertY1[idx10] - baseWaterLevel, timeSec, colorBuffer);
                cr3 = colorBuffer[0]; cg3 = colorBuffer[1]; cb3 = colorBuffer[2]; ca3 = colorBuffer[3];
            }

            renderQuadTop(
                    consumer, poseMatrix, irisBuilder, waterBlockId,
                    x0, x1, z0, z1,
                    vertY1[idx00], vertY1[idx01], vertY1[idx11], vertY1[idx10],
                    vertLight1[idx00], vertLight1[idx01], vertLight1[idx11], vertLight1[idx10],
                    cr0, cg0, cb0, ca0,
                    cr1, cg1, cb1, ca1,
                    cr2, cg2, cb2, ca2,
                    cr3, cg3, cb3, ca3,
                    u0, u1, v0, v1, camX, camY, camZ
            );
        } else {
            renderQuadTop(
                    consumer, poseMatrix, irisBuilder, waterBlockId,
                    x0, x1, z0, z1,
                    vertY1[idx00], vertY1[idx01], vertY1[idx11], vertY1[idx10],
                    vertLight1[idx00], vertLight1[idx01], vertLight1[idx11], vertLight1[idx10],
                    vertR1[idx00], vertG1[idx00], vertB1[idx00], vertA1[idx00],
                    vertR1[idx01], vertG1[idx01], vertB1[idx01], vertA1[idx01],
                    vertR1[idx11], vertG1[idx11], vertB1[idx11], vertA1[idx11],
                    vertR1[idx10], vertG1[idx10], vertB1[idx10], vertA1[idx10],
                    u0, u1, v0, v1, camX, camY, camZ
            );
        }

        // Textured foam overlay
        if (!isCameraUnderwater && foamConsumer != null && isWaterCol1[idx00] && isWaterCol1[idx01]
                && isWaterCol1[idx11] && isWaterCol1[idx10]
                && (aerated(x0,z0,STEP_1) || f00 > 0.01f || f01 > 0.01f || f11 > 0.01f || f10 > 0.01f)) {
            double cx = (x0 + x1) * 0.5;
            double cz = (z0 + z1) * 0.5;
            double distToCam = Math.hypot(cx - camX, cz - camZ);
            double maxDist1 = Math.max(foamDist, radius1);
            double fadeStart1 = maxDist1 * 0.75;
            if (distToCam <= maxDist1) {
                double fade = (distToCam > fadeStart1)
                        ? Math.max(0.0, (maxDist1 - distToCam) / (maxDist1 - fadeStart1))
                        : 1.0;
                if (fade > 0.001) {
                    float fFade = (float) fade;
                    float yOffset = (float) (FOAM_Y_OFFSET + distToCam * 0.0004);
                    renderFoamQuad(
                            foamConsumer, poseMatrix,
                            x0, x1, z0, z1,
                            vertY1[idx00], vertY1[idx01], vertY1[idx11], vertY1[idx10],
                            vertLight1[idx00], vertLight1[idx01], vertLight1[idx11], vertLight1[idx10],
                            f00 * fFade, f01 * fFade, f11 * fFade, f10 * fFade,
                            yOffset, camX, camY, camZ
                    );
                }
            }
        }

        // Storm foam overlay (brilliant whitecaps on sharp peaked crests)
        if (!isCameraUnderwater && foamConsumer != null && (sf00 > 0.02f || sf01 > 0.02f || sf11 > 0.02f || sf10 > 0.02f)) {
            double cx = (x0 + x1) * 0.5;
            double cz = (z0 + z1) * 0.5;
            double distToCam = Math.hypot(cx - camX, cz - camZ);
            double maxDist1 = Math.max(foamDist, radius1);
            double fadeStart1 = maxDist1 * 0.75;
            if (distToCam <= maxDist1) {
                double fade = (distToCam > fadeStart1)
                        ? Math.max(0.0, (maxDist1 - distToCam) / (maxDist1 - fadeStart1))
                        : 1.0;
                if (fade > 0.001) {
                    float fFade = (float) fade;
                    float stormYOffset = (float) (FOAM_Y_OFFSET + 0.015f + distToCam * 0.0004);
                    renderStormFoamQuad(
                            foamConsumer, poseMatrix,
                            x0, x1, z0, z1,
                            vertY1[idx00], vertY1[idx01], vertY1[idx11], vertY1[idx10],
                            vertLight1[idx00], vertLight1[idx01], vertLight1[idx11], vertLight1[idx10],
                            sf00 * fFade, sf01 * fFade, sf11 * fFade, sf10 * fFade,
                            stormYOffset, stormDriftX, stormDriftZ,
                            camX, camY, camZ
                    );
                }
            }
        }

        // Ambient whitecaps overlay
        if (!isCameraUnderwater && whitecapsConsumer != null && (wc00 > 0.02f || wc01 > 0.02f || wc11 > 0.02f || wc10 > 0.02f)) {
            double cx = (x0 + x1) * 0.5;
            double cz = (z0 + z1) * 0.5;
            double distToCam = Math.hypot(cx - camX, cz - camZ);
            double maxDist1 = Math.max(foamDist, radius1);
            double fadeStart1 = maxDist1 * 0.75;
            if (distToCam <= maxDist1) {
                double fade = (distToCam > fadeStart1)
                        ? Math.max(0.0, (maxDist1 - distToCam) / (maxDist1 - fadeStart1))
                        : 1.0;
                if (fade > 0.001) {
                    float fFade = (float) fade;
                    float distYOffset = (float) (distToCam * 0.0004);
                    renderWhitecapsQuad(
                            whitecapsConsumer, poseMatrix,
                            x0, x1, z0, z1,
                            vertY1[idx00], vertY1[idx01], vertY1[idx11], vertY1[idx10],
                            vertLight1[idx00], vertLight1[idx01], vertLight1[idx11], vertLight1[idx10],
                            wc00 * fFade, wc01 * fFade, wc11 * fFade, wc10 * fFade,
                            distYOffset, camX, camY, camZ
                    );
                }
            }
        }
    }

    private static void renderRing2Quad(
            int i, int j,
            VertexConsumer consumer, VertexConsumer foamConsumer,
            VertexConsumer whitecapsConsumer,
            Matrix4f poseMatrix, Object irisBuilder, int waterBlockId,
            int count2, int minX2, int minZ2, int step2,
            float baseWaterLevel, double timeSec,
            float u0, float u1, float v0, float v1,
            boolean texturedFoam, int foamDist, int radius1, int r2,
            boolean isCameraUnderwater,
            double stormDriftX, double stormDriftZ,
            double camX, double camY, double camZ
    ) {
        int idx00 = i * count2 + j;
        int idx01 = i * count2 + (j + 1);
        int idx10 = (i + 1) * count2 + j;
        int idx11 = (i + 1) * count2 + (j + 1);

        double x0 = minX2 + i * step2;
        double x1 = x0 + step2;
        double z0 = minZ2 + j * step2;
        double z1 = z0 + step2;

        if (!isWaterCol2[idx00] && !isWaterCol2[idx10] && !isWaterCol2[idx11] && !isWaterCol2[idx01]) {
            return;
        }
        VertexConsumer water = consumer;
        if ((VISIBLE_TILES.hidden((int) x0, (int) z0)
                || VISIBILITY.outside(x0 - camX, z0 - camZ, step2, camY, vertY2, idx00, idx10))
                && !DISPLAYED_SURFACE.contact.affects((int) x0, (int) z0, step2)) return;

        if (!renderHulls.isEmpty() && (renderHulls.mayClip(x0, x1, z0, z1)
                || DISPLAYED_SURFACE.contact.affects((int) x0, (int) z0, step2))) {
            HULL_MASK.sampleOcean(DISPLAYED_SURFACE.contact, renderHulls, x0, x1, z0, z1, vertY2[idx00], vertY2[idx01], vertY2[idx11], vertY2[idx10]);
            if (HULL_MASK.isEmpty()) return;
            if (!HULL_MASK.isFull()) consumer = CLIPPED_WATER.bind(consumer, HULL_MASK, isCameraUnderwater, camY, orientContactForCulling);
            if (foamConsumer != null) foamConsumer = CLIPPED_FOAM.bind(foamConsumer, HULL_MASK, false, camY);
            if (whitecapsConsumer != null) whitecapsConsumer = CLIPPED_WHITECAPS.bind(whitecapsConsumer, HULL_MASK, false, camY);
        }

        float wc00 = whitecapVal2[idx00];
        float wc01 = whitecapVal2[idx01];
        float wc11 = whitecapVal2[idx11];
        float wc10 = whitecapVal2[idx10];
        boolean hasWhitecaps2 = !isCameraUnderwater && whitecapsConsumer != null && (wc00 > 0.02f || wc01 > 0.02f || wc11 > 0.02f || wc10 > 0.02f);

        if (factorVal2[idx00] <= 0.0f && factorVal2[idx01] <= 0.0f && factorVal2[idx10] <= 0.0f && factorVal2[idx11] <= 0.0f) {
            renderSweptTops((int) x0, (int) z0, step2, water, poseMatrix, irisBuilder, waterBlockId, baseWaterLevel,
                    u0, u1, v0, v1, isCameraUnderwater, camX, camY, camZ);
            if (hasWhitecaps2) {
                double cx = (x0 + x1) * 0.5;
                double cz = (z0 + z1) * 0.5;
                double distToCam = Math.hypot(cx - camX, cz - camZ);
                double maxDist2 = Math.max(foamDist, r2);
                double fadeStart2 = Math.max(radius1, maxDist2 - 32.0);
                if (distToCam <= maxDist2) {
                    double fade = (distToCam > fadeStart2)
                            ? Math.max(0.0, (maxDist2 - distToCam) / (maxDist2 - fadeStart2))
                            : 1.0;
                    if (fade > 0.001) {
                        float fFade = (float) fade;
                        float distYOffset = (float) (distToCam * 0.0004);
                        renderWhitecapsQuad(
                                whitecapsConsumer, poseMatrix,
                                x0, x1, z0, z1,
                                vertY2[idx00], vertY2[idx01], vertY2[idx11], vertY2[idx10],
                                vertLight2[idx00], vertLight2[idx01], vertLight2[idx11], vertLight2[idx10],
                                wc00 * fFade, wc01 * fFade, wc11 * fFade, wc10 * fFade,
                                distYOffset, camX, camY, camZ
                        );
                    }
                }
            }
            return;
        }

        if (integratedFoam) {
            double distance = Math.hypot((x0 + x1) * 0.5 - camX, (z0 + z1) * 0.5 - camZ);
            double limit = Math.max(foamDist, r2);
            double start = Math.max(radius1, limit - 32);
            float fade = (float) Math.clamp((limit - distance) / (limit - start), 0, 1);
            SHADER_WATER_FOAM.quad(x0, z0, step2, foamVal2, stormFoam2, whitecapVal2,
                    idx00, idx01, idx11, idx10, fade, isWaterCol2[idx00] && isWaterCol2[idx01] && isWaterCol2[idx11] && isWaterCol2[idx10],
                    whitecapsConsumer != null, !isCameraUnderwater);
            foamConsumer = null;
            whitecapsConsumer = null;
        }

        float f00 = foamVal2[idx00];
        float f01 = foamVal2[idx01];
        float f11 = foamVal2[idx11];
        float f10 = foamVal2[idx10];

        float sf00 = stormFoam2[idx00];
        float sf01 = stormFoam2[idx01];
        float sf11 = stormFoam2[idx11];
        float sf10 = stormFoam2[idx10];

        if (isCameraUnderwater) {
            renderQuadBottom(
                    consumer, poseMatrix, irisBuilder, waterBlockId,
                    x0, x1, z0, z1,
                    vertY2[idx00], vertY2[idx01], vertY2[idx11], vertY2[idx10],
                    vertLight2[idx00], vertLight2[idx01], vertLight2[idx11], vertLight2[idx10],
                    vertR2[idx00], vertG2[idx00], vertB2[idx00], vertA2[idx00],
                    vertR2[idx01], vertG2[idx01], vertB2[idx01], vertA2[idx01],
                    vertR2[idx11], vertG2[idx11], vertB2[idx11], vertA2[idx11],
                    vertR2[idx10], vertG2[idx10], vertB2[idx10], vertA2[idx10],
                    u0, u1, v0, v1, camX, camY, camZ
            );
        } else if (!texturedFoam && (f00 > 0.020f || f01 > 0.020f || f11 > 0.020f || f10 > 0.020f
                || sf00 > 0.020f || sf01 > 0.020f || sf11 > 0.020f || sf10 > 0.020f)) {
            float cr0 = vertR2[idx00], cg0 = vertG2[idx00], cb0 = vertB2[idx00], ca0 = vertA2[idx00];
            float cr1 = vertR2[idx01], cg1 = vertG2[idx01], cb1 = vertB2[idx01], ca1 = vertA2[idx01];
            float cr2 = vertR2[idx11], cg2 = vertG2[idx11], cb2 = vertB2[idx11], ca2 = vertA2[idx11];
            float cr3 = vertR2[idx10], cg3 = vertG2[idx10], cb3 = vertB2[idx10], ca3 = vertA2[idx10];

            if (f00 > 0.020f || sf00 > 0.020f) {
                computeFoamVertexColor(cr0, cg0, cb0, f00, sf00, x0, z0, vertY2[idx00] - baseWaterLevel, timeSec, colorBuffer);
                cr0 = colorBuffer[0]; cg0 = colorBuffer[1]; cb0 = colorBuffer[2]; ca0 = colorBuffer[3];
            }
            if (f01 > 0.020f || sf01 > 0.020f) {
                computeFoamVertexColor(cr1, cg1, cb1, f01, sf01, x0, z1, vertY2[idx01] - baseWaterLevel, timeSec, colorBuffer);
                cr1 = colorBuffer[0]; cg1 = colorBuffer[1]; cb1 = colorBuffer[2]; ca1 = colorBuffer[3];
            }
            if (f11 > 0.020f || sf11 > 0.020f) {
                computeFoamVertexColor(cr2, cg2, cb2, f11, sf11, x1, z1, vertY2[idx11] - baseWaterLevel, timeSec, colorBuffer);
                cr2 = colorBuffer[0]; cg2 = colorBuffer[1]; cb2 = colorBuffer[2]; ca2 = colorBuffer[3];
            }
            if (f10 > 0.020f || sf10 > 0.020f) {
                computeFoamVertexColor(cr3, cg3, cb3, f10, sf10, x1, z0, vertY2[idx10] - baseWaterLevel, timeSec, colorBuffer);
                cr3 = colorBuffer[0]; cg3 = colorBuffer[1]; cb3 = colorBuffer[2]; ca3 = colorBuffer[3];
            }

            renderQuadTop(
                    consumer, poseMatrix, irisBuilder, waterBlockId,
                    x0, x1, z0, z1,
                    vertY2[idx00], vertY2[idx01], vertY2[idx11], vertY2[idx10],
                    vertLight2[idx00], vertLight2[idx01], vertLight2[idx11], vertLight2[idx10],
                    cr0, cg0, cb0, ca0,
                    cr1, cg1, cb1, ca1,
                    cr2, cg2, cb2, ca2,
                    cr3, cg3, cb3, ca3,
                    u0, u1, v0, v1, camX, camY, camZ
            );
        } else {
            renderQuadTop(
                    consumer, poseMatrix, irisBuilder, waterBlockId,
                    x0, x1, z0, z1,
                    vertY2[idx00], vertY2[idx01], vertY2[idx11], vertY2[idx10],
                    vertLight2[idx00], vertLight2[idx01], vertLight2[idx11], vertLight2[idx10],
                    vertR2[idx00], vertG2[idx00], vertB2[idx00], vertA2[idx00],
                    vertR2[idx01], vertG2[idx01], vertB2[idx01], vertA2[idx01],
                    vertR2[idx11], vertG2[idx11], vertB2[idx11], vertA2[idx11],
                    vertR2[idx10], vertG2[idx10], vertB2[idx10], vertA2[idx10],
                    u0, u1, v0, v1, camX, camY, camZ
            );
        }

        // Textured foam overlay
        if (!isCameraUnderwater && foamConsumer != null && isWaterCol2[idx00] && isWaterCol2[idx01]
                && isWaterCol2[idx11] && isWaterCol2[idx10]
                && (aerated(x0,z0,step2) || f00 > 0.01f || f01 > 0.01f || f11 > 0.01f || f10 > 0.01f)) {
            double cx = (x0 + x1) * 0.5;
            double cz = (z0 + z1) * 0.5;
            double distToCam = Math.hypot(cx - camX, cz - camZ);
            double maxDist2 = Math.max(foamDist, r2);
            double fadeStart2 = Math.max(radius1, maxDist2 - 32.0);
            if (distToCam <= maxDist2) {
                double fade = (distToCam > fadeStart2)
                        ? Math.max(0.0, (maxDist2 - distToCam) / (maxDist2 - fadeStart2))
                        : 1.0;
                if (fade > 0.001) {
                    float fFade = (float) fade;
                    float yOffset = (float) (FOAM_Y_OFFSET + distToCam * 0.0004);
                    renderFoamQuad(
                            foamConsumer, poseMatrix,
                            x0, x1, z0, z1,
                            vertY2[idx00], vertY2[idx01], vertY2[idx11], vertY2[idx10],
                            vertLight2[idx00], vertLight2[idx01], vertLight2[idx11], vertLight2[idx10],
                            f00 * fFade, f01 * fFade, f11 * fFade, f10 * fFade,
                            yOffset, camX, camY, camZ
                    );
                }
            }
        }

        // Storm foam overlay (brilliant whitecaps on sharp peaked crests)
        if (!isCameraUnderwater && foamConsumer != null && (sf00 > 0.02f || sf01 > 0.02f || sf11 > 0.02f || sf10 > 0.02f)) {
            double cx = (x0 + x1) * 0.5;
            double cz = (z0 + z1) * 0.5;
            double distToCam = Math.hypot(cx - camX, cz - camZ);
            double maxDist2 = Math.max(foamDist, r2);
            double fadeStart2 = Math.max(radius1, maxDist2 - 32.0);
            if (distToCam <= maxDist2) {
                double fade = (distToCam > fadeStart2)
                        ? Math.max(0.0, (maxDist2 - distToCam) / (maxDist2 - fadeStart2))
                        : 1.0;
                if (fade > 0.001) {
                    float fFade = (float) fade;
                    float stormYOffset = (float) (FOAM_Y_OFFSET + 0.015f + distToCam * 0.0004);
                    renderStormFoamQuad(
                            foamConsumer, poseMatrix,
                            x0, x1, z0, z1,
                            vertY2[idx00], vertY2[idx01], vertY2[idx11], vertY2[idx10],
                            vertLight2[idx00], vertLight2[idx01], vertLight2[idx11], vertLight2[idx10],
                            sf00 * fFade, sf01 * fFade, sf11 * fFade, sf10 * fFade,
                            stormYOffset, stormDriftX, stormDriftZ,
                            camX, camY, camZ
                    );
                }
            }
        }

        // Ambient whitecaps overlay
        if (!isCameraUnderwater && whitecapsConsumer != null && (wc00 > 0.02f || wc01 > 0.02f || wc11 > 0.02f || wc10 > 0.02f)) {
            double cx = (x0 + x1) * 0.5;
            double cz = (z0 + z1) * 0.5;
            double distToCam = Math.hypot(cx - camX, cz - camZ);
            double maxDist2 = Math.max(foamDist, r2);
            double fadeStart2 = Math.max(radius1, maxDist2 - 32.0);
            if (distToCam <= maxDist2) {
                double fade = (distToCam > fadeStart2)
                        ? Math.max(0.0, (maxDist2 - distToCam) / (maxDist2 - fadeStart2))
                        : 1.0;
                if (fade > 0.001) {
                    float fFade = (float) fade;
                    float distYOffset = (float) (distToCam * 0.0004);
                    renderWhitecapsQuad(
                            whitecapsConsumer, poseMatrix,
                            x0, x1, z0, z1,
                            vertY2[idx00], vertY2[idx01], vertY2[idx11], vertY2[idx10],
                            vertLight2[idx00], vertLight2[idx01], vertLight2[idx11], vertLight2[idx10],
                            wc00 * fFade, wc01 * fFade, wc11 * fFade, wc10 * fFade,
                            distYOffset, camX, camY, camZ
                    );
                }
            }
        }
    }

    static void renderQuadTop(
            VertexConsumer consumer, Matrix4f poseMatrix, Object irisBuilder, int waterBlockId,
            double x0, double x1, double z0, double z1,
            float y00, float y01, float y11, float y10,
            int light00, int light01, int light11, int light10,
            float r0, float g0, float b0, float a0,
            float r1, float g1, float b1, float a1,
            float r2, float g2, float b2, float a2,
            float r3, float g3, float b3, float a3,
            float u0, float u1, float v0, float v1,
            double camX, double camY, double camZ
    ) {
        float relX0 = (float) (x0 - camX);
        float relX1 = (float) (x1 - camX);
        float relZ0 = (float) (z0 - camZ);
        float relZ1 = (float) (z1 - camZ);

        double d0 = Math.hypot(x0 - camX, z0 - camZ);
        double d1 = Math.hypot(x0 - camX, z1 - camZ);
        double d2 = Math.hypot(x1 - camX, z1 - camZ);
        double d3 = Math.hypot(x1 - camX, z0 - camZ);

        float f0 = (float) Math.min(1.0, d0 / (d0 + Math.abs(y00 - camY) * 2.2 + 0.8));
        float f1 = (float) Math.min(1.0, d1 / (d1 + Math.abs(y01 - camY) * 2.2 + 0.8));
        float f2 = (float) Math.min(1.0, d2 / (d2 + Math.abs(y11 - camY) * 2.2 + 0.8));
        float f3 = (float) Math.min(1.0, d3 / (d3 + Math.abs(y10 - camY) * 2.2 + 0.8));

        float br0 = OceanMeshMath.balanceWaterColor(r0, 0.20f, 0.45f, f0);
        float bg0 = OceanMeshMath.balanceWaterColor(g0, 0.32f, 0.60f, f0);
        float bb0 = OceanMeshMath.balanceWaterColor(b0, 0.45f, 0.85f, f0);

        float br1 = OceanMeshMath.balanceWaterColor(r1, 0.20f, 0.45f, f1);
        float bg1 = OceanMeshMath.balanceWaterColor(g1, 0.32f, 0.60f, f1);
        float bb1 = OceanMeshMath.balanceWaterColor(b1, 0.45f, 0.85f, f1);

        float br2 = OceanMeshMath.balanceWaterColor(r2, 0.20f, 0.45f, f2);
        float bg2 = OceanMeshMath.balanceWaterColor(g2, 0.32f, 0.60f, f2);
        float bb2 = OceanMeshMath.balanceWaterColor(b2, 0.45f, 0.85f, f2);

        float br3 = OceanMeshMath.balanceWaterColor(r3, 0.20f, 0.45f, f3);
        float bg3 = OceanMeshMath.balanceWaterColor(g3, 0.32f, 0.60f, f3);
        float bb3 = OceanMeshMath.balanceWaterColor(b3, 0.45f, 0.85f, f3);

        if (irisBuilder != null) {
            IrisCompat.beginWaterBlock(irisBuilder, waterBlockId, (int) Math.floor(relX0), (int) Math.floor(y00 - camY), (int) Math.floor(relZ0));
        }

        consumer.addVertex(poseMatrix, relX0, y00 - (float) camY, relZ0)
                .setColor(br0, bg0, bb0, a0)
                .setUv(u0, v0)
                .setLight(light00)
                .setNormal(0.0f, 1.0f, 0.0f);

        consumer.addVertex(poseMatrix, relX0, y01 - (float) camY, relZ1)
                .setColor(br1, bg1, bb1, a1)
                .setUv(u0, v1)
                .setLight(light01)
                .setNormal(0.0f, 1.0f, 0.0f);

        consumer.addVertex(poseMatrix, relX1, y11 - (float) camY, relZ1)
                .setColor(br2, bg2, bb2, a2)
                .setUv(u1, v1)
                .setLight(light11)
                .setNormal(0.0f, 1.0f, 0.0f);

        consumer.addVertex(poseMatrix, relX1, y10 - (float) camY, relZ0)
                .setColor(br3, bg3, bb3, a3)
                .setUv(u1, v0)
                .setLight(light10)
                .setNormal(0.0f, 1.0f, 0.0f);

        if (irisBuilder != null) {
            IrisCompat.endWaterBlock(irisBuilder);
        }
    }

    private static void renderQuadTopUniformColor(
            VertexConsumer consumer, Matrix4f poseMatrix, Object irisBuilder, int waterBlockId,
            double x0, double x1, double z0, double z1,
            float y00, float y01, float y11, float y10,
            int light00, int light01, int light11, int light10,
            float r, float g, float b, float a,
            float u0, float u1, float v0, float v1,
            double camX, double camY, double camZ
    ) {
        renderQuadTop(
                consumer, poseMatrix, irisBuilder, waterBlockId,
                x0, x1, z0, z1,
                y00, y01, y11, y10,
                light00, light01, light11, light10,
                r, g, b, a,
                r, g, b, a,
                r, g, b, a,
                r, g, b, a,
                u0, u1, v0, v1,
                camX, camY, camZ
        );
    }

    private static void renderFoamQuad(
            VertexConsumer foamConsumer, Matrix4f poseMatrix,
            double x0, double x1, double z0, double z1,
            float y00, float y01, float y11, float y10,
            int light00, int light01, int light11, int light10,
            float a00, float a01, float a11, float a10,
            float yOffset, double camX, double camY, double camZ
    ) {
        float fu0 = (float) (x0 * FOAM_UV_SCALE);
        float fu1 = (float) (x1 * FOAM_UV_SCALE);
        float fv0 = (float) (z0 * FOAM_UV_SCALE);
        float fv1 = (float) (z1 * FOAM_UV_SCALE);
        float yOff = yOffset - (float) camY;
        float relX0 = (float) (x0 - camX);
        float relX1 = (float) (x1 - camX);
        float relZ0 = (float) (z0 - camZ);
        float relZ1 = (float) (z1 - camZ);

        foamConsumer.addVertex(poseMatrix, relX0, y00 + yOff, relZ0)
                .setColor(foamRed(x0, z0), foamGreen(x0, z0), 1.0f, a00)
                .setUv(fu0, fv0)
                .setLight(light00);
        foamConsumer.addVertex(poseMatrix, relX0, y01 + yOff, relZ1)
                .setColor(foamRed(x0, z1), foamGreen(x0, z1), 1.0f, a01)
                .setUv(fu0, fv1)
                .setLight(light01);
        foamConsumer.addVertex(poseMatrix, relX1, y11 + yOff, relZ1)
                .setColor(foamRed(x1, z1), foamGreen(x1, z1), 1.0f, a11)
                .setUv(fu1, fv1)
                .setLight(light11);
        foamConsumer.addVertex(poseMatrix, relX1, y10 + yOff, relZ0)
                .setColor(foamRed(x1, z0), foamGreen(x1, z0), 1.0f, a10)
                .setUv(fu1, fv0)
                .setLight(light10);
    }

    private static void renderStormFoamQuad(
            VertexConsumer foamConsumer, Matrix4f poseMatrix,
            double x0, double x1, double z0, double z1,
            float y00, float y01, float y11, float y10,
            int light00, int light01, int light11, int light10,
            float a00, float a01, float a11, float a10,
            float yOffset, double stormDriftX, double stormDriftZ,
            double camX, double camY, double camZ
    ) {
        float su0 = (float) ((x0 - stormDriftX) * (FOAM_UV_SCALE * 1.5));
        float su1 = (float) ((x1 - stormDriftX) * (FOAM_UV_SCALE * 1.5));
        float sv0 = (float) ((z0 - stormDriftZ) * (FOAM_UV_SCALE * 1.5));
        float sv1 = (float) ((z1 - stormDriftZ) * (FOAM_UV_SCALE * 1.5));
        float yOff = yOffset - (float) camY;
        float relX0 = (float) (x0 - camX);
        float relX1 = (float) (x1 - camX);
        float relZ0 = (float) (z0 - camZ);
        float relZ1 = (float) (z1 - camZ);

        foamConsumer.addVertex(poseMatrix, relX0, y00 + yOff, relZ0)
                .setColor(1.0f, 1.0f, 1.0f, a00)
                .setUv(su0, sv0)
                .setLight(light00);
        foamConsumer.addVertex(poseMatrix, relX0, y01 + yOff, relZ1)
                .setColor(1.0f, 1.0f, 1.0f, a01)
                .setUv(su0, sv1)
                .setLight(light01);
        foamConsumer.addVertex(poseMatrix, relX1, y11 + yOff, relZ1)
                .setColor(1.0f, 1.0f, 1.0f, a11)
                .setUv(su1, sv1)
                .setLight(light11);
        foamConsumer.addVertex(poseMatrix, relX1, y10 + yOff, relZ0)
                .setColor(1.0f, 1.0f, 1.0f, a10)
                .setUv(su1, sv0)
                .setLight(light10);
    }

    private static void renderWhitecapsQuad(
            VertexConsumer consumer, Matrix4f poseMatrix,
            double x0, double x1, double z0, double z1,
            float y00, float y01, float y11, float y10,
            int light00, int light01, int light11, int light10,
            float a00, float a01, float a11, float a10,
            float yOffset, double camX, double camY, double camZ
    ) {
        if (consumer == null || (a00 <= 0.02f && a01 <= 0.02f && a11 <= 0.02f && a10 <= 0.02f)) {
            return;
        }
        float fu0 = (float) (x0 * WHITECAPS_UV_SCALE);
        float fu1 = (float) (x1 * WHITECAPS_UV_SCALE);
        float fv0 = (float) (z0 * WHITECAPS_UV_SCALE);
        float fv1 = (float) (z1 * WHITECAPS_UV_SCALE);
        float yOff = (yOffset + 0.024f) - (float) camY;
        float relX0 = (float) (x0 - camX);
        float relX1 = (float) (x1 - camX);
        float relZ0 = (float) (z0 - camZ);
        float relZ1 = (float) (z1 - camZ);

        consumer.addVertex(poseMatrix, relX0, y00 + yOff, relZ0)
                .setColor(1.0f, 1.0f, 1.0f, a00)
                .setUv(fu0, fv0)
                .setLight(light00);
        consumer.addVertex(poseMatrix, relX0, y01 + yOff, relZ1)
                .setColor(1.0f, 1.0f, 1.0f, a01)
                .setUv(fu0, fv1)
                .setLight(light01);
        consumer.addVertex(poseMatrix, relX1, y11 + yOff, relZ1)
                .setColor(1.0f, 1.0f, 1.0f, a11)
                .setUv(fu1, fv1)
                .setLight(light11);
        consumer.addVertex(poseMatrix, relX1, y10 + yOff, relZ0)
                .setColor(1.0f, 1.0f, 1.0f, a10)
                .setUv(fu1, fv0)
                .setLight(light10);
    }

    static void renderQuadBottom(
            VertexConsumer consumer, Matrix4f poseMatrix, Object irisBuilder, int waterBlockId,
            double x0, double x1, double z0, double z1,
            float y00, float y01, float y11, float y10,
            int light00, int light01, int light11, int light10,
            float r0, float g0, float b0, float a0,
            float r1, float g1, float b1, float a1,
            float r2, float g2, float b2, float a2,
            float r3, float g3, float b3, float a3,
            float u0, float u1, float v0, float v1,
            double camX, double camY, double camZ
    ) {
        float relX0 = (float) (x0 - camX);
        float relX1 = (float) (x1 - camX);
        float relZ0 = (float) (z0 - camZ);
        float relZ1 = (float) (z1 - camZ);

        if (irisBuilder != null) {
            IrisCompat.beginWaterBlock(irisBuilder, waterBlockId, (int) Math.floor(relX0), (int) Math.floor(y00 - camY), (int) Math.floor(relZ0));
        }

        // Reverse the winding around corner 00 so both faces use the 00–11 diagonal.
        consumer.addVertex(poseMatrix, relX0, y00 - (float) camY, relZ0)
                .setColor(r0, g0, b0, a0)
                .setUv(u0, v0)
                .setLight(light00)
                .setNormal(0.0f, -1.0f, 0.0f);

        consumer.addVertex(poseMatrix, relX1, y10 - (float) camY, relZ0)
                .setColor(r3, g3, b3, a3)
                .setUv(u1, v0)
                .setLight(light10)
                .setNormal(0.0f, -1.0f, 0.0f);

        consumer.addVertex(poseMatrix, relX1, y11 - (float) camY, relZ1)
                .setColor(r2, g2, b2, a2)
                .setUv(u1, v1)
                .setLight(light11)
                .setNormal(0.0f, -1.0f, 0.0f);

        consumer.addVertex(poseMatrix, relX0, y01 - (float) camY, relZ1)
                .setColor(r1, g1, b1, a1)
                .setUv(u0, v1)
                .setLight(light01)
                .setNormal(0.0f, -1.0f, 0.0f);

        if (irisBuilder != null) {
            IrisCompat.endWaterBlock(irisBuilder);
        }
    }

    /**
     * Evaluates dynamic foam blending at world position (wx, wz).
     * Synchronized with wave propagation direction, wave orbital deformation, and crest height.
     */
    private static void computeFoamVertexColor(
            float baseR, float baseG, float baseB, float foamAmount,
            double wx, double wz, float crestHeight, double timeSec, float[] out
    ) {
        computeFoamVertexColor(baseR, baseG, baseB, foamAmount, 0.0f, wx, wz, crestHeight, timeSec, out);
    }

    private static void computeFoamVertexColor(
            float baseR, float baseG, float baseB, float foamAmount, float stormFoamAmount,
            double wx, double wz, float crestHeight, double timeSec, float[] out
    ) {
        // Below threshold: 100% natural transparent biome water with zero white film
        if (foamAmount <= 0.020f && stormFoamAmount <= 0.05f) {
            out[0] = baseR;
            out[1] = baseG;
            out[2] = baseB;
            out[3] = WATER_ALPHA;
            return;
        }

        if (foamAmount <= 0.020f) {
            out[0] = baseR;
            out[1] = baseG;
            out[2] = baseB;
            out[3] = WATER_ALPHA;
        } else {
            OceanConfig cfg = RegionalSea.config(wx,wz);
            FoamSettings fs = FoamSettings.get();

            // 1. Foam travel / drift along wave propagation direction
            double waveDirX = cfg.windDirX();
            double waveDirZ = cfg.windDirZ();
            double perpX = -waveDirZ;
            double perpZ = waveDirX;
            double waveTravelSpeed = (0.50 + 0.03 * cfg.windSpeed()) * fs.drift();
            double driftX = waveDirX * (timeSec * waveTravelSpeed);
            double driftZ = waveDirZ * (timeSec * waveTravelSpeed);
            double advectedX = wx - driftX;
            double advectedZ = wz - driftZ;

            // 2. Anisotropic stretch along wave surge (wind streaks)
            double par = advectedX * waveDirX + advectedZ * waveDirZ;
            double perp = advectedX * perpX + advectedZ * perpZ;
            double stretchRatio = 1.0 + 0.40 * Mth.clamp((float) fs.stretch(), 0.0f, 3.0f);
            double stretchedX = (par / stretchRatio) * waveDirX + (perp * stretchRatio) * perpX;
            double stretchedZ = (par / stretchRatio) * waveDirZ + (perp * stretchRatio) * perpZ;

            // 3. Wave harmonic orbital distortion ripples and curls foam shape
            double wavePhase = (wx * waveDirX + wz * waveDirZ) * 0.22 - timeSec * 1.1;
            double distortX = waveDirX * (Math.sin(wavePhase) * 0.40 * fs.stretch()) + perpX * (Math.cos(wavePhase * 0.8) * 0.25 * fs.stretch());
            double distortZ = waveDirZ * (Math.sin(wavePhase) * 0.40 * fs.stretch()) + perpZ * (Math.cos(wavePhase * 0.8) * 0.25 * fs.stretch());
            double posX = stretchedX + distortX;
            double posZ = stretchedZ + distortZ;

            // 4. Height-dependent shape modulation: thick on crests, thinning to lace in troughs
            float crestFactor = Mth.clamp((crestHeight + 0.15f) * (float) fs.heightGain() * 0.85f, -0.6f, 2.0f);
            float heightMaskMod = Mth.clamp(0.80f + 0.50f * crestFactor, 0.20f, 2.20f);

            // Smooth cubic S-curve response modulated by height
            float tFoam = Mth.clamp((foamAmount * heightMaskMod - 0.020f) / (0.65f - 0.020f), 0.0f, 1.0f);
            float smoothFoam = tFoam * tFoam * (3.0f - 2.0f * tFoam);

            // 5. Cellular bubble froth with dynamic coordinates
            double bu1 = posX * 2.2 + timeSec * 0.05 * fs.mixing();
            double bv1 = posZ * 2.2 + timeSec * 0.04 * fs.mixing();
            double bu2 = posX * 4.4 - timeSec * 0.03 * fs.mixing();
            double bv2 = posZ * 4.4 - timeSec * 0.05 * fs.mixing();

            double c1 = Math.sin(bu1) * Math.cos(bv1);
            double c2 = Math.cos(bu2) * Math.sin(bv2);
            double bubbleDist = Math.sqrt(c1 * c1 + c2 * c2) * 1.35;
            double bubbleCells = Math.max(0.0, 1.0 - Math.min(1.0, bubbleDist));
            double bubbleFroth = Math.pow(bubbleCells, 1.8);

            // 6. Macro clumping envelope with sheared flow for turbulent mixing
            double uMacro = advectedX * 0.15 + timeSec * 0.02 * fs.drift();
            double vMacro = advectedZ * 0.15 + timeSec * 0.015 * fs.drift();
            double macroClump = Math.sin(uMacro * 3.14159 + Math.cos(vMacro * 3.14159)) * 0.35 + 0.65;

            // Composite froth factor
            float frothPattern = (float) (0.25 + 0.75 * (bubbleFroth * 0.75 + macroClump * 0.25));
            float finalFoam = Mth.clamp(smoothFoam * frothPattern * (float) (fs.opacity() / 0.75), 0.0f, 1.0f);

            // Aerated bubble white with sparkling highlight on thick froth
            float foamR = Mth.clamp(Mth.lerp(finalFoam, 0.94f, 1.0f) * (float) fs.brightness(), 0.0f, 1.0f);
            float foamG = Mth.clamp(Mth.lerp(finalFoam, 0.97f, 1.0f) * (float) fs.brightness(), 0.0f, 1.0f);
            float foamB = Mth.clamp((float) fs.brightness(), 0.0f, 1.0f);

            out[0] = Mth.lerp(finalFoam * 0.88f, baseR, foamR);
            out[1] = Mth.lerp(finalFoam * 0.88f, baseG, foamG);
            out[2] = Mth.lerp(finalFoam * 0.88f, baseB, foamB);
            out[3] = 1.0f;
        }

        // When stormFoamAmount > 0.05f:
        // Blend the water color strongly toward pure bright white (1.0f, 1.0f, 1.0f)
        // with weight clamp(stormFoamAmount * 1.4f, 0.0f, 0.95f), overriding dark biome water on violent crests.
        if (stormFoamAmount > 0.05f) {
            float stormWeight = Mth.clamp(stormFoamAmount * 1.4f, 0.0f, 0.95f);
            out[0] = Mth.lerp(stormWeight, out[0], 1.0f);
            out[1] = Mth.lerp(stormWeight, out[1], 1.0f);
            out[2] = Mth.lerp(stormWeight, out[2], 1.0f);
            out[3] = 1.0f;
        }
    }

    private static float stormFoam(double crest,double weather,double time,double x,double z,double threshold) {
        if (crest <= threshold*.7) return 0;
        var cfg=RegionalSea.config(x,z);
        double sign=cfg.speedScale()<0?1:-1;
        return StormFoamMath.computeStormFoamIntensity(crest,cfg.heightScale()*weather,cfg.sharpnessScale(),
                cfg.windSpeed(),time,x,z,threshold,sign*cfg.windDirX(),sign*cfg.windDirZ());
    }
}
