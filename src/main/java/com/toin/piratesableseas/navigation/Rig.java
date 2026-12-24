package com.toin.piratesableseas.navigation;

import com.toin.piratesableseas.registry.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.*;

public enum Rig {
    MAST, YARD, HELM, RUDDER, KEEL, WIND_CHICKEN, SAIL_WINCH, SAIL_LOFT, MAST_HOOP, CLEAT, STAY,
    RATLINES, MAST_BASE, MAST_BAND, BOOM, PULLEY, SWEEP,
    BOWSPRIT, BEAKHEAD, CUTWATER, FIGUREHEAD, RAM,
    BILGE_PUMP, SCUPPER, FENDER, SHIP_BELL, CROWS_NEST, BINNACLE, BOLLARD, DAVIT, SHIP_LANTERN;

    public final DeferredBlock<RigBlock> block;

    Rig() {
        String id = name().toLowerCase(java.util.Locale.ROOT);
        block = ModBlocks.BLOCKS.register(id, () -> RigBlock.make(this,
                properties()));
        ModItems.TAB_ITEMS.add(ModItems.ITEMS.register(id, () -> new BlockItem(block.get(), new Item.Properties())));
    }

    private BlockBehaviour.Properties properties() {
        var props=BlockBehaviour.Properties.of().strength(2.5f).noOcclusion().sound(SoundType.WOOD);
        if(this==RAM) props.strength(5,30);
        if(this==SHIP_LANTERN) props.lightLevel(s->s.getValue(Fittings.ON)?15:0);
        return this==YARD ? props.dynamicShape() : props;
    }

    boolean mast() { return this==MAST || this==MAST_BAND || this==MAST_BASE || this==MAST_HOOP; }
    public boolean carrier() { return this == YARD || this == MAST_HOOP || this == STAY || this == BOOM || this == BOWSPRIT; }
    /** Where the foot of a jib or of a staysail is made fast. */
    boolean headstay() { return this==STAY || this==BOWSPRIT; }
    /** Working parts of the bow and of the deck, minded by {@link Fittings}. */
    boolean fitting() { return ordinal()>=BOWSPRIT.ordinal(); }
    /** Comes in four figures, or with four colours of glass. */
    boolean styled() { return this==FIGUREHEAD || this==SHIP_LANTERN; }
    /** Shows on the block whether it is at work. The bowsprit shows its tip. */
    boolean switched() { return this==SHIP_LANTERN || this==SHIP_BELL || this==BINNACLE || this==BOWSPRIT; }
    boolean passive() { return this == MAST || this == RATLINES || this == MAST_BASE || this==CUTWATER || this==RAM || this==FENDER; }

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
    public static final DeferredBlock<DeckWheel> WHEEL=ModBlocks.BLOCKS.register("deck_wheel",
            ()->new DeckWheel(BlockBehaviour.Properties.of().strength(3).sound(SoundType.WOOD).noOcclusion()));
    public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<DeckWheel.Drive>> DRIVE=
            ModBlockEntities.BLOCK_ENTITIES.register("deck_wheel",()->BlockEntityType.Builder.of(DeckWheel.Drive::new,WHEEL.get()).build(null));
    public static void init() {
        ModItems.TAB_ITEMS.add(ModItems.ITEMS.register("deck_wheel",()->new BlockItem(WHEEL.get(),new Item.Properties())));
        ModItems.TAB_ITEMS.add(TOOL);
    }
}
