package com.toin.piratesableseas.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.toin.piratesableseas.hull.HullInteriorMap;
import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.lwjgl.opengl.GL30;

import java.io.IOException;
import java.io.UncheckedIOException;

/** Depth-based water absorption seen from dry hulls, composited before first-person hands. */
public final class MarineViewRenderer {
    private static final int GRID = 33;
    private static final int SPACING = 4;
    private static ShaderInstance shader;
    private static RenderTarget scene, oceanDepth;
    private static DynamicTexture boxes, waves;
    private static HullInteriorMap uploadedMap;
    private static java.util.List<HullInteriorMap.Box> uploadedGlass;
    private static int glassCount;
    private record GlassShapes(long revision, long chunks, int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ, java.util.List<HullInteriorMap.Box> boxes) {}
    private static final java.util.Map<Object, GlassShapes> glassCache = new java.util.WeakHashMap<>();
    private static ClientLevel sampledLevel;
    private static long sampledTick = Long.MIN_VALUE;
    private static int gridX, gridZ;
    private static boolean captured;
    private static final Matrix4f inverseView = new Matrix4f();
    private static final Matrix4f toHull = new Matrix4f();
    private static final Quaternionf rotation = new Quaternionf();
    private static final BlockPos.MutableBlockPos samplePos = new BlockPos.MutableBlockPos();

    private MarineViewRenderer() {}

