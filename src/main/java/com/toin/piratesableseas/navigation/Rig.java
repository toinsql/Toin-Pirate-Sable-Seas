package com.toin.piratesableseas.navigation;

import com.toin.piratesableseas.registry.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.*;

public enum Rig {
    MAST, YARD, HELM, RUDDER, KEEL, WIND_CHICKEN, SAIL_WINCH, SAIL_LOFT, MAST_HOOP, CLEAT, STAY,
    RATLINES, MAST_BASE, MAST_BAND, BOOM;

    public final DeferredBlock<RigBlock> block;

    Rig() {
        String id = name().toLowerCase(java.util.Locale.ROOT);
        block = ModBlocks.BLOCKS.register(id, () -> new RigBlock(this,
                BlockBehaviour.Properties.of().strength(2.5f).noOcclusion().sound(SoundType.WOOD)));
        ModItems.TAB_ITEMS.add(ModItems.ITEMS.register(id, () -> new BlockItem(block.get(), new Item.Properties())));
    }

    public boolean carrier() { return this == YARD || this == MAST_HOOP || this == STAY || this == BOOM; }
    boolean passive() { return this == MAST || this == RATLINES || this == MAST_BASE || this == MAST_BAND; }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RigEntity>> TYPE =
            ModBlockEntities.BLOCK_ENTITIES.register("rig", () -> BlockEntityType.Builder.of(RigEntity::new,
                    java.util.Arrays.stream(values()).map(r -> r.block.get()).toArray(Block[]::new)).build(null));

    private static DeferredItem<Item> item(String id) {
        var item = ModItems.ITEMS.register(id, () -> new Item(new Item.Properties().stacksTo(1)));
        ModItems.TAB_ITEMS.add(item);
        return item;
    }

    public static final DeferredItem<Item> SAIL = item("cut_sail");
    public static final DeferredItem<Item> PATCH = item("sail_patch");
    public static final DeferredItem<Item> KIT = item("ship_repair_kit");
    public static final DeferredItem<Item> EXTENDER = item("repair_extender");
    public static final DeferredItem<SheetTool> TOOL = ModItems.ITEMS.register("rigging_tool", SheetTool::new);
    public static void init() { ModItems.TAB_ITEMS.add(TOOL); }
}
