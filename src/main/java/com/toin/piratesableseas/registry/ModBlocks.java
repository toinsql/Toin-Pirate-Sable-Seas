package com.toin.piratesableseas.registry;

import com.toin.piratesableseas.SableSeasMod;
import com.toin.piratesableseas.anchor.AnchorBlock;
import com.toin.piratesableseas.anchor.AnchorHeadBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SableSeasMod.MOD_ID);
    public static final DeferredBlock<AnchorBlock> ANCHOR = BLOCKS.register("anchor", () ->
            new AnchorBlock(BlockBehaviour.Properties.of().strength(4.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).noOcclusion()));
    public static final DeferredBlock<AnchorHeadBlock> ANCHOR_HEAD = BLOCKS.register("anchor_head", () ->
            new AnchorHeadBlock(BlockBehaviour.Properties.of().strength(4.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).noOcclusion()));

    private ModBlocks() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
    }
}
