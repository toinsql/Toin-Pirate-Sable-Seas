package com.toin.piratesableseas.registry;

import com.toin.piratesableseas.SableSeasMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SableSeasMod.MOD_ID);
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SABLESEAS_TAB =
            CREATIVE_TABS.register("sableseas_tab", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.sableseas"))
                    .icon(() -> Items.HEART_OF_THE_SEA.getDefaultInstance())
                    .displayItems((parameters, output) -> ModItems.TAB_ITEMS.forEach(item -> output.accept(item.get())))
                    .build());

    private ModCreativeTabs() {}

    public static void register(IEventBus bus) {
        CREATIVE_TABS.register(bus);
    }
}
