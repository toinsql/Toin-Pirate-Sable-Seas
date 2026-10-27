package com.toin.piratesableseas;

import com.toin.piratesableseas.client.SableSeasClient;
import com.toin.piratesableseas.command.WaveCommands;
import com.toin.piratesableseas.network.OceanConfigSyncPayload;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Main entrypoint for Toin Pirate Sable Seas on NeoForge 1.21.1.
 */
@Mod(SableSeasMod.MOD_ID)
public class SableSeasMod {

    public static final String MOD_ID = "sableseas";

    public SableSeasMod(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.CLIENT, SableSeasConfig.CLIENT_SPEC);

        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::registerPayloads);

        // Register client listeners safely only on physical client
        if (FMLEnvironment.dist == Dist.CLIENT) {
            SableSeasClient.init(modEventBus, modContainer);
        }

        // Register gameplay level tick listener for deterministic weather modulation and hydrodynamics
        NeoForge.EVENT_BUS.addListener(this::onLevelTick);
        NeoForge.EVENT_BUS.addListener(WaveCommands::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(this::onPlayerLoggedIn);
    }

    private void registerPayloads(final RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(MOD_ID);
        registrar.playToClient(
                OceanConfigSyncPayload.TYPE,
                OceanConfigSyncPayload.STREAM_CODEC,
                OceanConfigSyncPayload::handle
        );
        registrar.playToClient(
                com.toin.piratesableseas.network.FoamConfigSyncPayload.TYPE,
                com.toin.piratesableseas.network.FoamConfigSyncPayload.STREAM_CODEC,
                com.toin.piratesableseas.network.FoamConfigSyncPayload::handle
        );
    }

    private void onPlayerLoggedIn(final PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            try {
                PacketDistributor.sendToPlayer(player, new com.toin.piratesableseas.network.FoamConfigSyncPayload(
                        com.toin.piratesableseas.ocean.FoamSettings.get()));
            } catch (Throwable ignored) {}
            try {
                PacketDistributor.sendToPlayer(player, new OceanConfigSyncPayload(GerstnerOcean.getConfig()));
            } catch (Throwable ignored) {}
        }
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        // Initialize default wave parameters
        GerstnerOcean.resetToDefaultOctaves();
    }

    /**
     * Synchronizes weather parameters with wave intensity deterministically without network packet overhead.
     */
    public void onLevelTick(LevelTickEvent.Post event) {
        Level level = event.getLevel();
        if (level.dimension() == Level.OVERWORLD) {
            // Deterministic calculation: Overworld weather scales swell height
            double targetIntensity = 1.0;
            if (level.isThundering()) {
                targetIntensity = 1.85; // Heavy swells during thunderstorm
            } else if (level.isRaining()) {
                targetIntensity = 1.35; // Choppy waves during rain
            }

            // Smooth transition to avoid sudden height jumps
            double current = GerstnerOcean.getWeatherIntensity();
            double smoothed = current + (targetIntensity - current) * 0.01;
            GerstnerOcean.setWeatherIntensity(smoothed);
            GerstnerOcean.setSeaLevel(level.getSeaLevel());
            GerstnerOcean.setCurrentWorldTime(level.getGameTime());
        }

        if (level.dimension() == Level.OVERWORLD && level instanceof ServerLevel serverLevel) {
            SableSubLevelHandler.onServerLevelTick(serverLevel);
        }
    }

}
