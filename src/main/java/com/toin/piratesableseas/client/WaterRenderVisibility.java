package com.toin.piratesableseas.client;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Client-only broad-phase culling for custom water geometry. */
final class WaterRenderVisibility {
    private static final int MAX_BLOCK_READS = 1024;
    private static final int CAVITY_RADIUS = 8;
    private static final Direction[] FACES = Direction.values();
    private static final WaterRenderVisibility FRAME = new WaterRenderVisibility();
    private static final int[] PLANES = {1, 3, 7, 15, 31};

    private final Long2ByteOpenHashMap terrain = new Long2ByteOpenHashMap(MAX_BLOCK_READS);
    private final LongArrayFIFOQueue open = new LongArrayFIFOQueue();
    private final LongOpenHashSet visited = new LongOpenHashSet();
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private ClientLevel level;
    private Vec3 eye;
    private Frustum frustum;
    private boolean testTerrain;

    static void beginFrame() {
        FRAME.level = null;
        FRAME.eye = null;
        FRAME.frustum = null;
        FRAME.terrain.clear();
    }

    static WaterRenderVisibility forStage(RenderLevelStageEvent event, ClientLevel level) {
        return forCamera(level, event.getCamera().getPosition(), event.getFrustum());
    }

    static WaterRenderVisibility forCamera(ClientLevel level, Vec3 eye, Frustum frustum) {
        if (FRAME.level != level || FRAME.eye != eye) {
            FRAME.terrain.clear();
            FRAME.level = level;
            FRAME.eye = eye;
            var entity = Minecraft.getInstance().getCameraEntity();
            FRAME.testTerrain = (entity == null || !entity.isSpectator())
                    && !FRAME.opaque(Mth.floor(eye.x), Mth.floor(eye.y), Mth.floor(eye.z));
        }
        FRAME.frustum = frustum;
        return FRAME;
    }

    boolean inView(AABB bounds) {
        return frustum == null || frustum.isVisible(bounds);
    }

    boolean hidden(AABB bounds) {
        return !inView(bounds) || (testTerrain && terrain.size() < MAX_BLOCK_READS && occluded(eye, bounds, this::opaque));
    }

    /**
     * The camera can be inside the bounding box of a sea tile while standing in a dry
     * cave. Reject the ocean if the connected space is sealed entirely below its surface.
     */
    boolean sealedBelowSea(int surfaceY) {
        if (!testTerrain || eye.y >= surfaceY) return false;
        return enclosedSpace(Mth.floor(eye.x), Mth.floor(eye.y), Mth.floor(eye.z), surfaceY);
    }

    private boolean enclosedSpace(int eyeX, int eyeY, int eyeZ, int surfaceY) {
        int roof = eyeY + 1;
        while (roof < surfaceY && roof <= eyeY + CAVITY_RADIUS && !opaque(eyeX, roof, eyeZ)) roof++;
        if (roof >= surfaceY || roof > eyeY + CAVITY_RADIUS) return false;

        open.clear();
        visited.clear();
        long origin = BlockPos.asLong(eyeX, eyeY, eyeZ);
        visited.add(origin);
        open.enqueue(origin);
        while (!open.isEmpty() && terrain.size() < MAX_BLOCK_READS) {
            long current = open.dequeueLong();
            for (Direction face : FACES) {
                long key = BlockPos.offset(current, face);
                if (!visited.add(key)) continue;
                int x = BlockPos.getX(key), y = BlockPos.getY(key), z = BlockPos.getZ(key);
                if (opaque(x, y, z)) continue;
                if (y >= surfaceY || Math.abs(x - eyeX) >= CAVITY_RADIUS
                        || Math.abs(y - eyeY) >= CAVITY_RADIUS || Math.abs(z - eyeZ) >= CAVITY_RADIUS) return false;
                open.enqueue(key);
            }
        }
        return open.isEmpty();
    }

    private boolean opaque(int x, int y, int z) {
        long key = BlockPos.asLong(x, y, z);
        byte cached = terrain.get(key);
        if (cached != 0) return cached > 0;
        if (terrain.size() >= MAX_BLOCK_READS || level.isOutsideBuildHeight(y)) return false;
        var chunk = level.getChunkSource().getChunk(x >> 4, z >> 4, ChunkStatus.FULL, false);
        pos.set(x, y, z);
        var state = chunk == null ? null : chunk.getBlockState(pos);
        boolean solid = state != null && state.isSolidRender(level, pos);
        terrain.put(key, solid ? (byte) 1 : (byte) -1);
        return solid;
    }

    @FunctionalInterface
    interface OpaqueBlocks {
        boolean test(int x, int y, int z);
    }

    /**
     * Reject only when one solid block plane covers the entire projected box. A single
     * blocked ray would also reject water visible through a gap or around a headland.
     */
    static boolean occluded(Vec3 eye, AABB box, OpaqueBlocks blocks) {
        double dx = (box.minX + box.maxX) * 0.5 - eye.x;
        double dy = (box.minY + box.maxY) * 0.5 - eye.y;
        double dz = (box.minZ + box.maxZ) * 0.5 - eye.z;
        if (Math.abs(dx) >= Math.max(Math.abs(dy), Math.abs(dz))) {
            return behindPlane(0, eye.x, eye.y, eye.z, box.minX, box.maxX,
                    box.minY, box.maxY, box.minZ, box.maxZ, dx > 0, blocks);
        }
        if (Math.abs(dy) >= Math.abs(dz)) {
            return behindPlane(1, eye.y, eye.x, eye.z, box.minY, box.maxY,
                    box.minX, box.maxX, box.minZ, box.maxZ, dy > 0, blocks);
        }
        return behindPlane(2, eye.z, eye.x, eye.y, box.minZ, box.maxZ,
                box.minX, box.maxX, box.minY, box.maxY, dz > 0, blocks);
    }

    private static boolean behindPlane(int axis, double eye, double eyeU, double eyeV,
            double low, double high, double lowU, double highU, double lowV, double highV,
            boolean positive, OpaqueBlocks blocks) {
        double near = positive ? low - eye : eye - high;
        double far = positive ? high - eye : eye - low;
        int origin = Mth.floor(eye);
        for (int step : PLANES) {
            int slice = origin + (positive ? step : -step);
            double distance = Math.abs(slice + 0.5 - eye);
            if (distance >= near) break;
            double a = distance / far, b = distance / near;
            int minU = Mth.floor(eyeU + (lowU - eyeU) * (lowU < eyeU ? b : a) - 1e-5);
            int maxU = Mth.floor(eyeU + (highU - eyeU) * (highU > eyeU ? b : a) + 1e-5);
            int minV = Mth.floor(eyeV + (lowV - eyeV) * (lowV < eyeV ? b : a) - 1e-5);
            int maxV = Mth.floor(eyeV + (highV - eyeV) * (highV > eyeV ? b : a) + 1e-5);
            if ((maxU - minU + 1) * (maxV - minV + 1) > 64) break;
            if (covers(axis, slice, minU, maxU, minV, maxV, blocks)) return true;
        }
        return false;
    }

    private static boolean covers(int axis, int slice, int minU, int maxU, int minV, int maxV, OpaqueBlocks blocks) {
        for (int u = minU; u <= maxU; u++) {
            for (int v = minV; v <= maxV; v++) {
                if (!switch (axis) {
                    case 0 -> blocks.test(slice, u, v);
                    case 1 -> blocks.test(u, slice, v);
                    default -> blocks.test(u, v, slice);
                }) return false;
            }
        }
        return true;
    }
}
