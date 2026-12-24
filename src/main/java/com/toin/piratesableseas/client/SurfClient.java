package com.toin.piratesableseas.client;

import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** Client side of the surf: listeners only. */
public final class SurfClient {
    private SurfClient() {}

    public static void init(IEventBus mod) {
        mod.addListener(SurfRenderer::registerShaders);
        mod.addListener((RegisterClientReloadListenersEvent event) -> event.registerReloadListener(SurfLooks.LOADER));
        var bus = NeoForge.EVENT_BUS;
        bus.addListener((ClientTickEvent.Post event) -> {
            var mc = Minecraft.getInstance();
            SurfWorld.tick(mc);
            SurfSounds.tick(mc);
        });
        // After the ocean, which draws at HIGH in the same stage.
        bus.addListener(EventPriority.LOW, SurfRenderer::render);
        bus.addListener((TagsUpdatedEvent event) -> Minecraft.getInstance().execute(SurfWorld::repaint));
        bus.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> SurfWorld.clear());
        bus.addListener((LevelEvent.Unload event) -> {
            if (event.getLevel().isClientSide()) SurfWorld.clear();
        });
    }
}
