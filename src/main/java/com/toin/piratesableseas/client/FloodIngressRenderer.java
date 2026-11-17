package com.toin.piratesableseas.client;

import com.toin.piratesableseas.SableSeasConfig;
import com.toin.piratesableseas.flood.ClientFloodCache;
import com.toin.piratesableseas.hull.HullInteriorManager;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

/** Ingress is a connected block-sized surface, never a curtain over an open deck. */
final class FloodIngressRenderer {
    private static final int[][] FACES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    static final class Surface {
        final int sx, sz;
        final boolean[] cells, sources;
        final float[] vertices;
        int openings;
        Surface(ClientFloodCache.ClientFlood f) {
            sx = f.sizeX(); sz = f.sizeZ(); cells = new boolean[f.levels().length];
            vertices = new float[(sx + 1) * (sz + 1) * f.sizeY()];
            sources = new boolean[vertices.length];
        }
        boolean flowing(int x, int y, int z) { return cells[(y * sz + z) * sx + x]; }
        float corner(float[] water, int x, int y, int z) {
            return Math.max(FloodSurfaceMath.corner(water, sx, sz, y, x, z), vertices[(y * (sz + 1) + z) * (sx + 1) + x]);
        }
        float opacity(float[] water, int x, int y, int z) {
            float highest = Math.max(Math.max(corner(water, x, y, z), corner(water, x + 1, y, z)),
                    Math.max(corner(water, x, y, z + 1), corner(water, x + 1, y, z + 1)));
            return FloodIngressMath.visibilityAlpha(water[(y * sz + z) * sx + x], highest);
        }
    }
    private FloodIngressRenderer() {}

