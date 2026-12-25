package com.toin.piratesableseas.client;

import com.toin.piratesableseas.SableSeasConfig;
import com.toin.piratesableseas.flood.ClientFloodCache;
import com.toin.piratesableseas.hull.HullInteriorManager;
import com.toin.piratesableseas.hull.HullInteriorMap;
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
        final boolean[] cells;
        final float[] vertices;
        int openings;
        private boolean used;
        private final boolean[] free;
        private final int[] distance, queue;
        Surface(ClientFloodCache.ClientFlood f) {
            sx = f.sizeX(); sz = f.sizeZ(); cells = new boolean[f.levels().length];
            vertices = new float[(sx + 1) * (sz + 1) * f.sizeY()];
            free = new boolean[sx * sz]; distance = new int[sx * sz]; queue = new int[sx * sz];
        }
        void reset() {
            openings = 0;
            if (!used) return;
            java.util.Arrays.fill(cells, false);
            java.util.Arrays.fill(vertices, 0);
            used = false;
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

    static Surface prepare(ClientLevel level, ClientSubLevel ship, ClientFloodCache.ClientFlood f, float[] water, boolean[] full, Surface result, FloodIngressAnimation animation,
            Long2ObjectOpenHashMap<LevelChunk> chunks, double[] pose, float partial) {
        result.reset();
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
        boolean[] free = result.free;
        int[] distance = result.distance, queue = result.queue;
        for (int packed : openings(level, map, f, chunks, pos)) {
            if (result.openings >= 32) break;
            int[] d = FACES[packed & 3];
            int cell = packed >> 2, x = cell % f.sizeX(), z = cell / f.sizeX() % f.sizeZ(), y = cell / (f.sizeX() * f.sizeZ());
            int bx = f.minX() + x, by = f.minY() + y, bz = f.minZ() + z;
            double source = OceanRenderer.displayedSurfaceLocalHeight(level, pose, bx + 0.5 + d[0] * 0.54,
                    by + 0.5, bz + 0.5 + d[1] * 0.54, world);
            // Match the fan's lateral axis for all four faces.
            double left = OceanRenderer.displayedSurfaceLocalHeight(level, pose, bx + 0.5 + d[0] * 0.54 - d[1] * 0.5,
                    by + 0.5, bz + 0.5 + d[1] * 0.54 + d[0] * 0.5, world);
            double right = OceanRenderer.displayedSurfaceLocalHeight(level, pose, bx + 0.5 + d[0] * 0.54 + d[1] * 0.5,
                    by + 0.5, bz + 0.5 + d[1] * 0.54 - d[0] * 0.5, world);
            if (!Double.isFinite(source) && !Double.isFinite(left) && !Double.isFinite(right)) continue;
            int fy = FloodSurfaceMath.receivingLayer(full, f.sizeX() * f.sizeZ(), z * f.sizeX() + x,
                    y, f.sizeY(), yy -> solid(chunks, pos, bx, f.minY() + yy, bz));
            int floor = f.minY() + fy;
            float receiver = floor + FloodSurfaceMath.height(
                    FloodSurfaceMath.corner(water, f.sizeX(), f.sizeZ(), fy, x, z),
                    FloodSurfaceMath.corner(water, f.sizeX(), f.sizeZ(), fy, x, z + 1),
                    FloodSurfaceMath.corner(water, f.sizeX(), f.sizeZ(), fy, x + 1, z + 1),
                    FloodSurfaceMath.corner(water, f.sizeX(), f.sizeZ(), fy, x + 1, z), 0.5f, 0.5f);
            float leftInlet = FloodIngressMath.contactInlet(left, receiver, by, map.maxY() + 1);
            float centreInlet = FloodIngressMath.contactInlet(source, receiver, by, map.maxY() + 1);
            float rightInlet = FloodIngressMath.contactInlet(right, receiver, by, map.maxY() + 1);
            if (Math.max(centreInlet, Math.max(leftInlet, rightInlet)) <= receiver + 0.0001f) continue;
            result.used = true;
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
                    float profileHeight = FloodIngressMath.openingFanHeight(leftInlet, centreInlet, rightInlet,
                            receiver, floor, inward, lateral);
                    float height = edge && inward > 0.01 ? receiver - floor + 0.003f
                            : Math.max(receiver - floor + 0.003f, profileHeight);
                    if (inward < 0.01) height = profileHeight;
                    int index = (fy * (f.sizeZ() + 1) + vz) * (f.sizeX() + 1) + vx;
                    result.vertices[index] = Math.max(result.vertices[index], height);
                }
            result.openings++;
        }
        animation.apply(result.cells, result.used, level.getGameTime() + partial);
        result.used |= animation.last >= 0;
        return result;
    }

    /** Faces between the hold and the open air under a lintel. The scan covers the whole hull, so it is not done per frame. */
    private record Openings(ClientFloodCache.ClientFlood flood, long until, int[] faces) {}
    /** A block that opens or closes makes a new map. This only catches chunks that came late. */
    private static final int SCAN_TICKS = 60;
    private static final java.util.Map<HullInteriorMap, Openings> OPENINGS = new java.util.WeakHashMap<>();

    private static int[] openings(ClientLevel level, HullInteriorMap map, ClientFloodCache.ClientFlood f,
            Long2ObjectOpenHashMap<LevelChunk> chunks, BlockPos.MutableBlockPos pos) {
        long now = level.getGameTime();
        var last = OPENINGS.get(map);
        if (last != null && now < last.until && now >= last.until - SCAN_TICKS && sameBox(last.flood, f)) return last.faces;
        var faces = new it.unimi.dsi.fastutil.ints.IntArrayList();
        for (int y = 0; y < f.sizeY(); y++) for (int z = 0; z < f.sizeZ(); z++) for (int x = 0; x < f.sizeX(); x++) {
            int bx = f.minX() + x, by = f.minY() + y, bz = f.minZ() + z;
            if (!map.isInterior(bx, by, bz) || solid(chunks, pos, bx, by, bz)) continue;
            for (int face = 0; face < 4; face++) {
                int nx = bx + FACES[face][0], nz = bz + FACES[face][1];
                if (map.isInterior(nx, by, nz) || solid(chunks, pos, nx, by, nz)) continue;
                // Open rim/deck is not a hull breach.
                for (int yy = by + 1; yy <= map.maxY(); yy++) if (solid(chunks, pos, nx, yy, nz)) {
                    faces.add(((y * f.sizeZ() + z) * f.sizeX() + x) << 2 | face);
                    break;
                }
            }
        }
        OPENINGS.put(map, new Openings(f, now + SCAN_TICKS, faces.toIntArray()));
        return faces.toIntArray();
    }
    private static boolean sameBox(ClientFloodCache.ClientFlood a, ClientFloodCache.ClientFlood b) {
        return a == b || a.minX() == b.minX() && a.minY() == b.minY() && a.minZ() == b.minZ()
                && a.sizeX() == b.sizeX() && a.sizeY() == b.sizeY() && a.sizeZ() == b.sizeZ();
    }

    private static boolean solid(Long2ObjectOpenHashMap<LevelChunk> chunks, BlockPos.MutableBlockPos pos, int x, int y, int z) {
        var chunk = chunks.get(ChunkPos.asLong(x >> 4, z >> 4));
        return chunk == null || chunk.getBlockState(pos.set(x, y, z)).blocksMotion();
    }
}
