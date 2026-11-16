package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.toin.piratesableseas.SableSeasConfig;
import com.toin.piratesableseas.flood.ClientFloodCache;
import com.toin.piratesableseas.hull.HullInteriorManager;
import com.toin.piratesableseas.hull.HullTransformMath;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.List;

/** Ingress is a connected block-sized surface, never a curtain over an open deck. */
final class FloodIngressRenderer {
    private static final int[][] FACES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    record Lip(int x, int y, int z, int dx, int dz, float sea, int color, int light) {}
    static final class Surface {
        final int sx, sz;
        final boolean[] cells;
        final float[] vertices;
        final List<Lip> lips = new ArrayList<>();
        Surface(ClientFloodCache.ClientFlood f) {
            sx = f.sizeX(); sz = f.sizeZ(); cells = new boolean[f.levels().length];
            vertices = new float[(sx + 1) * (sz + 1) * f.sizeY()];
        }
        boolean flowing(int x, int y, int z) { return cells[(y * sz + z) * sx + x]; }
        float corner(float[] water, int x, int y, int z) {
            return Math.max(FloodSurfaceMath.corner(water, sx, sz, y, x, z), vertices[(y * (sz + 1) + z) * (sx + 1) + x]);
        }
    }
    private FloodIngressRenderer() {}

