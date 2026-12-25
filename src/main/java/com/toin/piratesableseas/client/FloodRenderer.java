package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import com.toin.piratesableseas.flood.ClientFloodCache;
import com.toin.piratesableseas.hull.HullTransformMath;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import org.joml.Vector3f;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.toin.piratesableseas.hull.HullQuadClip;
import com.toin.piratesableseas.hull.HullInteriorMap;
import com.toin.piratesableseas.hull.HullInteriorManager;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.block.Block;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Draws ship-local flood surfaces before glass, using an isolated water batch. */
public final class FloodRenderer {
    private static final int MAX_QUADS = 4096;
    private static final ResourceLocation WATER = ResourceLocation.withDefaultNamespace("block/water_still");
    private static final ResourceLocation FLOW = ResourceLocation.withDefaultNamespace("block/water_flow");
    private static final ByteBufferBuilder STORAGE = new ByteBufferBuilder(262144);
    private static MultiBufferSource.BufferSource BUFFERS = MultiBufferSource.immediate(STORAGE);
    private static final HullQuadClip CLIP = new HullQuadClip();
    private static boolean pending;
    private static final class Visual {
        final boolean[] full;
        final FloodIngressAnimation ingress;
        final FloodIngressRenderer.Surface surface;
        int version = -1, first, last = -1;
        Visual(ClientFloodCache.ClientFlood f) {
            full = new boolean[f.levels().length];
            ingress = new FloodIngressAnimation(f.sizeX(), f.sizeY(), f.sizeZ());
            surface = new FloodIngressRenderer.Surface(f);
        }
        /** Reads the levels again only when they moved, and remembers between which cells there is water. */
        void read(float[] levels, int now) {
            if (now == version) return;
            version = now;
            FloodSurfaceMath.updateFullCells(levels, full);
            first = levels.length; last = -1;
            for (int i = 0; i < levels.length; i++) if (levels[i] > FloodSurfaceMath.VISIBLE) { first = Math.min(first, i); last = i; }
        }
    }
    private static final Map<ClientFloodCache.ClientFlood, Visual> VISUALS = new WeakHashMap<>();

    public static void flushShaderWater() {
        if (!pending) return;
        pending = false;
        try { OceanShaderPass.set(3); BUFFERS.endBatch(RenderType.translucent()); }
        finally { OceanShaderPass.set(0); }
    }

