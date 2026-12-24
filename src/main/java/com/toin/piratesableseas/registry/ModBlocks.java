package com.toin.piratesableseas.registry;

import com.toin.piratesableseas.SableSeasMod;
import com.toin.piratesableseas.anchor.AnchorBlock;
import com.toin.piratesableseas.anchor.AnchorHeadBlock;
import com.toin.piratesableseas.anchor.AnchorSize;
import com.toin.piratesableseas.anchor.CableGuideBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SableSeasMod.MOD_ID);
    public static final DeferredBlock<CableGuideBlock> CABLE_GUIDE = BLOCKS.register("cable_guide", () ->
            new CableGuideBlock(BlockBehaviour.Properties.of().strength(3.0F).sound(SoundType.WOOD).noOcclusion(), false));
    public static final DeferredBlock<CableGuideBlock> CABLE_GUIDE_ELBOW = BLOCKS.register("cable_guide_elbow", () ->
            new CableGuideBlock(BlockBehaviour.Properties.of().strength(3.0F).sound(SoundType.WOOD).noOcclusion(), true));
    /** The same bore, cut through a plank of the bow so that the cable passes and the sea does not. */
    public static final DeferredBlock<CableGuideBlock> HAWSEHOLE = BLOCKS.register("hawsehole", () ->
            new CableGuideBlock(BlockBehaviour.Properties.of().strength(3.0F).sound(SoundType.WOOD).noOcclusion(), false));
    public static final DeferredBlock<AnchorBlock> ANCHOR = BLOCKS.register("anchor", () ->
            new AnchorBlock(BlockBehaviour.Properties.of().strength(4.0F).sound(SoundType.WOOD).noOcclusion()));
    public static final DeferredBlock<AnchorHeadBlock> ANCHOR_HEAD = BLOCKS.register("anchor_head", () ->
            new AnchorHeadBlock(BlockBehaviour.Properties.of().strength(15.0F).requiresCorrectToolForDrops().sound(SoundType.ANVIL).noOcclusion()));
    public static final DeferredBlock<AnchorHeadBlock> ANCHOR_HEAD_SMALL = BLOCKS.register("anchor_head_small", () ->
            new AnchorHeadBlock(BlockBehaviour.Properties.of().strength(15.0F).requiresCorrectToolForDrops().sound(SoundType.ANVIL).noOcclusion(), AnchorSize.SMALL));
    public static final DeferredBlock<AnchorHeadBlock> ANCHOR_HEAD_LARGE = BLOCKS.register("anchor_head_large", () ->
            new AnchorHeadBlock(BlockBehaviour.Properties.of().strength(15.0F).requiresCorrectToolForDrops().sound(SoundType.ANVIL).noOcclusion(), AnchorSize.LARGE));

    private ModBlocks() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
    }
}