    static Surface prepare(ClientLevel level, ClientSubLevel ship, ClientFloodCache.ClientFlood f, float[] water,
            Long2ObjectOpenHashMap<LevelChunk> chunks, double[] pose, float partial) {
        Surface result = new Surface(f);
        if (!SableSeasConfig.floodingEnabled.get() || SableSeasConfig.floodRate.get() <= 0) return result;
        var map = HullInteriorManager.getOrComputeFloodInterior(level, ship, level.getGameTime());
        if (map == null) return result;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        double[] world = new double[3], local = new double[3];
        boolean[] free = new boolean[f.sizeX() * f.sizeZ()];
        int[] distance = new int[free.length], queue = new int[free.length];
        for (int y = 0; y < f.sizeY() && result.lips.size() < 32; y++)
            for (int z = 0; z < f.sizeZ() && result.lips.size() < 32; z++)
                for (int x = 0; x < f.sizeX() && result.lips.size() < 32; x++) {
                    int bx = f.minX() + x, by = f.minY() + y, bz = f.minZ() + z;
                    if (!map.isInterior(bx, by, bz) || solid(chunks, pos, bx, by, bz)) continue;
                    for (int[] d : FACES) {
                        if (result.lips.size() >= 32) break;
                        int nx = bx + d[0], nz = bz + d[1];
                        if (map.isInterior(nx, by, nz) || solid(chunks, pos, nx, by, nz)) continue;
                        boolean lintel = false;
                        for (int yy = by + 1; yy <= map.maxY(); yy++) {
                            if (solid(chunks, pos, nx, yy, nz)) { lintel = true; break; }
                        }
                        if (!lintel) continue; // Open rim/deck is not a hull breach.
                        transform(pose, bx + 0.5 + d[0] * 0.54, by + 0.5, bz + 0.5 + d[1] * 0.54, world);
                        pos.set(world[0], GerstnerOcean.getSeaLevel() - 1, world[2]);
                        if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4) || !level.getFluidState(pos).is(FluidTags.WATER)) continue;
                        double sea = GerstnerOcean.getVisualSurfaceHeight(level, world[0], world[2], level.getGameTime(), partial);
                        HullTransformMath.worldToLocal(world[0], sea, world[2], pose[0], pose[1], pose[2], pose[3], pose[4], pose[5], pose[6], local);
                        float head = (float) (local[1] / pose[8]);
                        if (!FloodIngressMath.openingAllowed(head, by, map.maxY() + 1, true)
                                || head <= by + value(f, water, bx, by, bz) + 0.01) continue;
                        int floor = by;
                        while (floor > f.minY() && !solid(chunks, pos, bx, floor - 1, bz)
                                && value(f, water, bx, floor - 1, bz) < 0.98f) floor--;
                        if (floor > f.minY() && value(f, water, bx, floor, bz) <= FloodSurfaceMath.VISIBLE
                                && value(f, water, bx, floor - 1, bz) >= 0.98f && !solid(chunks, pos, bx, floor - 1, bz)) floor--;
                        int fy = floor - f.minY();
                        // Build a connected two-face-neighbour fan, without crossing walls/fixtures.
                        for (int zz = 0; zz < f.sizeZ(); zz++) for (int xx = 0; xx < f.sizeX(); xx++) {
                            int px = f.minX() + xx, pz = f.minZ() + zz;
                            boolean clear = Math.abs(xx - x) + Math.abs(zz - z) <= 2 && map.isInterior(px, floor, pz)
                                    && (solid(chunks, pos, px, floor - 1, pz) || value(f, water, px, floor - 1, pz) >= 0.98f);
                            for (int yy = floor; clear && yy <= by; yy++) clear = !solid(chunks, pos, px, yy, pz);
                            free[zz * f.sizeX() + xx] = clear;
                        }
                        FloodIngressMath.footprint(free, f.sizeX(), f.sizeZ(), z * f.sizeX() + x, distance, queue);
                        if (distance[z * f.sizeX() + x] < 0) continue;
                        for (int i = 0; i < distance.length; i++) if (distance[i] >= 0) result.cells[fy * distance.length + i] = true;
                        float entry = FloodIngressMath.cellHead(Math.min(head, by + 0.98f), floor);
                        double ex = x + 0.5 + d[0] * 0.5, ez = z + 0.5 + d[1] * 0.5;
                        for (int vz = Math.max(0, z - 2); vz <= Math.min(f.sizeZ(), z + 3); vz++)
                            for (int vx = Math.max(0, x - 2); vx <= Math.min(f.sizeX(), x + 3); vx++) {
                                boolean touches = false, edge = false;
                                for (int zz = vz - 1; zz <= vz; zz++) for (int xx = vx - 1; xx <= vx; xx++) {
                                    if (xx < 0 || zz < 0 || xx >= f.sizeX() || zz >= f.sizeZ()) continue;
                                    if (distance[zz * f.sizeX() + xx] >= 0) touches = true;
                                    else edge = true;
                                }
                                if (!touches) continue;
                                double inward = -((vx - ex) * d[0] + (vz - ez) * d[1]);
                                double lateral = (vx - ex) * d[1] - (vz - ez) * d[0];
                                if (inward < -0.01) continue;
                                float height = edge && inward > 0.01 ? 0.004f
                                        : Math.max(0.004f, FloodIngressMath.head(entry, Math.hypot(inward, lateral)));
                                int index = (fy * (f.sizeZ() + 1) + vz) * (f.sizeX() + 1) + vx;
                                result.vertices[index] = Math.max(result.vertices[index], height);
                            }
                        pos.set(world[0], world[1], world[2]);
                        int light = LevelRenderer.getLightColor(level, pos);
                        result.lips.add(new Lip(x, fy, z, d[0], d[1], Math.min(head - f.minY(), y + 0.98f),
                                OceanRenderer.sampleWaterColor((float) world[0], (float) world[2]), light));
                    }
                }
        return result;
    }

    static boolean renderLips(Surface surface, float[] water, PoseStack.Pose frame, VertexConsumer out, TextureAtlasSprite sprite) {
        Vector3f p = new Vector3f(), normal = new Vector3f();
        for (Lip lip : surface.lips) {
            double cx = lip.x + 0.5 + lip.dx * 0.5, cz = lip.z + 0.5 + lip.dz * 0.5;
            double sideX = lip.dx == 0 ? 0.5 : 0, sideZ = lip.dx == 0 ? 0 : 0.5;
            frame.transformNormal(-lip.dx, 0, -lip.dz, normal);
            int bands = Math.max(1, (int) Math.ceil(lip.sea - lip.y));
            for (int band = 0; band < bands; band++) for (int side = 0; side < 2; side++) for (int v = 0; v < 4; v++) {
                int c = side == 0 ? v : 3 - v;
                double sign = c < 2 ? -1 : 1;
                boolean upper = c == 0 || c == 3;
                float x = (float) (cx + sideX * sign), z = (float) (cz + sideZ * sign);
                float h = lip.y + surface.corner(water, Math.round(x), lip.y, Math.round(z));
                float t = (band + (upper ? 0 : 1f)) / bands;
                // Each falling strip is at most one block high, on the interior
                // side of the wall. Only its top lip overlaps the exterior mesh.
                float offset = band == 0 && upper ? 0.04f : -0.015f;
                frame.pose().transformPosition(x + lip.dx * offset, lip.sea + (h - lip.sea) * t,
                        z + lip.dz * offset, p);
                out.addVertex(p.x, p.y, p.z).setColor((lip.color >> 16 & 255) / 255f, (lip.color >> 8 & 255) / 255f,
                                (lip.color & 255) / 255f, 0.8f)
                        .setUv(sign < 0 ? sprite.getU0() : sprite.getU1(), upper ? sprite.getV0() : sprite.getV1())
                        .setLight(lip.light).setNormal(normal.x * (side == 0 ? 1 : -1), normal.y * (side == 0 ? 1 : -1), normal.z * (side == 0 ? 1 : -1));
            }
        }
        return !surface.lips.isEmpty();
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
