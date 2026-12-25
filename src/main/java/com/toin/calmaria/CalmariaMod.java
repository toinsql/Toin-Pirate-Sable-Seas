package com.toin.calmaria;

import com.mojang.logging.LogUtils;
import com.toin.calmaria.rest.RestKeeper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.*;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@Mod(CalmariaMod.ID)
public final class CalmariaMod {
    public static final String ID="calmaria";
    public static final Logger LOG=LogUtils.getLogger();

    public CalmariaMod(IEventBus bus,ModContainer mod) {
        mod.registerConfig(ModConfig.Type.SERVER,Settings.SPEC);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,(ServerTickEvent.Post e)->Meter.endTick());
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e)->{ Meter.clear(); Relief.clear(); com.toin.calmaria.crowd.Around.clear(); });
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload e)->{ if(e.getLevel() instanceof ServerLevel l) RestKeeper.forget(l); });
        NeoForge.EVENT_BUS.addListener(Command::register);
    }
}