    static Surface prepare(ClientLevel level, ClientSubLevel ship, ClientFloodCache.ClientFlood f, float[] water, boolean[] full, FloodIngressAnimation animation,
            Long2ObjectOpenHashMap<LevelChunk> chunks, double[] pose, float partial) {
        Surface result = new Surface(f);
        if (!SableSeasConfig.floodingEnabled.get() || SableSeasConfig.floodRate.get() <= 0) {
            animation.clear();
            return result;
        }
        var map = HullInteriorManager.getOrComputeFloodInterior(level, ship, level.getGameTime());
        if (map == null) {
            animation.clear();
            return result;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        double[] world = new double[3];
        boolean[] free = new boolean[f.sizeX() * f.sizeZ()];
        int[] distance = new int[free.length], queue = new int[free.length];
        for (int y = 0; y < f.sizeY() && result.openings < 32; y++)
            for (int z = 0; z < f.sizeZ() && result.openings < 32; z++)
                for (int x = 0; x < f.sizeX() && result.openings < 32; x++) {
                    int bx = f.minX() + x, by = f.minY() + y, bz = f.minZ() + z;
                    if (!map.isInterior(bx, by, bz) || solid(chunks, pos, bx, by, bz)) continue;
                    for (int[] d : FACES) {
                        if (result.openings >= 32) break;
                        int nx = bx + d[0], nz = bz + d[1];
                        if (map.isInterior(nx, by, nz) || solid(chunks, pos, nx, by, nz)) continue;
                        boolean lintel = false;
                        for (int yy = by + 1; yy <= map.maxY(); yy++) {
                            if (solid(chunks, pos, nx, yy, nz)) { lintel = true; break; }
                        }
                        if (!lintel) continue; // Open rim/deck is not a hull breach.
                        double source = OceanRenderer.displayedSurfaceLocalHeight(level, pose, bx + 0.5 + d[0] * 0.54,
                                by + 0.5, bz + 0.5 + d[1] * 0.54, world);
                        double sideX = d[0] == 0 ? 0.5 : 0, sideZ = d[0] == 0 ? 0 : 0.5;
                        double left = OceanRenderer.displayedSurfaceLocalHeight(level, pose, bx + 0.5 + d[0] * 0.54 - sideX,
                                by + 0.5, bz + 0.5 + d[1] * 0.54 - sideZ, world);
                        double right = OceanRenderer.displayedSurfaceLocalHeight(level, pose, bx + 0.5 + d[0] * 0.54 + sideX,
                                by + 0.5, bz + 0.5 + d[1] * 0.54 + sideZ, world);
                        source = FloodIngressMath.highestContact(source, left, right);
                        if (!Double.isFinite(source)) continue;
                        float head = (float) source;
                        int fy = FloodSurfaceMath.receivingLayer(full, f.sizeX() * f.sizeZ(), z * f.sizeX() + x,
                                y, f.sizeY(), yy -> solid(chunks, pos, bx, f.minY() + yy, bz));
                        int floor = f.minY() + fy;
                        float receiver = floor + FloodSurfaceMath.height(
                                FloodSurfaceMath.corner(water, f.sizeX(), f.sizeZ(), fy, x, z),
                                FloodSurfaceMath.corner(water, f.sizeX(), f.sizeZ(), fy, x, z + 1),
                                FloodSurfaceMath.corner(water, f.sizeX(), f.sizeZ(), fy, x + 1, z + 1),
                                FloodSurfaceMath.corner(water, f.sizeX(), f.sizeZ(), fy, x + 1, z), 0.5f, 0.5f);
                        if (!FloodIngressMath.openingAllowed(head, receiver, map.maxY() + 1, true)) continue;
                        // Build a connected two-face-neighbour fan, without crossing walls/fixtures.
                        for (int zz = 0; zz < f.sizeZ(); zz++) for (int xx = 0; xx < f.sizeX(); xx++) {
                            int px = f.minX() + xx, pz = f.minZ() + zz;
                            boolean clear = Math.abs(xx - x) + Math.abs(zz - z) <= 2 && map.isInterior(px, floor, pz)
                                    && (solid(chunks, pos, px, floor - 1, pz) || (fy > 0 && full[((fy - 1) * f.sizeZ() + zz) * f.sizeX() + xx]));
                            for (int yy = floor; clear && yy <= by; yy++) clear = !solid(chunks, pos, px, yy, pz);
                            free[zz * f.sizeX() + xx] = clear;
                        }
                        FloodIngressMath.footprint(free, f.sizeX(), f.sizeZ(), z * f.sizeX() + x, distance, queue);
                        if (distance[z * f.sizeX() + x] < 0) continue;
                        for (int i = 0; i < distance.length; i++) if (distance[i] >= 0) result.cells[fy * distance.length + i] = true;
                        // A submerged opening saturates at its ceiling, not an
                        // arbitrary 0.85-block floor head. No vertical lip is drawn.
                        float inlet = FloodIngressMath.inletHeight(head, receiver, by);
                        float fade = FloodIngressMath.topFade(head, map.maxY() + 1);
                        inlet = receiver + (inlet - receiver) * fade;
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
                                float height = edge && inward > 0.01 ? receiver - floor + 0.003f
                                        : Math.max(receiver - floor + 0.003f, FloodIngressMath.fanHeight(inlet, receiver, floor, inward, lateral));
                                if (inward < 0.01) {
                                    // Match the actual triangle at each end of the opening,
                                    // not a flat head sampled only at its centre.
                                    double edgeSea = OceanRenderer.displayedSurfaceLocalHeight(level, pose, f.minX() + vx + d[0] * 0.04,
                                            by + 0.5, f.minZ() + vz + d[1] * 0.04, world);
                                    if (Double.isFinite(edgeSea)) {
                                        height = Math.min(height, Math.max(0, (float) edgeSea - floor));
                                    } else height = Math.max(0, receiver - floor);
                                }
                                int index = (fy * (f.sizeZ() + 1) + vz) * (f.sizeX() + 1) + vx;
                                if (inward < 0.01) result.sources[index] = true;
                                result.vertices[index] = Math.max(result.vertices[index], height);
                            }
                        result.openings++;
                    }
                }
        animation.apply(result.vertices, result.cells, result.sources, water, level.getGameTime() + partial);
        return result;
    }

    private static boolean solid(Long2ObjectOpenHashMap<LevelChunk> chunks, BlockPos.MutableBlockPos pos, int x, int y, int z) {
        var chunk = chunks.get(ChunkPos.asLong(x >> 4, z >> 4));
        return chunk == null || chunk.getBlockState(pos.set(x, y, z)).blocksMotion();
    }
}
