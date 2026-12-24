package com.toin.piratesableseas.registry;

import com.toin.piratesableseas.SableSeasMod;
import com.toin.piratesableseas.item.SteelRopeItem;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SableSeasMod.MOD_ID);
    public static final DeferredItem<com.toin.piratesableseas.item.WoodenBucketItem> WOODEN_BUCKET = ITEMS.register("wooden_bucket",
            () -> new com.toin.piratesableseas.item.WoodenBucketItem(false, new Item.Properties().stacksTo(1)));
    public static final DeferredItem<com.toin.piratesableseas.item.WoodenBucketItem> WOODEN_WATER_BUCKET = ITEMS.register("wooden_water_bucket",
            () -> new com.toin.piratesableseas.item.WoodenBucketItem(true, new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> REPAIR_PLANK = ITEMS.register("repair_plank", () -> new Item(new Item.Properties()));
    public static final List<Supplier<? extends ItemLike>> TAB_ITEMS = new ArrayList<>();
    public static final DeferredItem<BlockItem> CABLE_GUIDE =
            ITEMS.register("cable_guide", () -> new BlockItem(ModBlocks.CABLE_GUIDE.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> CABLE_GUIDE_ELBOW =
            ITEMS.register("cable_guide_elbow", () -> new BlockItem(ModBlocks.CABLE_GUIDE_ELBOW.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> HAWSEHOLE =
            ITEMS.register("hawsehole", () -> new BlockItem(ModBlocks.HAWSEHOLE.get(), new Item.Properties()));
    public static final DeferredItem<SteelRopeItem> STEEL_ROPE =
            ITEMS.register("steel_rope", () -> new SteelRopeItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<BlockItem> ANCHOR =
            ITEMS.register("anchor", () -> new BlockItem(ModBlocks.ANCHOR.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> ANCHOR_HEAD =
            ITEMS.register("anchor_head", () -> new BlockItem(ModBlocks.ANCHOR_HEAD.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> ANCHOR_HEAD_SMALL =
            ITEMS.register("anchor_head_small", () -> new BlockItem(ModBlocks.ANCHOR_HEAD_SMALL.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> ANCHOR_HEAD_LARGE =
            ITEMS.register("anchor_head_large", () -> new BlockItem(ModBlocks.ANCHOR_HEAD_LARGE.get(), new Item.Properties()));

    static {
        TAB_ITEMS.add(WOODEN_BUCKET);
        TAB_ITEMS.add(WOODEN_WATER_BUCKET);
        TAB_ITEMS.add(REPAIR_PLANK);
        TAB_ITEMS.add(STEEL_ROPE);
        TAB_ITEMS.add(ANCHOR);
        TAB_ITEMS.add(ANCHOR_HEAD);
        TAB_ITEMS.add(ANCHOR_HEAD_SMALL);
        TAB_ITEMS.add(ANCHOR_HEAD_LARGE);
        TAB_ITEMS.add(CABLE_GUIDE);
        TAB_ITEMS.add(CABLE_GUIDE_ELBOW);
        TAB_ITEMS.add(HAWSEHOLE);
    }

    private ModItems() {}

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
    }
}
