package com.toin.piratesableseas.client;

import java.util.Arrays;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;

/** Shares visibility across all quads whose lower corner lies in one chunk. */
final class OceanTileVisibility {
    private static final int WIDTH = 66;
    private static final java.util.function.Predicate<BlockState> WATER =
            state -> state.getFluidState().is(FluidTags.WATER);

    private final byte[] water = new byte[WIDTH * WIDTH];
    private final byte[] visible = new byte[WIDTH * WIDTH];
    private WaterRenderVisibility view;
    private int fromX, fromZ;
    private int toX, toZ;
    private double minY, maxY;

    boolean prepare(ClientLevel level, WaterRenderVisibility view, int x, int z, int radius,
            int waterY, double minY, double maxY) {
        this.view = view;
        this.minY = minY;
        this.maxY = maxY;
        fromX = (x - radius) >> 4;
        fromZ = (z - radius) >> 4;
        toX = ((x + radius - 1) >> 4) + 1;
        toZ = ((z + radius - 1) >> 4) + 1;
        Arrays.fill(water, (byte) 0);
        Arrays.fill(visible, (byte) 0);
        if (!view.inView(new AABB(x - radius - 2, minY, z - radius - 2,
                x + radius + 2, maxY, z + radius + 2))) return false;

        // Check around the camera first, so open ocean usually finishes in one tile.
        if (mayContainVisibleWater(level, x >> 4, z >> 4, waterY)) return true;
        for (int cx = fromX; cx < toX; cx++) {
            for (int cz = fromZ; cz < toZ; cz++) {
                if (mayContainVisibleWater(level, cx, cz, waterY)) return true;
            }
        }
        return false;
    }

    boolean hidden(int blockX, int blockZ) {
        return view != null && !visible(blockX >> 4, blockZ >> 4);
    }

    private boolean mayContainVisibleWater(ClientLevel level, int cx, int cz, int y) {
        // The last row/column of vertices belongs to the next chunk, including on the far LOD.
        return (containsWater(level, cx, cz, y) || containsWater(level, cx + 1, cz, y)
                || containsWater(level, cx, cz + 1, y) || containsWater(level, cx + 1, cz + 1, y))
                && visible(cx, cz);
    }

    private boolean containsWater(ClientLevel level, int cx, int cz, int y) {
        int index = index(cx, cz);
        if (water[index] == 0) {
            var chunk = level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
            water[index] = chunk != null && !chunk.isOutsideBuildHeight(y)
                    && chunk.getSection(chunk.getSectionIndex(y)).maybeHas(WATER) ? (byte) 1 : (byte) -1;
        }
        return water[index] > 0;
    }

    private boolean visible(int cx, int cz) {
        int index = index(cx, cz);
        if (visible[index] == 0) {
            int x = cx << 4, z = cz << 4;
            visible[index] = view.hidden(new AABB(x - 2, minY, z - 2, x + 18, maxY, z + 18))
                    ? (byte) -1 : (byte) 1;
        }
        return visible[index] > 0;
    }

    private int index(int cx, int cz) {
        return (cx - fromX) * WIDTH + cz - fromZ;
    }
}
