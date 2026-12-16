package com.toin.piratesableseas.mixin.client;

import com.leclowndu93150.wakes.compat.ModCompat;
import com.leclowndu93150.wakes.compat.sable.SableCompat;
import com.leclowndu93150.wakes.render.water.ShaderWaterHeight;
import com.leclowndu93150.wakes.simulation.Brick;
import com.leclowndu93150.wakes.simulation.WakeNode;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.toin.piratesableseas.client.HullSurfaceMask;
import com.toin.piratesableseas.client.OceanRenderer;
import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.hull.HullQuadClip;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Unique;

/**
 * Patches {@link com.leclowndu93150.wakes.render.WakeRenderer}'s private
 * {@code render(Matrix4f, Camera, Brick, Level, float)} method to apply
 * <b>per-corner</b> Gerstner wave height from {@link GerstnerOcean#getVisualSurfaceHeightRaw}
 * instead of the original flat {@code WakeNode.WATER_OFFSET} shared across all four
 * quad corners.
 *
 * <h3>Why {@code @Overwrite}?</h3>
 * The required change restructures per-corner Y from one shared value to four
 * independent values. A {@code @Redirect} or {@code @ModifyVariable} would need to
 * intercept four separate vertex-emit calls simultaneously, which Mixin does not
 * support cleanly without multiple injections that are equally brittle. {@code @Overwrite}
 * captures the entire method body, making the intent explicit.
 *
 * <h3>Fragility warning</h3>
 * {@code @Overwrite} will silently stop applying if a future Wakes update renames or
 * changes the signature of {@code render(Matrix4f, Camera, Brick, Level, float)}.
 * To minimize risk:
 * <ul>
 *   <li>Pin your Wakes dependency to the exact build hash you tested against in {@code build.gradle}.</li>
 *   <li>Keep all height math isolated in the {@code @Unique} helper below so only one line
 *       needs updating if the Wakes API changes.</li>
 * </ul>
 *
 * <h3>What this does NOT fix</h3>
 * This only corrects the <em>rendered</em> vertical position of the wake quad — it does
 * not make the underlying ripple simulation ({@code WakeNode}/{@code SimulationNode}'s
 * finite-difference buffers, keyed to flat integer block {@code y}) wave-slope-aware.
 * The ripple pattern still behaves as if local water were flat; only its rendered
 * position now follows the true Gerstner wave surface.
 *
 * <h3>Mixin config note</h3>
 * This mixin targets a class in a <em>different</em> mod's jar. NeoForge Mixin applies
 * across mod boundaries automatically — no additional access-widener or refmap entry is
 * required beyond listing this class in {@code sableseas.mixins.json} under the
 * {@code "client"} array. The {@code "required": false} flag should be set here so the
 * game does not crash if Wakes is absent; guard the entire mixin against a missing class
 * via {@code @Mixin(value = ..., remap = false)} if needed, or use the
 * {@code "require": 0} injector option in the JSON.
 */
@Mixin(targets = "com.leclowndu93150.wakes.render.WakeRenderer", remap = false)
public abstract class WakeRendererMixin {
    @Unique private static final HullSurfaceMask SABLESEAS$HULL_MASK = new HullSurfaceMask();

    /**
     * Returns the corrected world-space Y for a single quad corner at world coordinates
     * (worldX, worldZ). Replaces the flat {@code brick.pos.y + WakeNode.WATER_OFFSET}
     * with a spatially-accurate Gerstner surface sample, then adds the shader
     * compensation offset on top (unchanged from Wakes' original intent).
     *
     * @param worldX      World X of this quad corner (before camera subtraction)
     * @param worldZ      World Z of this quad corner (before camera subtraction)
     * @param gameTime    Current world game time in ticks
     * @param partialTick Sub-tick interpolation factor
     * @return Camera-relative Y for this corner, ready to pass to {@code buffer.addVertex}
     */
    @Unique
    private static float sableseas$cornerY(Level level, Brick brick, double worldX, double worldZ, long gameTime, float partialTick) {
        if (level != null && level.dimension() == Level.OVERWORLD) {
            float wave = GerstnerOcean.getVisualSurfaceHeight(worldX, worldZ, gameTime, partialTick);
            return (float) OceanRenderer.wakeContactHeight(level, worldX, worldZ, wave)
                    + 0.20f
                    + ShaderWaterHeight.offset();
        }
        return (float) (brick.pos.y + WakeNode.WATER_OFFSET + ShaderWaterHeight.offset());
    }

