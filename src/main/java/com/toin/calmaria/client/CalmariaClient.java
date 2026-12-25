package com.toin.calmaria.client;

import com.toin.calmaria.CalmariaMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.gui.*;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value=CalmariaMod.ID,dist=Dist.CLIENT)
public final class CalmariaClient {
    public CalmariaClient(IEventBus bus,ModContainer mod) {
        mod.registerConfig(ModConfig.Type.CLIENT,Looks.SPEC);
        mod.registerExtensionPoint(IConfigScreenFactory.class,ConfigurationScreen::new);
        bus.addListener((ModConfigEvent.Reloading e)->{ if(e.getConfig().getSpec()==Looks.SPEC) net.minecraft.client.Minecraft.getInstance().execute(Looks::changed); });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e)->Idle.tick());
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Pre e)->View.turn());
        // On the F3 screen, where a player looks for what weighs.
        NeoForge.EVENT_BUS.addListener((CustomizeGuiOverlayEvent.DebugText e)->{ if(View.lastAsked>0) e.getLeft().add("Calmaria: "+View.lastDrawn+" de "+View.lastAsked+" pedaços de navio desenhados"); });
    }
}
