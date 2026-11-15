package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import com.toin.piratesableseas.flood.ClientFloodCache;
import com.toin.piratesableseas.hull.HullTransformMath;
import dev.ryanhcode.sable.sublevel.SubLevel;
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
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Draws the synchronized, ship-local flood surface after translucent terrain. */
public final class FloodRenderer {
    private static final int MAX_QUADS = 4096;
    private static final ResourceLocation WATER = ResourceLocation.withDefaultNamespace("block/water_still");

    private FloodRenderer() {}

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        TextureAtlasSprite sprite = mc.getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(WATER);
        if (sprite == null || sprite.contents().name().getPath().contains("missing")) return;
        Vec3 camera = event.getCamera().getPosition();
        float partialTick = mc.getTimer().getGameTimeDeltaPartialTick(false);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer consumer = buffers.getBuffer(RenderType.translucent());
        boolean drawn = false;
        for (Object object : SableSubLevelHandler.getClientSubLevels(level)) {
            if (!(object instanceof SubLevel ship) || SableSubLevelHandler.isRemoved(ship)) continue;
            ClientFloodCache.ClientFlood flood = ClientFloodCache.get(ship.getUniqueId().toString());
            if (flood == null) continue;
            double[] pose = new double[10], world = new double[3];
            if (!SableSubLevelHandler.getInteriorTransform(ship, partialTick, pose)) continue;
            transform(pose, flood.minX() + flood.sizeX() * 0.5, flood.minY() + flood.sizeY() * 0.5,
                    flood.minZ() + flood.sizeZ() * 0.5, world);
            double dx = world[0] - camera.x, dy = world[1] - camera.y, dz = world[2] - camera.z;
            if (dx * dx + dy * dy + dz * dz > 96.0 * 96.0) continue;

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
                // Anchor close to the plot to preserve precision for large plot coordinates.
                transform(pose, flood.minX(), flood.minY(), flood.minZ(), world);
                stack.translate(world[0] - camera.x, world[1] - camera.y, world[2] - camera.z);
                stack.mulPose(new Quaternionf((float) pose[3], (float) pose[4], (float) pose[5], (float) pose[6]));
                stack.scale((float) pose[7], (float) pose[8], (float) pose[9]);
                drawn |= renderShip(level, flood, chunks, pose, stack.last(), consumer, sprite);
            } finally { stack.popPose(); }
        }
        if (drawn) buffers.endBatch(RenderType.translucent());
    }

    private static boolean renderShip(ClientLevel level, ClientFloodCache.ClientFlood flood,
            Long2ObjectOpenHashMap<LevelChunk> chunks, double[] pose, PoseStack.Pose frame,
            VertexConsumer consumer, TextureAtlasSprite sprite) {
        int sx = flood.sizeX(), sz = flood.sizeZ(), layer = sx * sz, count = 0;
        float[] levels = flood.levels();
        BlockPos.MutableBlockPos local = new BlockPos.MutableBlockPos(), biome = new BlockPos.MutableBlockPos();
        Vector3f vertex = new Vector3f(), normal = new Vector3f();
        frame.transformNormal(0, 1, 0, normal);
        double[] world = new double[3];
        Matrix4f matrix = frame.pose();
        for (int y = 0; y < flood.sizeY() && count < MAX_QUADS; y++)
            for (int z = 0; z < sz && count < MAX_QUADS; z++)
                for (int x = 0; x < sx && count < MAX_QUADS; x++) {
                    int index = (y * sz + z) * sx + x;
                    float amount = levels[index];
                    if (amount <= 0.03f) continue;
                    int bx = flood.minX() + x, by = flood.minY() + y, bz = flood.minZ() + z;
                    LevelChunk chunk = chunks.get(ChunkPos.asLong(bx >> 4, bz >> 4));
                    if (chunk == null) continue;
                    boolean belowFull = y > 0 && levels[index - layer] >= 0.98f;
                    local.set(bx, by - 1, bz);
                    if (!belowFull && !chunk.getBlockState(local).blocksMotion()) continue;
                    local.set(bx, by, bz);
                    int light = level.hasChunk(bx >> 4, bz >> 4) ? LevelRenderer.getLightColor(level, local) : LightTexture.FULL_BRIGHT;
                    transform(pose, bx + 0.5, by + 0.5, bz + 0.5, world);
                    biome.set(world[0], world[1], world[2]);
                    int color = level.hasChunk(biome.getX() >> 4, biome.getZ() >> 4)
                            ? level.getBiome(biome).value().getWaterColor() : 0x3F76E4;
                    float r = ((color >> 16) & 255) / 255.0f, g = ((color >> 8) & 255) / 255.0f, b = (color & 255) / 255.0f;
                    float height = y + Math.min(amount, 0.95f) * 0.9f;
                    add(consumer, matrix, vertex, normal, x, height, z, r, g, b, sprite.getU0(), sprite.getV0(), light);
                    add(consumer, matrix, vertex, normal, x, height, z + 1, r, g, b, sprite.getU0(), sprite.getV1(), light);
                    add(consumer, matrix, vertex, normal, x + 1, height, z + 1, r, g, b, sprite.getU1(), sprite.getV1(), light);
                    add(consumer, matrix, vertex, normal, x + 1, height, z, r, g, b, sprite.getU1(), sprite.getV0(), light);
                    count++;
                }
        return count > 0;
    }

    private static void add(VertexConsumer consumer, Matrix4f matrix, Vector3f vertex, Vector3f normal,
            float x, float y, float z, float r, float g, float b, float u, float v, int light) {
        matrix.transformPosition(x, y, z, vertex);
        consumer.addVertex(vertex.x, vertex.y, vertex.z).setColor(r, g, b, 0.8f)
                .setUv(u, v).setLight(light).setNormal(normal.x, normal.y, normal.z);
    }

    private static void transform(double[] p, double x, double y, double z, double[] out) {
        HullTransformMath.localToWorld(x * p[7], y * p[8], z * p[9],
                p[0], p[1], p[2], p[3], p[4], p[5], p[6], out);
    }
}