    /**
     * Overwrite of {@code WakeRenderer.render(Matrix4f, Camera, Brick, Level, float)}.
     * Accurately drapes wake bricks over dynamic 3D Gerstner ocean waves with wave-conforming
     * sub-quads, ensuring wakes always render cleanly above the wave texture.
     */
    @Overwrite
    private static void render(Matrix4f matrix, Camera camera, Brick brick, Level level, float partialTick) {
        if (brick.imgPtr == -1) return;
        if (level instanceof net.minecraft.client.multiplayer.ClientLevel client && client.dimension() == Level.OVERWORLD
                && OceanRenderer.oceanWakeHidden(client, camera, brick.pos.x, brick.pos.z, brick.dim, ShaderWaterHeight.offset())) return;
        if (brick.pixelsStale) {
            brick.populatePixels();
        }
        if (brick.wakeTexture == null) {
            brick.wakeTexture = new com.leclowndu93150.wakes.render.WakeTexture(
                    com.leclowndu93150.wakes.simulation.WakeHandler.resolution.res, true);
        }
        if (brick.pixelsDirty) {
            brick.wakeTexture.upload(brick.imgPtr);
            brick.pixelsDirty = false;
        }
        brick.wakeTexture.bind();

        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();

        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

        // In the Overworld ocean, wake bricks are simulated and placed in world coordinates.
        // SubLevel plot coordinate transformation only applies to isolated internal tanks/pools.
        Object subLevel = (ModCompat.isSableLoaded() && level.dimension() != Level.OVERWORLD)
                ? SableCompat.findSubLevelAtBlock(level, brick.pos.x, brick.pos.z)
                : null;

        long gameTime = level.getGameTime();
        double cx = camera.getPosition().x;
        double cy = camera.getPosition().y;
        double cz = camera.getPosition().z;

        if (subLevel != null) {
            // ── Sable SubLevel branch ──────────────────────────────────────────────
            double flatBy = brick.pos.y + WakeNode.WATER_OFFSET + ShaderWaterHeight.offset();
            int dim = brick.dim;

            double[] c00 = SableCompat.transformPlotToGlobal(subLevel, brick.pos.x,           flatBy, brick.pos.z,           partialTick);
            double[] c01 = SableCompat.transformPlotToGlobal(subLevel, brick.pos.x,           flatBy, brick.pos.z + dim,     partialTick);
            double[] c11 = SableCompat.transformPlotToGlobal(subLevel, brick.pos.x + dim,     flatBy, brick.pos.z + dim,     partialTick);
            double[] c10 = SableCompat.transformPlotToGlobal(subLevel, brick.pos.x + dim,     flatBy, brick.pos.z,           partialTick);

            float y00 = sableseas$cornerY(level, brick, c00[0], c00[2], gameTime, partialTick);
            float y01 = sableseas$cornerY(level, brick, c01[0], c01[2], gameTime, partialTick);
            float y11 = sableseas$cornerY(level, brick, c11[0], c11[2], gameTime, partialTick);
            float y10 = sableseas$cornerY(level, brick, c10[0], c10[2], gameTime, partialTick);

            buffer.addVertex(matrix, (float)(c00[0] - cx), y00 - (float)cy, (float)(c00[2] - cz))
                    .setColor(1f, 1f, 1f, 1f).setUv(0, 0);
            buffer.addVertex(matrix, (float)(c01[0] - cx), y01 - (float)cy, (float)(c01[2] - cz))
                    .setColor(1f, 1f, 1f, 1f).setUv(0, 1);
            buffer.addVertex(matrix, (float)(c11[0] - cx), y11 - (float)cy, (float)(c11[2] - cz))
                    .setColor(1f, 1f, 1f, 1f).setUv(1, 1);
            buffer.addVertex(matrix, (float)(c10[0] - cx), y10 - (float)cy, (float)(c10[2] - cz))
                    .setColor(1f, 1f, 1f, 1f).setUv(1, 0);

        } else {
            // ── Standard (Overworld ocean) branch: 2m grid hugging dynamic 3D wave curvature ──
            int dim = brick.dim;
            int steps = Math.min(8, Math.max(1, dim / 2));
            double stepSize = (double) dim / steps;
            double invSteps = 1.0 / steps;
            float wakeOffset = 0.20f + ShaderWaterHeight.offset();
            HullInteriorQuery.RenderHulls hulls = OceanRenderer.wakeRenderHulls(level, partialTick);

            for (int ix = 0; ix < steps; ix++) {
                double u0 = ix * invSteps;
                double u1 = (ix + 1) * invSteps;
                double x0 = brick.pos.x + ix * stepSize;
                double x1 = brick.pos.x + (ix + 1) * stepSize;
                float rx0 = (float) (x0 - cx);
                float rx1 = (float) (x1 - cx);

                for (int iz = 0; iz < steps; iz++) {
                    double v0 = iz * invSteps;
                    double v1 = (iz + 1) * invSteps;
                    double z0 = brick.pos.z + iz * stepSize;
                    double z1 = brick.pos.z + (iz + 1) * stepSize;
                    float rz0 = (float) (z0 - cz);
                    float rz1 = (float) (z1 - cz);

                    float y00 = sableseas$cornerY(level, brick, x0, z0, gameTime, partialTick);
                    float y01 = sableseas$cornerY(level, brick, x0, z1, gameTime, partialTick);
                    float y11 = sableseas$cornerY(level, brick, x1, z1, gameTime, partialTick);
                    float y10 = sableseas$cornerY(level, brick, x1, z0, gameTime, partialTick);

                    if (!hulls.isEmpty() && level.dimension() == Level.OVERWORLD) {
                        HullSurfaceMask mask = SABLESEAS$HULL_MASK;
                        mask.sample(hulls, x0, x1, z0, z1,
                                y00 - wakeOffset, y01 - wakeOffset, y11 - wakeOffset, y10 - wakeOffset);
                        mask.includeRaisedSurface(wakeOffset);
                        if (mask.isEmpty()) continue;
                        if (!mask.isFull()) {
                            HullQuadClip clip = mask.clip();
                            for (int polygon = 0; polygon < clip.polygonCount(); polygon++) {
                                float a = clip.u(polygon, 0), b = clip.v(polygon, 0);
                                for (int i = 1; i + 1 < clip.vertexCount(polygon); i++) {
                                    float c = clip.u(polygon, i), d = clip.v(polygon, i);
                                    float e = clip.u(polygon, i + 1), f = clip.v(polygon, i + 1);
                                    sableseas$wakeVertex(buffer, matrix, rx0, rx1, rz0, rz1, y00, y01, y11, y10, cy, u0, v0, invSteps, a, b);
                                    sableseas$wakeVertex(buffer, matrix, rx0, rx1, rz0, rz1, y00, y01, y11, y10, cy, u0, v0, invSteps, c, d);
                                    sableseas$wakeVertex(buffer, matrix, rx0, rx1, rz0, rz1, y00, y01, y11, y10, cy, u0, v0, invSteps, e, f);
                                    sableseas$wakeVertex(buffer, matrix, rx0, rx1, rz0, rz1, y00, y01, y11, y10, cy, u0, v0, invSteps, e, f);
                                }
                            }
                            continue;
                        }
                    }

                    buffer.addVertex(matrix, rx0, y00 - (float) cy, rz0).setColor(1f, 1f, 1f, 1f).setUv((float) u0, (float) v0);
                    buffer.addVertex(matrix, rx0, y01 - (float) cy, rz1).setColor(1f, 1f, 1f, 1f).setUv((float) u0, (float) v1);
                    buffer.addVertex(matrix, rx1, y11 - (float) cy, rz1).setColor(1f, 1f, 1f, 1f).setUv((float) u1, (float) v1);
                    buffer.addVertex(matrix, rx1, y10 - (float) cy, rz0).setColor(1f, 1f, 1f, 1f).setUv((float) u1, (float) v0);
                }
            }
        }

        com.mojang.blaze3d.vertex.MeshData mesh = buffer.build();
        if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
        }
        RenderSystem.enableCull();
    }

    @Unique
    private static void sableseas$wakeVertex(BufferBuilder buffer, Matrix4f matrix,
            float x0, float x1, float z0, float z1, float y00, float y01, float y11, float y10,
            double camY, double u0, double v0, double uvStep, float u, float v) {
        buffer.addVertex(matrix, x0 + (x1 - x0) * u,
                        HullSurfaceMask.interpolate(y00, y01, y11, y10, u, v) - (float) camY,
                        z0 + (z1 - z0) * v)
                .setColor(1f, 1f, 1f, 1f)
                .setUv((float) (u0 + u * uvStep), (float) (v0 + v * uvStep));
    }
}
