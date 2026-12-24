package com.toin.piratesableseas.surf;

import com.toin.piratesableseas.ocean.OceanEnvironment;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** The part of a chunk the surf depends on, read once from its blocks. The same on the client and on the server. */
public final class SurfColumns {
    /** Highest ground above the sea plane the water could ever climb. */
    private static final int RISE = 4;

    private final byte[] depth = new byte[256], top = new byte[256];
    /** One bit per biome cell of four by four columns. */
    private int ocean;
    public LevelChunk chunk;
    /** One of the blocks changed since. */
    public boolean stale;
    /** Free for the owner: when these columns last came out different. */
    public int version;

    private SurfColumns() {}

    public boolean same(SurfColumns o) {
        return o != null && ocean == o.ocean && Arrays.equals(depth, o.depth) && Arrays.equals(top, o.top);
    }

    /** Whether a block at this height can change what is read here. */
    public static boolean matters(int y, int sea) {
        return y >= sea - SurfTerrain.MAX_DEPTH - 1 && y <= sea + RISE + 2;
    }

    public static SurfColumns read(LevelChunk chunk, int sea) {
        var out = new SurfColumns();
        var pos = new BlockPos.MutableBlockPos();
        out.chunk = chunk;
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        for (int i = 0; i < 16; i++) {
            var biome = chunk.getNoiseBiome((x0 >> 2) + (i >> 2), sea - 1 >> 2, (z0 >> 2) + (i & 3));
            if (OceanEnvironment.isStrictOceanBiome(biome)) out.ocean |= 1 << i;
        }
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            int i = x * 16 + z;
            pos.set(x0 + x, sea - 1, z0 + z);
            if (water(chunk, pos)) {
                int least = 1, most = SurfTerrain.MAX_DEPTH;
                while (least < most) {
                    int middle = least + most + 1 >> 1;
                    pos.setY(sea - middle);
                    if (water(chunk, pos)) least = middle; else most = middle - 1;
                }
                out.depth[i] = (byte) least;
            } else {
                out.top[i] = top(chunk, pos, sea);
            }
        }
        return out;
    }

    private static boolean water(LevelChunk chunk, BlockPos pos) {
        return chunk.getFluidState(pos).is(FluidTags.WATER);
    }

    private static byte top(LevelChunk chunk, BlockPos.MutableBlockPos pos, int sea) {
        int top = SurfTerrain.BLOCKED;
        for (int up = 0; up <= RISE; up++) {
            pos.setY(sea - 1 + up);
            int height = height(chunk, pos, chunk.getBlockState(pos));
            if (height < 0) return (byte) top;
            top = (up - 1) * SurfTerrain.UNITS + height;
            if (height < SurfTerrain.UNITS) return (byte) top;
        }
        return SurfTerrain.BLOCKED;
    }

    /** Height of the block's top in sixteenths if it covers its whole cell, -1 for plants, posts and air. */
    private static int height(LevelChunk chunk, BlockPos pos, BlockState state) {
        if (state.isAir()) return -1;
        if (state.isCollisionShapeFullBlock(chunk, pos)) return SurfTerrain.UNITS;
        var shape = state.getCollisionShape(chunk, pos);
        if (shape.isEmpty()) return -1;
        var box = shape.bounds();
        if (box.minX > 0.13 || box.maxX < 0.87 || box.minZ > 0.13 || box.maxZ < 0.87) return -1;
        return Math.clamp(Math.round(box.maxY * SurfTerrain.UNITS), 1, SurfTerrain.UNITS);
    }

    /** Lays the known chunks out as the window the solver wants for the tile at x, z. */
    public static void window(Long2ObjectOpenHashMap<SurfColumns> known, int x, int z, SurfTerrain out) {
        int chunks = SurfSolver.W / 16, x0 = x - SurfSolver.MARGIN >> 4, z0 = z - SurfSolver.MARGIN >> 4;
        for (int cx = 0; cx < chunks; cx++) for (int cz = 0; cz < chunks; cz++) {
            var columns = known.get(ChunkPos.asLong(x0 + cx, z0 + cz));
            for (int i = 0; i < 16; i++) {
                int to = out.index(cx * 16 + i, cz * 16);
                if (columns == null) {
                    Arrays.fill(out.depth, to, to + 16, SurfTerrain.UNLOADED);
                    Arrays.fill(out.top, to, to + 16, (byte) 0);
                    Arrays.fill(out.ocean, to, to + 16, false);
                    continue;
                }
                System.arraycopy(columns.depth, i * 16, out.depth, to, 16);
                System.arraycopy(columns.top, i * 16, out.top, to, 16);
                for (int k = 0; k < 16; k++) out.ocean[to + k] = (columns.ocean >> (i >> 2) * 4 + (k >> 2) & 1) != 0;
            }
        }
    }
}
