package com.toin.piratesableseas.registry;

import com.toin.piratesableseas.SableSeasMod;
import dev.simulated_team.simulated.registrate.SimulatedRegistrate;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/** The shipyard shelf inside the Aeronautics tab, under the ones of Simulated, Aeronautics and Offroad. Nine to a row, from the keel up. */
public final class ShipSection {
    public static final ResourceLocation ID=ResourceLocation.fromNamespaceAndPath(SableSeasMod.MOD_ID,"sable_seas");
    private static final String[] SHELF={
            // Hull and bow
            "hull_panel,bulkhead,bilge,cutwater,beakhead,bowsprit,figurehead,ram,hawsehole",
            // Masts and what holds a sail
            "mast_base,mast,mast_band,yard,mast_hoop,stay,boom,ratlines,sail_loft",
            // Sails, ropes and steering
            "cut_sail,rigging_tool,sail_winch,pulley,cleat,deck_wheel,rudder,keel,sweep",
            // Deck
            "binnacle,crows_nest,wind_chicken,ship_bell,ship_lantern,bilge_pump,scupper,davit,hull_gauge",
            // Anchor and quay
            "anchor,anchor_head_small,anchor_head,anchor_head_large,steel_rope,cable_guide,cable_guide_elbow,bollard,fender",
            // Lava hull and repairs
            "obsidian_plate,obsidian_bilge,obsidian_seal,obsidian_propeller,obsidian_patch,repair_plank,wooden_bucket,sail_patch,ship_repair_kit",
            "repair_extender,naval_manual"};
    private ShipSection() {}
    public static List<String> items() { return List.of(String.join(",",SHELF).split(",")); }

    public static void add() {
        try {
            for(var name:items()) {
                var id=ResourceLocation.fromNamespaceAndPath(SableSeasMod.MOD_ID,name);
                SimulatedRegistrate.ITEM_TO_SECTION.put(id,ID);
                SimulatedRegistrate.TAB_ITEMS.add((Supplier<Item>)()->BuiltInRegistries.ITEM.get(id));
            }
        } catch(LinkageError e) {
            // Another build of Simulated without that shelf. Everything is still in the tab of this mod.
            org.slf4j.LoggerFactory.getLogger(ShipSection.class).warn("The Aeronautics tab of this version has no sections",e);
        }
    }
}
