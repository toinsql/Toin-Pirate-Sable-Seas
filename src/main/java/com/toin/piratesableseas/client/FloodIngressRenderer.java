package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.toin.piratesableseas.flood.ClientFloodCache;
import com.toin.piratesableseas.hull.HullInteriorManager;
import com.toin.piratesableseas.hull.HullTransformMath;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.SableSeasConfig;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.joml.Vector3f;

/** Short water ribbons join exterior crests through breaches to the receiving floor/pool. */
final class FloodIngressRenderer {
    private static final int[][] FACES = {{1,0,0},{-1,0,0},{0,0,1},{0,0,-1},{0,1,0},{0,-1,0}};
    private FloodIngressRenderer() {}

    static boolean render(ClientLevel level, ClientSubLevel ship, ClientFloodCache.ClientFlood flood, float[] water,
            Long2ObjectOpenHashMap<LevelChunk> chunks, double[] pose, PoseStack.Pose frame,
            VertexConsumer consumer, TextureAtlasSprite sprite, float partial) {
        if (!SableSeasConfig.floodingEnabled.get() || SableSeasConfig.floodRate.get() <= 0) return false;
        var map = HullInteriorManager.getOrComputeFloodInterior(level, ship, level.getGameTime());
        if (map == null || sprite == null) return false;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        double[] world = new double[3], sample = new double[3];
        Vector3f point = new Vector3f(), normal = new Vector3f();
        double[][] start = new double[2][3], entry = new double[2][3], end = new double[2][3];
        int streams = 0;
        for (int y = 0; y < flood.sizeY() && streams < 32; y++) for (int z = 0; z < flood.sizeZ() && streams < 32; z++)
            for (int x = 0; x < flood.sizeX() && streams < 32; x++) {
                int bx = flood.minX() + x, by = flood.minY() + y, bz = flood.minZ() + z;
                if (!map.isInterior(bx, by, bz) || solid(chunks, pos, bx, by, bz)) continue;
                for (int[] d : FACES) {
                    if (streams >= 32) break;
                    int nx = bx + d[0], ny = by + d[1], nz = bz + d[2];
                    if (map.isInterior(nx, ny, nz) || solid(chunks, pos, nx, ny, nz)) continue;
                    double ox = bx + 0.5 + d[0] * 0.55, oz = bz + 0.5 + d[2] * 0.55;
                    transform(pose, ox, by + 0.5 + d[1] * 0.55, oz, world);
                    double surface = GerstnerOcean.getVisualSurfaceHeight(level, world[0], world[2], level.getGameTime(), partial);
                    pos.set(world[0], GerstnerOcean.getSeaLevel() - 1, world[2]);
                    if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4) || !level.getFluidState(pos).is(FluidTags.WATER)
                            || surface <= world[1] - 0.5) continue;
                    int targetY = by;
                    while (targetY > flood.minY() && !solid(chunks, pos, bx, targetY - 1, bz)
                            && value(flood, water, bx, targetY - 1, bz) < 0.98f) targetY--;
                    float amount = value(flood, water, bx, targetY, bz);
                    if (amount <= FloodSurfaceMath.VISIBLE && targetY > flood.minY()
                            && value(flood, water, bx, targetY - 1, bz) >= 0.98f
                            && !solid(chunks, pos, bx, targetY - 1, bz)) {
                        targetY--;
                        amount = value(flood, water, bx, targetY, bz);
                    }
                    double landing = targetY + Math.min(amount, 0.95f) * 0.9;
                    if (amount <= FloodSurfaceMath.VISIBLE) {
                        var support = chunks.get(ChunkPos.asLong(bx >> 4, bz >> 4));
                        if (support == null) continue;
                        pos.set(bx, targetY - 1, bz);
                        var shape = HullInteriorManager.blockShape(support.getBlockState(pos), level, pos);
                        if (shape.isEmpty()) continue;
                        landing = targetY - 1 + shape.max(net.minecraft.core.Direction.Axis.Y) + 0.004;
                    } else {
                        int yy = targetY - flood.minY();
                        landing = targetY + FloodSurfaceMath.height(
                                FloodSurfaceMath.corner(water, flood.sizeX(), flood.sizeZ(), yy, x, z),
                                FloodSurfaceMath.corner(water, flood.sizeX(), flood.sizeZ(), yy, x, z + 1),
                                FloodSurfaceMath.corner(water, flood.sizeX(), flood.sizeZ(), yy, x + 1, z + 1),
                                FloodSurfaceMath.corner(water, flood.sizeX(), flood.sizeZ(), yy, x + 1, z), 0.5f, 0.5f);
                    }
                    int color = OceanRenderer.sampleWaterColor((float) world[0], (float) world[2]);
                    pos.set(world[0], world[1], world[2]);
                    int light = level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4) ? LevelRenderer.getLightColor(level, pos) : LightTexture.FULL_BRIGHT;
                    double sideX = d[0] == 0 ? 0.5 : 0, sideZ = d[0] == 0 ? 0 : 0.5;
                    for (int edge = 0; edge < 2; edge++) {
                        double sign = edge == 0 ? -1 : 1;
                        double px = ox + sideX * sign, pz = oz + sideZ * sign;
                        transform(pose, px, by + 0.5, pz, sample);
                        sample[1] = GerstnerOcean.getVisualSurfaceHeight(level, sample[0], sample[2], level.getGameTime(), partial) + 0.015;
                        HullTransformMath.worldToLocal(sample[0], sample[1], sample[2], pose[0], pose[1], pose[2],
                                pose[3], pose[4], pose[5], pose[6], start[edge]);
                        start[edge][0] /= pose[7]; start[edge][1] /= pose[8]; start[edge][2] /= pose[9];
                        entry[edge][0] = bx + 0.5 + d[0] * 0.5 + sideX * sign;
                        entry[edge][2] = bz + 0.5 + d[2] * 0.5 + sideZ * sign;
                        entry[edge][1] = Math.max(landing, Math.min(by + 0.98, start[edge][1]));
                        end[edge][0] = bx + 0.5 + sideX * sign;
                        end[edge][2] = bz + 0.5 + sideZ * sign;
                        end[edge][1] = landing;
                        if (amount > FloodSurfaceMath.VISIBLE) {
                            int yy = targetY - flood.minY();
                            end[edge][1] = targetY + FloodSurfaceMath.height(
                                    FloodSurfaceMath.corner(water, flood.sizeX(), flood.sizeZ(), yy, x, z),
                                    FloodSurfaceMath.corner(water, flood.sizeX(), flood.sizeZ(), yy, x, z + 1),
                                    FloodSurfaceMath.corner(water, flood.sizeX(), flood.sizeZ(), yy, x + 1, z + 1),
                                    FloodSurfaceMath.corner(water, flood.sizeX(), flood.sizeZ(), yy, x + 1, z),
                                    (float) (0.5 + sideX * sign), (float) (0.5 + sideZ * sign));
                        }
                    }
                    if ((start[0][1] + start[1][1]) * 0.5 <= landing + 0.01) continue;
                    ribbon(consumer, frame, flood, sprite, start, entry, false, level.getGameTime() + partial, color, light, point, normal);
                    ribbon(consumer, frame, flood, sprite, entry, end, true, level.getGameTime() + partial, color, light, point, normal);
                    streams++;
                }
            }
        return streams > 0;
    }

    private static void ribbon(VertexConsumer out, PoseStack.Pose frame, ClientFloodCache.ClientFlood f,
            TextureAtlasSprite sprite, double[][] a, double[][] b, boolean curved, double time, int color, int light,
            Vector3f point, Vector3f normal) {
        for (int segment = 0; segment < 8; segment++) {
            float t0 = segment / 8f, t1 = (segment + 1) / 8f;
            double dx = b[0][0] - a[0][0], dy = b[0][1] - a[0][1], dz = b[0][2] - a[0][2];
            if (curved) dy *= t0 + t1;
            double wx = a[1][0] - a[0][0], wz = a[1][2] - a[0][2];
            normal.set((float) (-wz * dy), (float) (wz * dx - wx * dz), (float) (wx * dy));
            if (normal.lengthSquared() < 1e-8f) normal.set(0, 1, 0); else normal.normalize();
            frame.normal().transform(normal).normalize();
            for (int face = 0; face < 2; face++) for (int v = 0; v < 4; v++) {
                int corner = face == 0 ? v : 3 - v;
                int side = corner == 0 || corner == 1 ? 0 : 1;
                float t = corner == 0 || corner == 3 ? t0 : t1;
                double y = curved ? FloodSurfaceMath.fallingHeight(a[side][1], b[side][1], t)
                        : a[side][1] + (b[side][1] - a[side][1]) * t;
                frame.pose().transformPosition((float) (a[side][0] + (b[side][0] - a[side][0]) * t - f.minX()),
                        (float) (y - f.minY()), (float) (a[side][2] + (b[side][2] - a[side][2]) * t - f.minZ()), point);
                float scroll = (float) ((time * 0.06) % 1);
                float vv = (t + 1 - scroll) % 1;
                out.addVertex(point.x, point.y, point.z).setColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, 0.82f)
                        .setUv(side == 0 ? sprite.getU0() : sprite.getU1(), sprite.getV0() + vv * (sprite.getV1() - sprite.getV0()))
                        .setLight(light).setNormal(normal.x * (face == 0 ? 1 : -1), normal.y * (face == 0 ? 1 : -1), normal.z * (face == 0 ? 1 : -1));
            }
        }
    }

    private static float value(ClientFloodCache.ClientFlood f, float[] water, int x, int y, int z) {
        if (y < f.minY() || y >= f.minY() + f.sizeY()) return 0;
        return water[((y - f.minY()) * f.sizeZ() + z - f.minZ()) * f.sizeX() + x - f.minX()];
    }
    private static boolean solid(Long2ObjectOpenHashMap<LevelChunk> chunks, BlockPos.MutableBlockPos pos, int x, int y, int z) {
        var chunk = chunks.get(ChunkPos.asLong(x >> 4, z >> 4));
        return chunk == null || chunk.getBlockState(pos.set(x, y, z)).blocksMotion();
    }
    private static void transform(double[] p, double x, double y, double z, double[] out) {
        HullTransformMath.localToWorld(x * p[7], y * p[8], z * p[9], p[0], p[1], p[2], p[3], p[4], p[5], p[6], out);
    }
}
