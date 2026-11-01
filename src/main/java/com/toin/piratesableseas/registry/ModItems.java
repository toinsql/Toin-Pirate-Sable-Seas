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
    public static final List<Supplier<? extends ItemLike>> TAB_ITEMS = new ArrayList<>();
    public static final DeferredItem<SteelRopeItem> STEEL_ROPE =
            ITEMS.register("steel_rope", () -> new SteelRopeItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<BlockItem> ANCHOR =
            ITEMS.register("anchor", () -> new BlockItem(ModBlocks.ANCHOR.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> ANCHOR_HEAD =
            ITEMS.register("anchor_head", () -> new BlockItem(ModBlocks.ANCHOR_HEAD.get(), new Item.Properties()));

    static {
        TAB_ITEMS.add(STEEL_ROPE);
        TAB_ITEMS.add(ANCHOR);
        TAB_ITEMS.add(ANCHOR_HEAD);
    }

    private ModItems() {}

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
    }
}
