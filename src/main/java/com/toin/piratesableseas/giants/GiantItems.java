package com.toin.piratesableseas.giants;

import com.toin.piratesableseas.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.*;
import net.minecraft.world.food.*;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.registries.DeferredItem;

/** What is taken from the giants. */
public final class GiantItems {
    /** Tools that carve a carcass quickest. */
    public static final TagKey<Item> KNIVES=TagKey.create(Registries.ITEM,ResourceLocation.fromNamespaceAndPath("sableseas","carving_knives"));
    public static final DeferredItem<Item> MEAT=item("giant_meat",new Item.Properties().food(new FoodProperties.Builder().nutrition(4).saturationModifier(.3f).build()));
    public static final DeferredItem<Item> STEAK=item("giant_steak",new Item.Properties().food(new FoodProperties.Builder().nutrition(12).saturationModifier(1).build()));
    public static final DeferredItem<Item> BONE=item("giant_bone",new Item.Properties());
    public static final DeferredItem<Item> KNIFE=add(ModItems.ITEMS.register("carving_knife",()->new SwordItem(Tiers.IRON,new Item.Properties().durability(420).attributes(SwordItem.createAttributes(Tiers.IRON,3,-2)))));
    public static final DeferredItem<Item> ARM=item("kraken_arm",new Item.Properties().food(new FoodProperties.Builder().nutrition(5).saturationModifier(.6f).effect(()->new MobEffectInstance(MobEffects.WATER_BREATHING,900),1).build()));
    public static final DeferredItem<Item> SCALE=item("moon_scale",new Item.Properties()),BLUBBER=item("blubber",new Item.Properties());
    private GiantItems() {}
    static void init() { Trophies.init(); }
    private static DeferredItem<Item> item(String name,Item.Properties p) { return add(ModItems.ITEMS.register(name,()->new Item(p))); }
    static DeferredItem<Item> add(DeferredItem<? extends Item> item) {
        ModItems.TAB_ITEMS.add(item);
        @SuppressWarnings("unchecked") var out=(DeferredItem<Item>)item;
        return out;
    }
}
