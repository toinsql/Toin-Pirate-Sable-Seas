package com.toin.piratesableseas.surf;

import com.toin.piratesableseas.SableSeasMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Everything the surf hooks into. The mod itself calls {@link #init} and nothing else. */
public final class SurfModule {
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, SableSeasMod.MOD_ID);
    public static final DeferredHolder<SoundEvent, SoundEvent> BREAK = sound("surf_break"), WASH = sound("surf_wash");

    private SurfModule() {}

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(SableSeasMod.MOD_ID, name)));
    }

    public static void init(IEventBus mod, ModContainer container) {
        SOUNDS.register(mod);
        container.registerConfig(ModConfig.Type.SERVER, SurfConfig.SERVER, "sableseas-surf.toml");
        container.registerConfig(ModConfig.Type.CLIENT, SurfConfig.CLIENT, "sableseas-surf-client.toml");
        var bus = NeoForge.EVENT_BUS;
        bus.addListener((LevelTickEvent.Pre event) -> {
            if (event.getLevel() instanceof ServerLevel level) SurfServer.tick(level);
        });
        bus.addListener((LevelEvent.Unload event) -> {
            if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) SurfServer.clear();
        });
        if (FMLEnvironment.dist == Dist.CLIENT) com.toin.piratesableseas.client.SurfClient.init(mod);
    }
}
