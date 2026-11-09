package com.toin.piratesableseas.registry;

import com.toin.piratesableseas.SableSeasMod;
import com.toin.piratesableseas.anchor.AnchorBlockEntity;
import com.toin.piratesableseas.anchor.AnchorHeadBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SableSeasMod.MOD_ID);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AnchorBlockEntity>> ANCHOR =
            BLOCK_ENTITIES.register("anchor", () -> BlockEntityType.Builder.of(AnchorBlockEntity::new, ModBlocks.ANCHOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AnchorHeadBlockEntity>> ANCHOR_HEAD =
            BLOCK_ENTITIES.register("anchor_head", () -> BlockEntityType.Builder.of(AnchorHeadBlockEntity::new, ModBlocks.ANCHOR_HEAD.get(), ModBlocks.ANCHOR_HEAD_SMALL.get(), ModBlocks.ANCHOR_HEAD_LARGE.get()).build(null));

    private ModBlockEntities() {}

    public static void register(IEventBus bus) {
        BLOCK_ENTITIES.register(bus);
    }
}
