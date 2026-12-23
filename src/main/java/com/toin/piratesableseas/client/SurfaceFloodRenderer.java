package com.toin.piratesableseas.client;

import com.toin.piratesableseas.flood.SurfaceFloodData;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import java.util.IdentityHashMap;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** The same thin simulated water on terrain and exposed moving decks. */
public final class SurfaceFloodRenderer {
    // Only local corner depths depend exclusively on the latest complete payload.
    // Ship pose, collisions, light and tint must still be read for this frame.
    private static final Long2DoubleOpenHashMap DEPTHS = new Long2DoubleOpenHashMap();
    private static long depthRevision = -1;
    private SurfaceFloodRenderer() {}
    // Share the private water buffer and the material pass with internal flooding.
    static boolean draw(RenderLevelStageEvent event, com.mojang.blaze3d.vertex.VertexConsumer out, boolean shaders) {
        if (SurfaceFloodData.CLIENT.isEmpty()) return false;
        Minecraft mc = Minecraft.getInstance(); if (mc.level == null) return false;
        var level = mc.level; var camera = event.getCamera().getPosition(); var frame = event.getPoseStack().last().pose();
        var visibility = WaterRenderVisibility.forStage(event, level);
        var sprite = mc.getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(ResourceLocation.withDefaultNamespace("block/water_still"));
        Object iris=shaders?IrisCompat.findBlockSensitiveBuilder(out):null;
        int water=shaders?IrisCompat.getWaterBlockId(level.getGameTime()):0;
        if (depthRevision != SurfaceFloodData.clientRevision()) {
            DEPTHS.clear();
            DEPTHS.defaultReturnValue(-1);
            depthRevision = SurfaceFloodData.clientRevision();
        }
        var poses = new IdentityHashMap<ClientSubLevel, double[]>(); double[] world = new double[3]; boolean drawn = false;
        for (var entry : SurfaceFloodData.CLIENT.entrySet()) {
            BlockPos p = BlockPos.of(entry.getKey()); float amount = entry.getValue();
            if (amount <= 0.0001f || !level.hasChunk(p.getX() >> 4, p.getZ() >> 4) || level.getBlockState(p).blocksMotion()) continue;
            double[] pose = null;
            try { var raw = dev.ryanhcode.sable.Sable.HELPER.getContaining(level, p);
                if (raw instanceof ClientSubLevel ship) pose = poses.computeIfAbsent(ship, WaterSprayRenderer::pose);
            } catch (Throwable ignored) {}
            WaterSprayRenderer.world(pose, p.getX() + 0.5, p.getY(), p.getZ() + 0.5, world);
            if (camera.distanceToSqr(world[0], world[1], world[2]) > 96 * 96) continue;
            double radius = 1.5;
            if (pose != null) radius *= Math.max(Math.abs(pose[7]), Math.max(Math.abs(pose[8]), Math.abs(pose[9])));
            if (visibility.hidden(new net.minecraft.world.phys.AABB(world[0] - radius, world[1] - radius, world[2] - radius,
                    world[0] + radius, world[1] + radius, world[2] + radius))) continue;
            BlockPos biome = BlockPos.containing(world[0], world[1], world[2]); int colour = OceanRenderer.sampleWaterColor((float)world[0],(float)world[2]);
            if(colour==0) colour=level.getBiome(biome).value().getWaterColor();
            int light = level.hasChunk(biome.getX() >> 4, biome.getZ() >> 4) ? LevelRenderer.getLightColor(level, biome) : 0xf000f0;
            var belowShape = level.getBlockState(p.below()).getCollisionShape(level, p.below());
            double base = p.getY() - 1 + (belowShape.isEmpty() ? 1 : belowShape.max(Direction.Axis.Y));
            if(iris!=null) IrisCompat.beginWaterBlock(iris,water,p.getX()&15,p.getY()&15,p.getZ()&15);
            for (int i = 0; i < 4; i++) {
                int dx = i >= 2 ? 1 : 0, dz = i == 1 || i == 2 ? 1 : 0;
                double depth = corner(p.getX() + dx, p.getY(), p.getZ() + dz);
                WaterSprayRenderer.world(pose, p.getX() + dx, base + 0.003 + Math.min(depth, 0.95) * 0.9, p.getZ() + dz, world);
                out.addVertex(frame, (float) (world[0] - camera.x), (float) (world[1] - camera.y), (float) (world[2] - camera.z))
                        .setColor(((colour >> 16) & 255) / 255f, ((colour >> 8) & 255) / 255f, (colour & 255) / 255f, FloodSurfaceMath.ALPHA * (float)(depth/(depth+.055)))
                        .setUv(sprite.getU(dx), sprite.getV(dz)).setLight(light).setNormal(0, 1, 0);
            }
            if(iris!=null) IrisCompat.endWaterBlock(iris);
            drawn = true;
        }
        return drawn;
    }
    private static double corner(int x, int y, int z) {
        long key = BlockPos.asLong(x, y, z);
        double depth = DEPTHS.get(key);
        if (depth >= 0) return depth;
        double sum = 0;
        for (int dx = -1; dx <= 0; dx++) for (int dz = -1; dz <= 0; dz++) {
            Float value = SurfaceFloodData.CLIENT.get(BlockPos.asLong(x + dx, y, z + dz));
            if (value != null && value > 0) sum += value;
        }
        // Thin films taper into the dry deck. Four wet neighbours keep the full depth.
        depth = sum * .25;
        DEPTHS.put(key, depth);
        return depth;
    }
}