    public static void registerShader(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    ResourceLocation.fromNamespaceAndPath("sableseas", "marine_view"), DefaultVertexFormat.POSITION),
                    loaded -> {
                        shader = loaded;
                        glassCache.clear();
                        uploadedGlass = null;
                    });
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    public static void render(RenderLevelStageEvent event) {
        var stage = event.getStage();
        if (stage != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES
                && stage != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        Minecraft mc = Minecraft.getInstance();
        if (sampledLevel != null && sampledLevel != mc.level) release();
        if (mc.level == null || shader == null || mc.level.dimension() != Level.OVERWORLD) return;
        if (!Quality.now().windows()) { if (scene != null) release(); return; }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var camera = event.getCamera().getPosition();
        if (ShipWindowViewRenderer.handlesCamera(camera.y)) { captured = false; return; }
        if (camera.y > GerstnerOcean.getSeaLevel() + 96) {
            captured = false;
            return;
        }
        var view = HullInteriorQuery.renderHulls(mc.level, partial).waterView(camera.x, camera.y, camera.z);
        if (view == null) {
            captured = false;
            return;
        }
        uploadBoxes(view.map(), view.sublevel());
        if (glassCount == 0) { captured = false; return; }
        RenderTarget main = mc.getMainRenderTarget();
        int readFramebuffer = GL30.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int drawFramebuffer = GL30.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        if (scene == null || scene.width != main.width || scene.height != main.height) {
            if (scene != null) scene.destroyBuffers();
            if (oceanDepth != null) oceanDepth.destroyBuffers();
            scene = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
            oceanDepth = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
            captured = false;
        }
        if (stage == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            // Keep opaque depth separate from the ocean pass; neither includes glass.
            scene.copyDepthFrom(main);
            oceanDepth.copyDepthFrom(main);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFramebuffer);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
            captured = true;
            return;
        }
        if (!captured) return;
        captured = false;
        if (SdvMarineView.isActive()) return;
        sampleWaves(mc.level, camera.x, camera.z);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, scene.frameBufferId);
        GL30.glBlitFramebuffer(0, 0, main.width, main.height, 0, 0, main.width, main.height,
                GL30.GL_COLOR_BUFFER_BIT, GL30.GL_NEAREST);
        main.bindWrite(true);
        inverseView.set(event.getProjectionMatrix()).mul(event.getModelViewMatrix()).invert();
        rotation.set((float) -view.qx(), (float) -view.qy(), (float) -view.qz(), (float) view.qw());
        toHull.identity().scale((float) (1 / view.sx()), (float) (1 / view.sy()), (float) (1 / view.sz())).rotate(rotation);
        var biome = mc.level.getBiome(BlockPos.containing(camera)).value();
        int fog = biome.getWaterFogColor();
        int tint = biome.getWaterColor();
        float daylight = 0.18f + 0.82f * Math.max(0, (float) Math.cos(mc.level.getTimeOfDay(partial) * Math.PI * 2));
        shader.setSampler("SceneColor", scene.getColorTextureId());
        shader.setSampler("SceneDepth", scene.getDepthTextureId());
        shader.setSampler("OceanDepth", oceanDepth.getDepthTextureId());
        shader.setSampler("HullBoxes", boxes.getId());
        shader.setSampler("WaveField", waves.getId());
        shader.getUniform("InverseView").set(inverseView);
        shader.getUniform("ToHull").set(toHull);
        shader.getUniform("HullCamera").set((float) view.x(), (float) view.y(), (float) view.z());
        shader.getUniform("HullSize").set(view.map().maxX() - view.map().minX() + 1f,
                view.map().maxY() - view.map().minY() + 1f, view.map().maxZ() - view.map().minZ() + 1f);
        shader.getUniform("BoxCount").set(view.map().renderBoxes().size());
        shader.getUniform("GlassCount").set(glassCount);
        shader.getUniform("CameraPosition").set((float) camera.x, (float) camera.y, (float) camera.z);
        shader.getUniform("GridOrigin").set(gridX - (float) camera.x, gridZ - (float) camera.z);
        shader.getUniform("SeaLevel").set((float) GerstnerOcean.getSeaLevel());
        shader.getUniform("PartialTick").set(partial);
        // Eligibility comes from the managed hull; submersion is evaluated per ray.
        shader.getUniform("ViewDepth").set(1.0f);
        shader.getUniform("WaterColor").set(
                (((fog >> 16) & 255) * 0.8f + ((tint >> 16) & 255) * 0.2f) / 255f * daylight,
                (((fog >> 8) & 255) * 0.8f + ((tint >> 8) & 255) * 0.2f) / 255f * daylight,
                ((fog & 255) * 0.8f + (tint & 255) * 0.2f) / 255f * daylight);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        try {
            RenderSystem.setShader(() -> shader);
            var buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
            buffer.addVertex(-1, -1, 0);
            buffer.addVertex(1, -1, 0);
            buffer.addVertex(1, 1, 0);
            buffer.addVertex(-1, 1, 0);
            BufferUploader.drawWithShader(buffer.buildOrThrow());
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.enableCull();
        }
    }

    /** Capture visible waves separately from opaque scenery, before front window depth. */
    public static void captureOceanDepth() {
        if (!captured || oceanDepth == null) return;
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        int readFramebuffer = GL30.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int drawFramebuffer = GL30.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        oceanDepth.copyDepthFrom(main);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFramebuffer);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
    }

    private static void uploadBoxes(HullInteriorMap map, Object sublevel) {
        var glass = glassBoxes(map, sublevel);
        if (uploadedMap == map && uploadedGlass == glass) return;
        uploadBoxes(map, glass);
        uploadedGlass = glass;
    }

    static java.util.List<HullInteriorMap.Box> glassBoxes(HullInteriorMap map, Object sublevel) {
        if (!(sublevel instanceof dev.ryanhcode.sable.sublevel.SubLevel ship) || ship.getPlot() == null) return java.util.List.of();
        var plot = ship.getPlot();
        long revision = com.toin.piratesableseas.hull.HullGlassRevision.get(plot);
        // Chunk loads/unloads can change available glass without an ordinary edit.
        long chunks = 1;
        for (var holder : plot.getLoadedChunks()) chunks = 31 * chunks + System.identityHashCode(holder.getChunk());
        var cached = glassCache.get(plot);
        if (cached != null && cached.revision == revision && cached.chunks == chunks
                && cached.minX == map.minX() && cached.minY == map.minY() && cached.minZ == map.minZ()
                && cached.maxX == map.maxX() && cached.maxY == map.maxY() && cached.maxZ == map.maxZ()) return cached.boxes;
        var glass = new java.util.ArrayList<HullInteriorMap.Box>();
        {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (var holder : ship.getPlot().getLoadedChunks()) {
                var chunk = holder.getChunk();
                if (chunk == null) continue;
                var cp = chunk.getPos();
                for (int section = map.minY() >> 4; section <= map.maxY() >> 4; section++) {
                    int index = chunk.getSectionIndexFromSectionY(section);
                    // Most of a hull has no window at all, and the list of block kinds in a section says so at once.
                    if (index < 0 || index >= chunk.getSectionsCount() || !chunk.getSection(index).maybeHas(MarineViewRenderer::isGlass)) continue;
                    for (int y = Math.max(map.minY(), section << 4); y <= Math.min(map.maxY(), (section << 4) + 15); y++)
                        for (int z = Math.max(map.minZ(), cp.getMinBlockZ()); z <= Math.min(map.maxZ(), cp.getMaxBlockZ()); z++)
                            for (int x = Math.max(map.minX(), cp.getMinBlockX()); x <= Math.min(map.maxX(), cp.getMaxBlockX()); x++) {
                                var state = chunk.getBlockState(pos.set(x, y, z));
                                if (!isGlass(state)) continue;
                                for (var box : state.getShape(chunk, pos).toAabbs())
                                    glass.add(new HullInteriorMap.Box(x + box.minX, y + box.minY, z + box.minZ,
                                            x + box.maxX, y + box.maxY, z + box.maxZ));
                            }
                }
            }
        }
        // An edit somewhere else on the ship leaves the windows, and the texture made from them, as they were.
        if (cached != null && cached.boxes.equals(glass)) {
            glassCache.put(plot, new GlassShapes(revision, chunks, map.minX(), map.minY(), map.minZ(),
                    map.maxX(), map.maxY(), map.maxZ(), cached.boxes));
            return cached.boxes;
        }
        var result = java.util.List.copyOf(glass);
        glassCache.put(plot, new GlassShapes(revision, chunks, map.minX(), map.minY(), map.minZ(),
                map.maxX(), map.maxY(), map.maxZ(), result));
        return result;
    }

    private static boolean isGlass(net.minecraft.world.level.block.state.BlockState state) {
        return state.is(net.neoforged.neoforge.common.Tags.Blocks.GLASS_BLOCKS) || state.is(net.neoforged.neoforge.common.Tags.Blocks.GLASS_PANES);
    }

    private static void uploadBoxes(HullInteriorMap map, java.util.List<HullInteriorMap.Box> glass) {
        glassCount = glass.size();
        if (boxes != null) boxes.close();
        int texels = Math.max(4, (map.renderBoxes().size() + glassCount) * 4);
        var image = new NativeImage(256, (texels + 255) / 256, true);
        int index = 0;
        double sx = map.maxX() - map.minX() + 1.0, sy = map.maxY() - map.minY() + 1.0, sz = map.maxZ() - map.minZ() + 1.0;
        for (var box : map.renderBoxes()) {
            index = putCorner(image, index, box.minX() - map.minX(), box.minY() - map.minY(), box.minZ() - map.minZ(), sx, sy, sz);
            index = putCorner(image, index, box.maxX() - map.minX(), box.maxY() - map.minY(), box.maxZ() - map.minZ(), sx, sy, sz);
        }
        for (var box : glass) {
            index = putCorner(image, index, box.minX() - map.minX(), box.minY() - map.minY(), box.minZ() - map.minZ(), sx, sy, sz);
            index = putCorner(image, index, box.maxX() - map.minX(), box.maxY() - map.minY(), box.maxZ() - map.minZ(), sx, sy, sz);
        }
        boxes = new DynamicTexture(image);
        uploadedMap = map;
    }

    static void prepareNativeTextures(HullInteriorMap map, Object sublevel, ClientLevel level, double x, double z) {
        if (sampledLevel != null && sampledLevel != level) release();
        uploadBoxes(map, sublevel);
        sampleWaves(level, x, z);
    }

    public static int nativeBoxesTexture() { return boxes == null ? 0 : boxes.getId(); }
    public static int nativeGlassCount() { return glassCount; }
    public static int nativeWavesTexture() { return waves == null ? 0 : waves.getId(); }
    public static int nativeOceanDepth() { return oceanDepth == null ? 0 : oceanDepth.getDepthTextureId(); }
    static int nativeGridX() { return gridX; }
    static int nativeGridZ() { return gridZ; }

    private static int putCorner(NativeImage image, int index, double x, double y, double z, double sx, double sy, double sz) {
        int a = MarineViewMath.encode(x, sx), b = MarineViewMath.encode(y, sy), c = MarineViewMath.encode(z, sz);
        image.setPixelRGBA(index % 256, index / 256, MarineViewMath.pack(a, b, c, true));
        index++;
        image.setPixelRGBA(index % 256, index / 256, MarineViewMath.pack(a, b, c, false));
        return index + 1;
    }

    private static void sampleWaves(ClientLevel level, double x, double z) {
        int originX = (int) Math.floor(x / SPACING) * SPACING - 64;
        int originZ = (int) Math.floor(z / SPACING) * SPACING - 64;
        long tick = level.getGameTime();
        if (sampledLevel == level && sampledTick == tick && originX == gridX && originZ == gridZ) return;
        if (waves == null) {
            waves = new DynamicTexture(GRID, GRID * 2, true);
            waves.setFilter(true, false);
        }
        NativeImage pixels = waves.getPixels();
        double sea = GerstnerOcean.getSeaLevel();
        for (int j = 0; j < GRID; j++) for (int i = 0; i < GRID; i++) {
            double wx = originX + i * SPACING, wz = originZ + j * SPACING;
            samplePos.set(wx, sea - 1, wz);
            boolean water = level.hasChunk(samplePos.getX() >> 4, samplePos.getZ() >> 4)
                    && level.getChunkAt(samplePos).getFluidState(samplePos).is(FluidTags.WATER);
            for (int next = 0; next < 2; next++) {
                double height = GerstnerOcean.getVisualSurfaceHeight(level, wx, wz, tick + next, 0);
                int encoded = MarineViewMath.encode(height - sea + 64, 128);
                pixels.setPixelRGBA(i, j + next * GRID,
                        0xff000000 | (water ? 255 : 0) << 16 | (encoded & 255) << 8 | (encoded >> 8));
            }
        }
        waves.upload();
        // NativeImage.upload resets texture filtering; restore interpolation after every upload.
        waves.setFilter(true, false);
        gridX = originX;
        gridZ = originZ;
        sampledLevel = level;
        sampledTick = tick;
    }

    public static void release() {
        if (scene != null) scene.destroyBuffers();
        if (oceanDepth != null) oceanDepth.destroyBuffers();
        if (boxes != null) boxes.close();
        if (waves != null) waves.close();
        scene = null;
        oceanDepth = null;
        boxes = null;
        waves = null;
        uploadedMap = null;
        uploadedGlass = null;
        glassCache.clear();
        sampledLevel = null;
        captured = false;
        SdvMarineView.PARAMETERS.zero();
    }
}
