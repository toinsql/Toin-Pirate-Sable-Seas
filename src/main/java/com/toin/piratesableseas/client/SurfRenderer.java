package com.toin.piratesableseas.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.RegionalSea;
import com.toin.piratesableseas.surf.*;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/**
 * Draws the surf over the finished ocean: the skin of each crest joins the water, then come the foam,
 * the wet ground and the sheet of water that runs up the beach. A shader pack gets the skin as water
 * and the rest on top of its final image, the way the mod's ocean foam already does it.
 */
final class SurfRenderer {
    private static final ResourceLocation SOURCE = ResourceLocation.fromNamespaceAndPath("sableseas", "textures/surf/foam.png");
    private static final ResourceLocation FOAM = ResourceLocation.fromNamespaceAndPath("sableseas", "dynamic/surf_foam");
    private static ShaderInstance foamShader, shoreShader;
    private static CardTexture foamTexture;
    private static boolean broken;

    static final SurfTrain TRAIN = new SurfTrain();
    static final SurfMesher MESHER = new SurfMesher();
    private static final Matrix4f clip = new Matrix4f(), view = new Matrix4f(), projection = new Matrix4f();
    private static final FrustumIntersection frustum = new FrustumIntersection();
    private static final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private static final Matrix4f ages = new Matrix4f(), heights = new Matrix4f(), seeds = new Matrix4f();
    private static final int[] frameLight = new int[SurfMesher.MAX_FRAMES];
    private static MultiBufferSource.BufferSource buffers;
    private static ClientLevel level;
    private static double camX, camY, camZ, rest;
    private static boolean late, waiting;
    private static float glow;
    private static float fogStart, fogEnd;
    private static final float[] fogColor = new float[4];
    /** Where the last frame was seen from, for the sounds. */
    static double eyeX, eyeY, eyeZ;
    /** Render thread time of the last frame, for the performance log. */
    static long meshNanos, drawNanos;

    private SurfRenderer() {}

    static void registerShaders(RegisterShadersEvent event) {
        try {
            var from = event.getResourceProvider();
            event.registerShader(new ShaderInstance(from, ResourceLocation.fromNamespaceAndPath("sableseas", "surf_foam"),
                    DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP), shader -> {
                foamShader = shader;
                if (foamTexture != null) Minecraft.getInstance().getTextureManager().release(FOAM);
                foamTexture = null;
                broken = false;
            });
            event.registerShader(new ShaderInstance(from, ResourceLocation.fromNamespaceAndPath("sableseas", "surf_shore"),
                    SurfShoreMesh.FORMAT), shader -> shoreShader = shader);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to load the surf shaders", e);
        }
    }

    private static final class Material extends RenderType {
        private Material() {
            super("unused", DefaultVertexFormat.BLOCK, VertexFormat.Mode.QUADS, 256, false, false, () -> {}, () -> {});
        }

