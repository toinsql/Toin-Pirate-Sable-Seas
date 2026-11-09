package com.toin.piratesableseas.anchor;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Seabed materials soft enough for an ordinary anchor to bite. */
final class AnchorGroundMaterial {
    private AnchorGroundMaterial() {}

    static boolean canGrip(BlockState state) {
        return state != null && (state.is(BlockTags.DIRT) || state.is(BlockTags.SAND)
                || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY));
    }
}