    private FloodRenderer() {}

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        // An aborted Iris pass must never replay vertices relative to the previous camera.
        if (pending) {
            STORAGE.clear();
            BUFFERS = MultiBufferSource.immediate(STORAGE);
            pending = false;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        TextureAtlasSprite sprite = mc.getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(WATER);
        if (sprite == null || sprite.contents().name().getPath().contains("missing")) return;
        Vec3 camera = event.getCamera().getPosition();
        var visibility = WaterRenderVisibility.forStage(event, level);
        MultiBufferSource.BufferSource buffers = BUFFERS;
        boolean shaders = IrisCompat.isShaderPackActive(level.getGameTime());
        RenderType type = shaders ? RenderType.translucent() : OceanWaterRenderType.get();
        VertexConsumer consumer = buffers.getBuffer(type);
        Object iris = IrisCompat.findBlockSensitiveBuilder(consumer);
        boolean drawn = false;
        for (Object object : SableSubLevelHandler.getClientSubLevels(level)) {
            if (!(object instanceof ClientSubLevel ship) || SableSubLevelHandler.isRemoved(ship)) continue;
            ClientFloodCache.ClientFlood flood = ClientFloodCache.get(ship.getUniqueId().toString());
            if (flood == null) continue;
            double[] pose = new double[10], world = new double[3];
            // Use Sable's already prepared render pose, without changing its partial-tick cache.
            var displayed = ship.renderPose();
            Vec3 origin = displayed.transformPosition(Vec3.ZERO);
            pose[0] = origin.x; pose[1] = origin.y; pose[2] = origin.z;
            var q = displayed.orientation(); var scale = displayed.scale();
            pose[3] = q.x(); pose[4] = q.y(); pose[5] = q.z(); pose[6] = q.w();
            pose[7] = scale.x(); pose[8] = scale.y(); pose[9] = scale.z();
            transform(pose, flood.minX() + flood.sizeX() * 0.5, flood.minY() + flood.sizeY() * 0.5,
                    flood.minZ() + flood.sizeZ() * 0.5, world);
            double dx = world[0] - camera.x, dy = world[1] - camera.y, dz = world[2] - camera.z;
            if (dx * dx + dy * dy + dz * dz > 96.0 * 96.0) continue;
            double hx = flood.sizeX() * scale.x(), hy = flood.sizeY() * scale.y(), hz = flood.sizeZ() * scale.z();
            double radius = 0.5 * Math.sqrt(hx * hx + hy * hy + hz * hz) + 2.0;
            if (visibility.hidden(new net.minecraft.world.phys.AABB(world[0] - radius, world[1] - radius, world[2] - radius,
                    world[0] + radius, world[1] + radius, world[2] + radius))) continue;

            Long2ObjectOpenHashMap<LevelChunk> chunks = new Long2ObjectOpenHashMap<>();
            if (ship.getPlot() == null) continue;
            for (PlotChunkHolder holder : ship.getPlot().getLoadedChunks()) {
                if (holder != null && holder.getPos() != null && holder.getChunk() != null)
                    chunks.put(ChunkPos.asLong(holder.getPos().x, holder.getPos().z), holder.getChunk());
            }
            if (chunks.isEmpty()) continue;
            PoseStack stack = event.getPoseStack();
            stack.pushPose();
            try {
                // Identical matrix and pivot-relative coordinates to Sable's hull renderer.
                if (ship.getRenderData() == null) continue;
                var pivot = displayed.rotationPoint();
                stack.mulPose(FloodRenderMath.anchored(ship.getRenderData().getTransformation(camera.x, camera.y, camera.z),
                        flood.minX(), flood.minY(), flood.minZ(), pivot.x(), pivot.y(), pivot.z()));
                boolean previous = shaders && IrisCompat.disableFaceNormalOverwrite();
                if (iris != null) IrisCompat.beginWaterBlock(iris, IrisCompat.getWaterBlockId(level.getGameTime()), 0, 0, 0);
                try {
                    float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
                    float[] displayedLevels = ClientFloodCache.renderLevels(ship.getUniqueId().toString(), level.getGameTime() + partial);
                    Visual visual = VISUALS.computeIfAbsent(flood, Visual::new);
                    boolean[] full = visual.full;
                    visual.read(displayedLevels, ClientFloodCache.version(ship.getUniqueId().toString()));
                    TextureAtlasSprite flow = mc.getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(FLOW);
                    var ingress = FloodIngressRenderer.prepare(level, ship, flood, displayedLevels, full, visual.surface, visual.ingress, chunks, pose, partial);
                    int layer = flood.sizeX() * flood.sizeZ();
                    int low = Math.min(visual.last < 0 ? Integer.MAX_VALUE : visual.first, visual.ingress.last < 0 ? Integer.MAX_VALUE : visual.ingress.first) / layer;
                    int high = Math.max(visual.last, visual.ingress.last) / layer;
                    if (visual.last < 0 && visual.ingress.last < 0) continue;
                    boolean lava=ClientFloodCache.lava(ship.getUniqueId().toString());
                    var still=lava?mc.getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(ResourceLocation.withDefaultNamespace("block/lava_still")):sprite;
                    if(lava)flow=mc.getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(ResourceLocation.withDefaultNamespace("block/lava_flow"));
                    drawn |= renderShip(shaders,level, flood, low, high, displayedLevels, full, ingress, chunks, pose, stack.last(), consumer, still, flow);
                }
                finally {
                    if (iris != null) IrisCompat.endWaterBlock(iris);
                    if (shaders) IrisCompat.restoreFaceNormalOverwrite(previous);
                }
            } finally { stack.popPose(); }
        }
        drawn |= SurfaceFloodRenderer.draw(event,consumer,shaders);
        if (drawn && shaders) pending = true;
        else buffers.endBatch(type);
    }