        static final RenderType FOAM_ON_WATER = RenderType.create("sableseas_surf_foam", DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,
                VertexFormat.Mode.QUADS, 262144, false, false, RenderType.CompositeState.builder()
                        .setShaderState(new ShaderStateShard(() -> foamShader))
                        .setTextureState(new TextureStateShard(FOAM, true, true))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setLightmapState(LIGHTMAP)
                        .setDepthTestState(LEQUAL_DEPTH_TEST)
                        .setCullState(NO_CULL)
                        .setLayeringState(POLYGON_OFFSET_LAYERING)
                        .setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false));
    }

    private static MultiBufferSource.BufferSource buffers() {
        if (buffers == null) {
            var fixed = new LinkedHashMap<RenderType, ByteBufferBuilder>();
            fixed.put(OceanWaterRenderType.get(), new ByteBufferBuilder(262144));
            fixed.put(RenderType.translucent(), new ByteBufferBuilder(262144));
            fixed.put(Material.FOAM_ON_WATER, new ByteBufferBuilder(262144));
            buffers = MultiBufferSource.immediateWithBuffers(fixed, new ByteBufferBuilder(256));
        }
        return buffers;
    }

    /** The pattern carries four masks in its channels, so it needs smooth mipmaps of its own. */
    private static boolean texture() {
        if (foamTexture != null) return true;
        if (broken) return false;
        var mc = Minecraft.getInstance();
        try (var stream = mc.getResourceManager().open(SOURCE)) {
            foamTexture = new CardTexture(NativeImage.read(stream), true);
            mc.getTextureManager().register(FOAM, foamTexture);
            return true;
        } catch (IOException e) {
            com.mojang.logging.LogUtils.getLogger().error("No surf foam texture", e);
            broken = true;
            return false;
        }
    }

    /** A finished mesh left on the card, drawn again from where the eye is now. */
    private static final class Kept {
        private com.mojang.blaze3d.vertex.VertexBuffer buffer;
        private RenderType type;
        private final Matrix4f at = new Matrix4f();
        boolean live;

        void take(MultiBufferSource.BufferSource from, RenderType type) {
            var open = from.startedBuilders.remove(type);
            var mesh = open == null ? null : open.build();
            this.type = type;
            live = mesh != null;
            if (!live) return;
            if (buffer == null) buffer = new com.mojang.blaze3d.vertex.VertexBuffer(com.mojang.blaze3d.vertex.VertexBuffer.Usage.DYNAMIC);
            buffer.bind();
            buffer.upload(mesh);
            draw(RenderSystem.getModelViewMatrix());
        }

        void draw(Matrix4f at) {
            if (!live) return;
            type.setupRenderState();
            buffer.bind();
            buffer.drawWithShader(at, RenderSystem.getProjectionMatrix(), RenderSystem.getShader());
            com.mojang.blaze3d.vertex.VertexBuffer.unbind();
            type.clearRenderState();
        }
    }
    private static final Kept SKIN = new Kept(), FLAT = new Kept();
    /**
     * Building and sending the whole surf is a cost of every frame. Below some sixty frames a second one mesh serves two or three of them. The
     * lighter profiles start at some ninety: a wave built thirty or more times a second and seen from the right place looks the same.
     */
    private static float tiredAt() { return Quality.chosen().surf() <= 96 ? 11 : 17.6f; }
    private static boolean tired, keeping, again;
    private static int repeats;
    private static long lastFrame, builtAt;
    private static float mean, yaw, pitch;
    private static Object builtFor;

    private static void pace() {
        long now = System.nanoTime();
        float ms = (now - lastFrame) / 1e6f;
        lastFrame = now;
        if (ms > 0 && ms < 400) mean += (ms - mean) * Math.min(0.4f, ms / 500);
        tired = SurfConfig.plain() || mean > (tired ? tiredAt() - 1.5f : tiredAt());
    }

    private static boolean serves(net.minecraft.client.Camera camera) {
        if (!tired || !keeping || builtFor != level) return false;
        boolean plain = SurfConfig.plain();
        if (!plain && repeats > (mean > 30 ? 1 : 0)) return false;
        float turn = plain ? 15 : 6.5f;
        double dx = camX - eyeX, dy = camY - eyeY, dz = camZ - eyeZ;
        return dx * dx + dy * dy + dz * dz < 2.3 && (System.nanoTime() - builtAt) / 1e6f < (plain ? 125 : Math.clamp(2.3f * mean, 60, 200))
                && Math.abs(net.minecraft.util.Mth.wrapDegrees(camera.getYRot() - yaw)) < turn && Math.abs(camera.getXRot() - pitch) < turn;
    }

    private static void empty() {
        MESHER.clear();
        keeping = again = false;
    }

    static void render(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            flushSkin();
            if (!late) return;
            late = false;
            var stack = RenderSystem.getModelViewStack();
            stack.pushMatrix().mul(event.getModelViewMatrix());
            RenderSystem.applyModelViewMatrix();
            float start = RenderSystem.getShaderFogStart(), end = RenderSystem.getShaderFogEnd();
            float[] color = RenderSystem.getShaderFogColor().clone();
            RenderSystem.setShaderFogStart(fogStart);
            RenderSystem.setShaderFogEnd(fogEnd);
            RenderSystem.setShaderFogColor(fogColor[0], fogColor[1], fogColor[2], fogColor[3]);
            try {
                overlays();
            } finally {
                RenderSystem.setShaderFogStart(start);
                RenderSystem.setShaderFogEnd(end);
                RenderSystem.setShaderFogColor(color[0], color[1], color[2], color[3]);
                stack.popMatrix();
                RenderSystem.applyModelViewMatrix();
            }
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || IrisCompat.isShadowPass()) return;
        late = false;
        pace();
        level = SurfWorld.level();
        var mc = Minecraft.getInstance();
        if (level == null || level != mc.level || SurfWorld.FIELD.tiles().isEmpty() || foamShader == null || shoreShader == null || !texture()) { empty(); return; }
        var eye = event.getCamera().getPosition();
        int sea = SurfWorld.sea();
        // The limits of the ocean itself: with no sea drawn there is nothing to ride on.
        if (eye.y < sea - 30 || eye.y > sea + 100 || WaterRenderVisibility.forStage(event, level).sealedBelowSea(sea - 1)) { empty(); return; }
        long gameTime = level.getGameTime();
        boolean pack = IrisCompat.isShaderPackActive(gameTime);
        if (pack && !OceanRenderer.oceanBatchOpen()) { empty(); return; }

        long started = System.nanoTime(), sent = 0;
        camX = eye.x;
        camY = eye.y;
        camZ = eye.z;
        rest = GerstnerOcean.getRestSurfaceHeight() + 0.015;
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
        view.set(event.getModelViewMatrix());
        projection.set(event.getProjectionMatrix());
        aim(gameTime + (double) partial);
        glow = SurfConfig.glow() ? nightGlow(level.getMoonPhase(), Math.cos(level.getTimeOfDay(partial) * 2 * Math.PI)) : 0;
        var camera = event.getCamera();
        if (!pack && serves(camera)) {
            frustum.set(clip.set(projection).mul(view));
            double dx = eyeX - camX, dy = eyeY - camY, dz = eyeZ - camZ;
            var at = new Matrix4f(RenderSystem.getModelViewMatrix()).translate((float) dx, (float) dy, (float) dz);
            SKIN.draw(at);
            FLAT.at.set(at);
            again = true;
            repeats++;
            overlays();
            meshNanos = 0;
            drawNanos = System.nanoTime() - started;
            return;
        }
        eyeX = camX;
        eyeY = camY;
        eyeZ = camZ;
        repeats = 0;
        keeping = tired && !pack;
        SKIN.live = FLAT.live = again = false;
        builtFor = level;
        builtAt = started;
        yaw = camera.getYRot();
        pitch = camera.getXRot();
        // A mesh that will serve the next frames too needs a margin, or the edge of the picture opens as the eye turns.
        clip.set(projection).mul(view);
        boolean simple = SurfConfig.plain();
        float margin = simple ? 0.55f : 0.74f;
        frustum.set(keeping ? clip.scaleLocal(margin, margin, 1) : clip);
        MESHER.coarse = simple ? 2 : 0;
        MESHER.build(SurfWorld.FIELD, TRAIN, camX, camY, camZ, SurfConfig.distance(), sea, SEA, HIDDEN);

        var hulls = HullInteriorQuery.renderHulls(level, partial);
        light();
        paint();
        var pose = event.getPoseStack().last().pose();
        plain = (pose.properties() & Matrix4f.PROPERTY_IDENTITY) != 0;
        if (MESHER.slices > 0) {
            if (pack) {
                // Opened first: Iris only picks its wider vertex layout while the switch below is untouched.
                var water = buffers().getBuffer(RenderType.translucent());
                boolean flat = IrisCompat.disableFaceNormalOverwrite();
                try {
                    skin(water, pose, hulls, gameTime);
                    waiting = true;
                } finally {
                    IrisCompat.restoreFaceNormalOverwrite(flat);
                }
            } else {
                skin(buffers().getBuffer(OceanWaterRenderType.get()), pose, hulls, -1);
                long filled = System.nanoTime();
                if (keeping) SKIN.take(buffers(), OceanWaterRenderType.get());
                else buffers().endBatch(OceanWaterRenderType.get());
                sent = System.nanoTime() - filled;
            }
        }
        sway = pack ? PACK_SWAY : 0;
        foam(buffers().getBuffer(Material.FOAM_ON_WATER), pose, hulls);
        long meshed = System.nanoTime();
        meshNanos = meshed - started - sent;
        if (pack) {
            fogStart = RenderSystem.getShaderFogStart();
            fogEnd = RenderSystem.getShaderFogEnd();
            System.arraycopy(RenderSystem.getShaderFogColor(), 0, fogColor, 0, 4);
            late = true;
        } else {
            overlays();
        }
        drawNanos = System.nanoTime() - meshed + sent;
    }

    /** The skin under a shader pack, called by the ocean as soon as its own water is down. Sorted together, either could hide the other. */
    static void flushSkin() {
        if (!waiting) return;
        waiting = false;
        buffers().endBatch(RenderType.translucent());
    }

    /** The waves of this instant. They depend on the world's clock, wind and weather alone. */
    static void aim(double tick) {
        var wind = RegionalSea.config(camX, camZ);
        double height = SurfTrain.offshore(wind.heightScale(), wind.windSpeed(), GerstnerOcean.getWeatherIntensity()) * SurfConfig.height();
        TRAIN.set(tick / GerstnerOcean.TICKS_PER_SECOND, height, -wind.windDirX(), -wind.windDirZ());
        TRAIN.lift(level, camX, camZ);
    }

    /** On the three darkest nights of the moon the breaking water lights up. */
    static float nightGlow(int moon, double sun) {
        double phase = moon == 4 ? 1 : moon == 3 || moon == 5 ? 0.6 : 0;
        return (float) (phase * SurfMath.smooth(0.02, -0.28, sun));
    }

    private static final SurfMesher.Sea SEA = (x, z) -> {
        double height = OceanRenderer.displayedSurfaceHeight(level, x, z);
        return height == height ? height : rest;
    };
    private static final SurfMesher.Cull HIDDEN = (x0, y0, z0, x1, y1, z1) ->
            !frustum.testAab((float) x0, (float) y0, (float) z0, (float) x1, (float) y1, (float) z1);

    private static void light() {
        int sea = SurfWorld.sea();
        long last = Long.MIN_VALUE;
        int light = 0;
        for (int f = 0; f < MESHER.frames; f++) {
            pos.set(camX + MESHER.frameX[f], sea, camZ + MESHER.frameZ[f]);
            long here = pos.asLong();
            if (here != last) light = LevelRenderer.getLightColor(level, pos);
            last = here;
            frameLight[f] = light;
        }
    }

    /** True for a point of the sea that lies inside a ship and must stay dry. */
    private static boolean aboard(HullInteriorQuery.RenderHulls hulls, double x, double y, double z) {
        return hulls.waterView(camX + x, camY + y, camZ + z) != null;
    }

    private static boolean nearHull(HullInteriorQuery.RenderHulls hulls, double x, double z, double reach) {
        return !hulls.isEmpty() && hulls.mayClip(camX + x - reach, camX + x + reach, camZ + z - reach, camZ + z + reach);
    }

    /** Colour of the water and of the foam at each point of the cross-sections, shared by the faces around it. */
    private static final int[] tint = new int[SurfMesher.MAX_FRAMES * SurfMesher.P], coat = new int[tint.length];
    /** Nothing but a translation by zero in the pose, which is the usual case and saves turning every vertex. */
    private static boolean plain;

    private static void paint() {
        var m = MESHER;
        for (int f = 0; f < m.frames; f++) {
            int rgb = OceanRenderer.sampleWaterColor((float) (camX + m.frameX[f]), (float) (camZ + m.frameZ[f]));
            float red = (rgb >> 16 & 255) / 255f, green = (rgb >> 8 & 255) / 255f, blue = (rgb & 255) / 255f;
            for (int p : SurfMesher.SKIN[m.frameDetail[f]]) {
                int i = f * SurfMesher.P + p;
                float x = m.x[i], y = m.y[i], z = m.z[i], d = (float) Math.sqrt(x * x + z * z);
                float sky = Math.min(1, d / (d + Math.abs(y) * 2.2f + 0.8f)), glow = m.glow[i] * 0.6f, shade = m.shade[i];
                float r = OceanMeshMath.balanceWaterColor(red, 0.20f, 0.45f, sky);
                float g = OceanMeshMath.balanceWaterColor(green, 0.32f, 0.60f, sky);
                float b = OceanMeshMath.balanceWaterColor(blue, 0.45f, 0.85f, sky);
                tint[i] = FastColor.ARGB32.color(tone((0.62f + sky * 0.27f) * m.alpha[i]), tone((r + (0.50f - r) * glow) * shade),
                        tone((g + (0.92f - g) * glow) * shade), tone((b + (0.90f - b) * glow) * shade));
                float density = m.foam[i] * Math.min(1, m.alpha[i] * 1.2f + 0.1f * m.foam[i]);
                coat[i] = FastColor.ARGB32.color(tone(density), tone(m.glow[i] * m.alpha[i]), tone(shade), 0);
            }
        }
    }

    /** Faces turned to the eye, kept back until the far sides of all waves are down. */
    private static final int[] nearSlice = new int[SurfMesher.MAX_SLICES * SurfMesher.P];
    private static final byte[] nearPoint = new byte[nearSlice.length];
    private static final float[] nearNormal = new float[nearSlice.length * 3];
    private static int near;

    /**
     * The moving water of each crest, in the colours the ocean uses around it. First the sides that face away and
     * then the ones in front of them: in any other order the far side shows through in some places and not in others,
     * and a wave seen from the water grows a row of teeth.
     */
    private static void skin(VertexConsumer out, Matrix4f pose, HullInteriorQuery.RenderHulls hulls, long gameTime) {
        var m = MESHER;
        TextureAtlasSprite water = Minecraft.getInstance().getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS)
                .getSprite(ResourceLocation.withDefaultNamespace("block/water_still"));
        Object iris = gameTime < 0 ? null : IrisCompat.findBlockSensitiveBuilder(out);
        int block = iris == null ? 0 : IrisCompat.getWaterBlockId(gameTime);
        // Some packs give all water the same alpha, so its thin edges stay out of theirs.
        float thin = gameTime >= 0 ? 0.35f : 0.02f;
        near = 0;
        for (int s = 0; s < m.slices; s++) {
            int a = m.sliceA[s], b = m.sliceB[s];
            int[] points = SurfMesher.SKIN[m.sliceDetail[s]];
            boolean hull = nearHull(hulls, m.frameX[a], m.frameZ[a], 5);
            if (iris != null) enter(iris, block, a);
            for (int k = 1; k < points.length; k++) {
                int i0 = a * SurfMesher.P + points[k - 1], i1 = b * SurfMesher.P + points[k - 1];
                int i2 = b * SurfMesher.P + points[k], i3 = a * SurfMesher.P + points[k];
                if (m.alpha[i0] + m.alpha[i1] + m.alpha[i2] + m.alpha[i3] < thin) continue;
                if (hull && (aboard(hulls, m.x[i0], m.y[i0], m.z[i0]) || aboard(hulls, m.x[i2], m.y[i2], m.z[i2]))) continue;
                // Normal of the face, up and out of the water.
                float ex = m.x[i2] - m.x[i0], ey = m.y[i2] - m.y[i0], ez = m.z[i2] - m.z[i0];
                float fx = m.x[i3] - m.x[i1], fy = m.y[i3] - m.y[i1], fz = m.z[i3] - m.z[i1];
                float nx = ey * fz - ez * fy, ny = ez * fx - ex * fz, nz = ex * fy - ey * fx;
                // The mesher keeps one winding, with this vector into the water. The eye is at the origin.
                boolean facing = nx * m.x[i0] + ny * m.y[i0] + nz * m.z[i0] >= 0;
                float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                float flip = length < 1e-6f ? 0 : (ny < 0 ? -1 : 1) / length;
                nx *= flip;
                ny *= flip;
                nz *= flip;
                if (facing) {
                    nearSlice[near] = s;
                    nearPoint[near] = (byte) k;
                    nearNormal[near * 3] = nx;
                    nearNormal[near * 3 + 1] = ny;
                    nearNormal[near++ * 3 + 2] = nz;
                } else {
                    face(out, pose, water, a, b, points[k - 1], points[k], nx, ny, nz);
                }
            }
            if (iris != null) IrisCompat.endWaterBlock(iris);
        }
        for (int n = 0, last = -1; n < near; n++) {
            int s = nearSlice[n], a = m.sliceA[s];
            int[] points = SurfMesher.SKIN[m.sliceDetail[s]];
            if (iris != null && s != last) {
                if (last >= 0) IrisCompat.endWaterBlock(iris);
                enter(iris, block, a);
            }
            last = s;
            face(out, pose, water, a, m.sliceB[s], points[nearPoint[n] - 1], points[nearPoint[n]], nearNormal[n * 3], nearNormal[n * 3 + 1], nearNormal[n * 3 + 2]);
        }
        if (iris != null && near > 0) IrisCompat.endWaterBlock(iris);
    }

    private static void enter(Object iris, int block, int frame) {
        IrisCompat.beginWaterBlock(iris, block, (int) Math.floor(MESHER.frameX[frame]),
                (int) Math.floor(MESHER.y[frame * SurfMesher.P]), (int) Math.floor(MESHER.frameZ[frame]));
    }

    private static void face(VertexConsumer out, Matrix4f pose, TextureAtlasSprite water, int a, int b, int from, int to, float nx, float ny, float nz) {
        float u0 = water.getU0(), u1 = water.getU1(), v0 = water.getV0(), dv = water.getV1() - v0;
        float t = v0 + dv * ((from & 7) / 8f), end = t + dv * Math.min(to - from, 8 - (from & 7)) / 8f;
        water(out, pose, a * SurfMesher.P + from, u0, t, frameLight[a], nx, ny, nz);
        water(out, pose, b * SurfMesher.P + from, u1, t, frameLight[b], nx, ny, nz);
        water(out, pose, b * SurfMesher.P + to, u1, end, frameLight[b], nx, ny, nz);
        water(out, pose, a * SurfMesher.P + to, u0, end, frameLight[a], nx, ny, nz);
    }

    private static void water(VertexConsumer out, Matrix4f pose, int i, float u, float v, int light, float nx, float ny, float nz) {
        var m = MESHER;
        if (plain) out.addVertex(m.x[i], m.y[i], m.z[i], tint[i], u, v, OverlayTexture.NO_OVERLAY, light, nx, ny, nz);
        else out.addVertex(pose, m.x[i], m.y[i], m.z[i]).setColor(tint[i]).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
    }

    private static int tone(float v) {
        return v <= 0 ? 0 : v >= 1 ? 255 : (int) (v * 255 + 0.5f);
    }

    private static void foam(VertexConsumer out, Matrix4f pose, HullInteriorQuery.RenderHulls hulls) {
        var m = MESHER;
        int open = LevelRenderer.getLightColor(level, pos.set(camX, SurfWorld.sea() + 1, camZ));
        long last = Long.MIN_VALUE;
        for (int q = 0; q < m.quads; q++) {
            int i = q * 4;
            if (nearHull(hulls, m.foamX[i], m.foamZ[i], 4) && aboard(hulls, m.foamX[i], m.foamY[i], m.foamZ[i])) continue;
            // One light for each square of four blocks is enough for foam that lies flat.
            int bx = (int) Math.floor(camX + m.foamX[i] + 0.5), bz = (int) Math.floor(camZ + m.foamZ[i] + 0.5);
            long here = BlockPos.asLong(bx >> 2, 0, bz >> 2);
            if (here != last) open = LevelRenderer.getLightColor(level, pos.set(bx, SurfWorld.sea(), bz));
            last = here;
            for (int k = i; k < i + 4; k++) closer(out, pose, m.foamX[k], m.foamY[k] + 0.02f, m.foamZ[k])
                    .setColor(FastColor.ARGB32.color(tone(m.foamA[k]), 0, 255, 0))
                    .setUv(m.foamU[k], m.foamV[k]).setLight(open);
        }
        if (SurfConfig.spray()) for (int k = 0; k < m.sprays * 4; k++) at(out, pose, m.sprayX[k], m.sprayY[k], m.sprayZ[k])
                .setColor(FastColor.ARGB32.color(tone(m.sprayA[k]), 0, 255, 255)).setUv(m.sprayU[k], m.sprayV[k]).setLight(open);
        for (int s = 0; s < m.slices; s++) {
            int a = m.sliceA[s], b = m.sliceB[s];
            if (m.framePose[a] < 0.4f && m.framePose[b] < 0.4f) continue;
            int[] points = SurfMesher.SKIN[m.sliceDetail[s]];
            boolean hull = nearHull(hulls, m.frameX[a], m.frameZ[a], 5);
            for (int k = 1; k < points.length; k++) {
                int i0 = a * SurfMesher.P + points[k - 1], i1 = b * SurfMesher.P + points[k - 1];
                int i2 = b * SurfMesher.P + points[k], i3 = a * SurfMesher.P + points[k];
                if (m.foam[i0] + m.foam[i1] + m.foam[i2] + m.foam[i3] < 0.03f) continue;
                if (hull && (aboard(hulls, m.x[i0], m.y[i0], m.z[i0]) || aboard(hulls, m.x[i2], m.y[i2], m.z[i2]))) continue;
                onSkin(out, pose, i0, frameLight[a]);
                onSkin(out, pose, i1, frameLight[b]);
                onSkin(out, pose, i2, frameLight[b]);
                onSkin(out, pose, i3, frameLight[a]);
            }
            if (m.sliceDetail[s] > 1 || hull || !SurfConfig.spray()) continue;
            for (int part = 0; part < 2; part++) for (int k = 1; k < SurfMesher.VEIL; k++) {
                int i0 = (a * 2 + part) * SurfMesher.VEIL + k - 1, i1 = (b * 2 + part) * SurfMesher.VEIL + k - 1;
                if (m.veilA[i0] + m.veilA[i1] < 0.03f) continue;
                mist(out, pose, i0, frameLight[a]);
                mist(out, pose, i1, frameLight[b]);
                mist(out, pose, i1 + 1, frameLight[b]);
                mist(out, pose, i0 + 1, frameLight[a]);
            }
        }
    }

    /** Pulled straight towards the eye, so it covers exactly the same pixels in front of the water. */
    private static VertexConsumer closer(VertexConsumer out, Matrix4f pose, float x, float y, float z) {
        float k = 0.998f;
        if (sway > 0) k = Math.max(0.6f, k - sway / (float) Math.sqrt(x * x + y * y + z * z + 0.01f));
        return at(out, pose, x * k, y * k, z * k);
    }

    private static VertexConsumer at(VertexConsumer out, Matrix4f pose, float x, float y, float z) {
        return plain ? out.addVertex(x, y, z) : out.addVertex(pose, x, y, z);
    }

    /** Shader packs rock the water they draw by a fraction of a block, and the foam would sink into it. */
    private static final float PACK_SWAY = 0.3f;
    private static float sway;

    private static void onSkin(VertexConsumer out, Matrix4f pose, int i, int light) {
        var m = MESHER;
        closer(out, pose, m.x[i], m.y[i], m.z[i])
                .setColor(coat[i])
                .setUv(m.u[i], m.v[i]).setLight(light);
    }

    private static void mist(VertexConsumer out, Matrix4f pose, int i, int light) {
        var m = MESHER;
        at(out, pose, m.veilX[i], m.veilY[i], m.veilZ[i])
                .setColor(FastColor.ARGB32.color(tone(m.veilA[i]), 0, 255, 255))
                .setUv(m.veilU[i], m.veilV[i]).setLight(light);
    }

    private static void overlays() {
        // Patterns drift by whole repeats in a thousand seconds, so the clock can wrap there.
        float time = (float) (TRAIN.seconds % 1000);
        foamShader.safeGetUniform("SurfTime").set(time);
        foamShader.safeGetUniform("NightGlow").set(glow);
        if (again) FLAT.draw(FLAT.at);
        else if (keeping) FLAT.take(buffers(), Material.FOAM_ON_WATER);
        else buffers().endBatch(Material.FOAM_ON_WATER);
        if (SurfConfig.wetGround()) shore(time);
    }

    private static void shore(float time) {
        var mc = Minecraft.getInstance();
        boolean ready = false;
        double distance = SurfConfig.distance();
        int sea = SurfWorld.sea();
        for (var slot : SurfWorld.SLOTS.values()) {
            var mesh = slot.shore;
            if (mesh == null) continue;
            double x = slot.x - camX, z = slot.z - camZ, dx = Math.max(0, Math.max(x, -x - SurfTile.SIZE)), dz = Math.max(0, Math.max(z, -z - SurfTile.SIZE));
            if (dx * dx + dz * dz > distance * distance) continue;
            if (HIDDEN.hidden(x, sea - 1 - camY, z, x + SurfTile.SIZE, sea + mesh.top + 1 - camY, z + SurfTile.SIZE)) continue;
            if (!ready) {
                ready = true;
                waves();
                prepare(mc, time);
            }
            shoreShader.safeGetUniform("Origin").set((float) x, (float) (sea - camY), (float) z);
            shoreShader.safeGetUniform("World").set((float) Math.floorMod(slot.x, SurfMesher.WRAP), 0f, (float) Math.floorMod(slot.z, SurfMesher.WRAP));
            shoreShader.safeGetUniform("Phase").set(turn(slot.x * 0.083 + slot.z * 0.047), turn(slot.z * 0.091 - slot.x * 0.039), turn((slot.x + slot.z) * 0.23));
            mesh.buffer.bind();
            mesh.buffer.drawWithShader(view, projection, shoreShader);
        }
        if (!ready) return;
        VertexBuffer.unbind();
        RenderSystem.polygonOffset(0, 0);
        RenderSystem.disablePolygonOffset();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();
        mc.gameRenderer.lightTexture().turnOffLightLayer();
    }

    private static float turn(double phase) {
        return (float) Math.IEEEremainder(phase, 2 * Math.PI);
    }

    private static final float[] cells = new float[16];

    private static void waves() {
        for (int k = 0; k < 3; k++) {
            var from = k == 0 ? TRAIN.age : k == 1 ? TRAIN.height : TRAIN.seed;
            for (int i = 0; i < SurfTrain.SLOTS; i++) cells[i] = (float) from[i];
            (k == 0 ? ages : k == 1 ? heights : seeds).set(cells);
        }
    }

    private static void prepare(Minecraft mc, float time) {
        mc.gameRenderer.lightTexture().turnOnLightLayer();
        RenderSystem.setShaderTexture(0, FOAM);
        RenderSystem.setShaderTexture(1, TextureAtlas.LOCATION_BLOCKS);
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enablePolygonOffset();
        RenderSystem.polygonOffset(-1, -10);
        var shader = shoreShader;
        shader.safeGetUniform("SurfTime").set(time);
        shader.safeGetUniform("NightGlow").set(glow);
        shader.safeGetUniform("WaveAge").set(ages);
        shader.safeGetUniform("WaveHeight").set(heights);
        shader.safeGetUniform("WaveSeed").set(seeds);
        shader.safeGetUniform("Swell").set((float) TRAIN.swellX, (float) TRAIN.swellZ, 0f);
        int rgb = OceanRenderer.sampleWaterColor((float) camX, (float) camZ);
        shader.safeGetUniform("WaterTint").set(OceanMeshMath.balanceWaterColor((rgb >> 16 & 255) / 255f, 0.20f, 0.45f, 0.4f),
                OceanMeshMath.balanceWaterColor((rgb >> 8 & 255) / 255f, 0.32f, 0.60f, 0.4f),
                OceanMeshMath.balanceWaterColor((rgb & 255) / 255f, 0.45f, 0.85f, 0.4f), 1f);
        var sky = level.getSkyColor(mc.gameRenderer.getMainCamera().getPosition(), mc.getTimer().getGameTimeDeltaPartialTick(false));
        // Half zenith, half horizon: what a puddle shows at a low angle.
        float[] fog = RenderSystem.getShaderFogColor();
        shader.safeGetUniform("SkyTint").set((float) (sky.x + fog[0]) / 2, (float) (sky.y + fog[1]) / 2, (float) (sky.z + fog[2]) / 2, 1f);
    }
}