    private static boolean renderShip(boolean shaders, ClientLevel level, ClientFloodCache.ClientFlood flood, int low, int high, float[] levels, boolean[] full, FloodIngressRenderer.Surface ingress,
            Long2ObjectOpenHashMap<LevelChunk> chunks, double[] pose, PoseStack.Pose frame,
            VertexConsumer consumer, TextureAtlasSprite sprite, TextureAtlasSprite flow) {
        int sx = flood.sizeX(), sz = flood.sizeZ(), layer = sx * sz, count = 0;
        BlockPos.MutableBlockPos local = new BlockPos.MutableBlockPos(), biome = new BlockPos.MutableBlockPos();
        Vector3f vertex = new Vector3f(), normal = new Vector3f();
        frame.transformNormal(0, 1, 0, normal);
        double[] world = new double[3];
        Matrix4f matrix = frame.pose();
        double[][] corners = new double[4][3];
        IdentityHashMap<VoxelShape, List<HullInteriorMap.Box>> shapes = new IdentityHashMap<>();
        for (int y = low; y <= high && count < MAX_QUADS; y++)
            for (int z = 0; z < sz && count < MAX_QUADS; z++)
                for (int x = 0; x < sx && count < MAX_QUADS; x++) {
                    int index = (y * sz + z) * sx + x;
                    float amount = levels[index];
                    boolean flowing = ingress.flowing(x, y, z);
                    // Most of a hold is dry. Decide that from the levels alone, before any block is read.
                    if (!flowing && amount <= FloodSurfaceMath.VISIBLE && !(x > 0 && levels[index - 1] > FloodSurfaceMath.VISIBLE
                            || x + 1 < sx && levels[index + 1] > FloodSurfaceMath.VISIBLE
                            || z > 0 && levels[index - sx] > FloodSurfaceMath.VISIBLE
                            || z + 1 < sz && levels[index + sx] > FloodSurfaceMath.VISIBLE)) continue;
                    int bx = flood.minX() + x, by = flood.minY() + y, bz = flood.minZ() + z;
                    LevelChunk chunk = chunks.get(ChunkPos.asLong(bx >> 4, bz >> 4));
                    if (chunk == null) continue;
                    local.set(bx, by, bz);
                    var state = chunk.getBlockState(local);
                    VoxelShape shape = HullInteriorManager.blockShape(state, level, local);
                    if (Block.isShapeFullBlock(shape)) continue;
                    // Flood data stores solid fixtures as zero; draw around their actual shape.
                    boolean fixture=amount<=FloodSurfaceMath.VISIBLE && !shape.isEmpty();
                    if (fixture) {
                        if (x > 0) amount = Math.max(amount, levels[index - 1]);
                        if (x + 1 < sx) amount = Math.max(amount, levels[index + 1]);
                        if (z > 0) amount = Math.max(amount, levels[index - sx]);
                        if (z + 1 < sz) amount = Math.max(amount, levels[index + sx]);
                    }
                    float aboveAlpha = 0;
                    if (full[index] && y + 1 < flood.sizeY()
                            && (levels[index + layer] > FloodSurfaceMath.VISIBLE || ingress.flowing(x, y + 1, z)))
                        aboveAlpha = ingress.opacity(levels, x, y + 1, z);
                    if (!FloodSurfaceMath.visibleSurface(amount, aboveAlpha, flowing, full[index])) continue;
                    boolean belowFull = y > 0 && full[index - layer];
                    local.set(bx, by - 1, bz);
                    VoxelShape support = HullInteriorManager.blockShape(chunk.getBlockState(local), level, local);
                    if (!belowFull && support.isEmpty()) continue;
                    local.set(bx, by, bz);
                    int light = level.hasChunk(bx >> 4, bz >> 4) ? LevelRenderer.getLightColor(level, local) : LightTexture.FULL_BRIGHT;
                    transform(pose, bx + 0.5, by + 0.5, bz + 0.5, world);
                    biome.set(world[0], world[1], world[2]);
                    // The exterior mesh has already sampled the blended biome tint this frame.
                    boolean lava=sprite.contents().name().getPath().endsWith("lava_still");
                    if(lava)light=LightTexture.FULL_BRIGHT;
                    int color = lava?0xffffff:OceanRenderer.sampleWaterColor((float)world[0], (float)world[2]);
                    if (color == 0) color = level.hasChunk(biome.getX() >> 4, biome.getZ() >> 4)
                            ? level.getBiome(biome).value().getWaterColor() : 0x3F76E4;
                    float r = ((color >> 16) & 255) / 255.0f, g = ((color >> 8) & 255) / 255.0f, b = (color & 255) / 255.0f;
                    float h00 = ingress.corner(levels, x, y, z);
                    float h01 = ingress.corner(levels, x, y, z + 1);
                    float h11 = ingress.corner(levels, x + 1, y, z + 1);
                    float h10 = ingress.corner(levels, x + 1, y, z);
                    // At the far edge of a thin fixture there may be no simulated
                    // cell in the corner average. Continue the neighbouring pool up
                    // to the actual collision face instead of tapering to the floor.
                    if(fixture) {
                        float d=FloodSurfaceMath.depth(amount);
                        if(h00<=0) h00=d;
                        if(h01<=0) h01=d;
                        if(h11<=0) h11=d;
                        if(h10<=0) h10=d;
                    }
                    // Keep the same depth-based opacity when an opening stops
                    // flowing; otherwise a thin residual pool flashes opaque.
                    float alpha = FloodIngressMath.visibilityAlpha(amount, Math.max(Math.max(h00, h01), Math.max(h11, h10)));
                    if (full[index]) alpha *= FloodSurfaceMath.remainingAlpha(aboveAlpha);
                    if (alpha <= 0) continue;
                    frame.transformNormal((h00 + h01 - h10 - h11) * 0.5f, 1,
                            (h00 + h10 - h01 - h11) * 0.5f, normal);
                    normal.normalize();
                    // Pack water derives its ripple pattern from world position. Keep the same
                    // still-water sprite as the sea, including the moving ingress front.
                    TextureAtlasSprite texture = flowing && !shaders ? flow : sprite;
                    CLIP.reset();
                    corners[0][0] = corners[0][2] = corners[1][0] = corners[3][2] = 0;
                    corners[1][2] = corners[2][0] = corners[2][2] = corners[3][0] = 1;
                    corners[0][1] = h00; corners[1][1] = h01; corners[2][1] = h11; corners[3][1] = h10;
                    if (!shape.isEmpty()) {
                        List<HullInteriorMap.Box> boxes = shapes.get(shape);
                        if (boxes == null) {
                            boxes = shape.toAabbs().stream().map(a -> new HullInteriorMap.Box(a.minX, a.minY, a.minZ, a.maxX, a.maxY, a.maxZ)).toList();
                            shapes.put(shape, boxes);
                        }
                        for (var box : boxes) CLIP.subtract(corners, box);
                    }
                    // Preserve one non-degenerate water quad for Iris tangent generation.
                    if (CLIP.isFull()) {
                        for (var corner : corners) {
                            float u=(float)corner[0], v=(float)corner[2];
                            add(consumer, matrix, vertex, normal, x+u, y+(float)corner[1], z+v, r,g,b,
                                    texture.getU(u), texture.getV(v), light, alpha);
                        }
                        count++;
                        continue;
                    }
                    for (int p = 0; p < CLIP.polygonCount() && count < MAX_QUADS; p++) {
                        for (int t = 1; t + 1 < CLIP.vertexCount(p) && count < MAX_QUADS; t++) {
                            for (int corner = 0; corner < 4; corner++) {
                                int c = corner == 0 ? 0 : corner == 1 ? t : t + 1;
                                float u = CLIP.u(p, c), v = CLIP.v(p, c);
                                add(consumer, matrix, vertex, normal, x + u, y + FloodSurfaceMath.height(h00, h01, h11, h10, u, v), z + v, r, g, b,
                                        texture.getU0() + u * (texture.getU1() - texture.getU0()), texture.getV0() + v * (texture.getV1() - texture.getV0()), light, alpha);
                            }
                            count++;
                        }
                    }
                }
        return count > 0;
    }

    private static void add(VertexConsumer consumer, Matrix4f matrix, Vector3f vertex, Vector3f normal,
            float x, float y, float z, float r, float g, float b, float u, float v, int light, float alpha) {
        matrix.transformPosition(x, y, z, vertex);
        consumer.addVertex(vertex.x, vertex.y, vertex.z).setColor(r, g, b, FloodSurfaceMath.ALPHA * alpha)
                .setUv(u, v).setLight(light).setNormal(normal.x, normal.y, normal.z);
    }

    private static void transform(double[] p, double x, double y, double z, double[] out) {
        HullTransformMath.localToWorld(x * p[7], y * p[8], z * p[9],
                p[0], p[1], p[2], p[3], p[4], p[5], p[6], out);
    }
}
