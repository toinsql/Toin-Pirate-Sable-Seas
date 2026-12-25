package com.toin.piratesableseas;

import com.toin.piratesableseas.client.SableSeasClient;
import com.toin.piratesableseas.command.WaveCommands;
import com.toin.piratesableseas.network.CurrentConfigSyncPayload;
import com.toin.piratesableseas.network.CoastalWaveSyncPayload;
import com.toin.piratesableseas.network.FoamConfigSyncPayload;
import com.toin.piratesableseas.network.LakeEnclosureSyncPayload;
import com.toin.piratesableseas.network.OceanConfigSyncPayload;
import com.toin.piratesableseas.ocean.CoastalWaveField;
import com.toin.piratesableseas.ocean.FoamSettings;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.RegionalSea;
import com.toin.piratesableseas.ocean.LakeEnclosureScheduler;
import com.toin.piratesableseas.ocean.WaterEnclosureDetector;
import com.toin.piratesableseas.registry.ModBlockEntities;
import com.toin.piratesableseas.registry.ModBlocks;
import com.toin.piratesableseas.registry.ModCreativeTabs;
import com.toin.piratesableseas.registry.ModItems;
import com.toin.piratesableseas.registry.ModEntities;
import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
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
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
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
        com.toin.piratesableseas.navigation.Rig.init();
        com.toin.piratesableseas.hull.NavalParts.init();
        com.toin.piratesableseas.crew.CrewModule.init(modEventBus, modContainer);
        com.toin.piratesableseas.surf.SurfModule.init(modEventBus, modContainer);
        com.toin.piratesableseas.giants.GiantsModule.init(modEventBus, modContainer);
        com.toin.piratesableseas.water.WaterModule.init(modEventBus, modContainer);
        ModBlocks.register(modEventBus);
        ModItems.register(modEventBus);
        ModEntities.register(modEventBus);
        com.toin.piratesableseas.registry.ModSounds.register(modEventBus);
        ModBlockEntities.register(modEventBus);
        ModCreativeTabs.register(modEventBus);

        modContainer.registerConfig(ModConfig.Type.CLIENT, SableSeasConfig.CLIENT_SPEC);
        modContainer.registerConfig(ModConfig.Type.CLIENT, com.toin.piratesableseas.client.Quality.SPEC, "sableseas-qualidade.toml");
        modContainer.registerConfig(ModConfig.Type.COMMON, SableSeasConfig.COMMON_SPEC);
        modContainer.registerConfig(ModConfig.Type.SERVER, SableSeasConfig.SERVER_SPEC);

        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::registerPayloads);

        // Register client listeners safely only on physical client
        if (FMLEnvironment.dist == Dist.CLIENT) {
            SableSeasClient.init(modEventBus, modContainer);
        }

        // Register gameplay level tick listener for deterministic weather modulation and hydrodynamics
        NeoForge.EVENT_BUS.addListener(this::onLevelTick);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStartingEvent event) ->
                RegionalSea.loadProfiles(SableSeasConfig.marineProfiles.get()));
        NeoForge.EVENT_BUS.addListener(WaveCommands::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(this::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(com.toin.piratesableseas.entity.ThrowWaterEvents::onRightClickItem);
        NeoForge.EVENT_BUS.addListener(com.toin.piratesableseas.entity.ThrowWaterEvents::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(com.toin.piratesableseas.flood.ShipFloodManager::removeLava);
        NeoForge.EVENT_BUS.addListener(com.toin.piratesableseas.hull.HullDamageManager::repair);
        NeoForge.EVENT_BUS.addListener(com.toin.piratesableseas.hull.HullDamageManager::projectile);
        NeoForge.EVENT_BUS.addListener(com.toin.piratesableseas.navigation.NavalCombat::projectile);
        NeoForge.EVENT_BUS.addListener(com.toin.piratesableseas.navigation.Navigation::inspectWheel);
        NeoForge.EVENT_BUS.addListener(com.toin.piratesableseas.navigation.Navigation::projectileFlight);
        NeoForge.EVENT_BUS.addListener(com.toin.piratesableseas.navigation.NavalCombat::explosion);
        NeoForge.EVENT_BUS.addListener((BlockEvent.BreakEvent event) -> com.toin.piratesableseas.hull.HullDamageManager.edited(event));
        NeoForge.EVENT_BUS.addListener((BlockEvent.EntityPlaceEvent event) -> com.toin.piratesableseas.hull.HullDamageManager.edited(event));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player)
                com.toin.piratesableseas.flood.ShipFloodManager.syncPlayer(player);
            if (event.getEntity() instanceof ServerPlayer player) {
                com.toin.piratesableseas.flood.SurfaceFloodData.sync(player);
                com.toin.piratesableseas.hull.HullDamageManager.sync(player);
            }
        });
        NeoForge.EVENT_BUS.addListener(this::onChunkSent);
        NeoForge.EVENT_BUS.addListener((BlockEvent.EntityPlaceEvent event) -> invalidateHull(event));
        NeoForge.EVENT_BUS.addListener((BlockEvent.BreakEvent event) -> invalidateHull(event));
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Pre event) -> {
            if (event.getLevel() instanceof ServerLevel level) {
                LakeEnclosureScheduler.tick(level);
                CoastalWaveField.tick(level);
            }
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.level.ChunkEvent.Load event) -> {
            if(event.getLevel() instanceof Level level && event.getChunk() instanceof net.minecraft.world.level.chunk.LevelChunk chunk)
                RegionalSea.chunk(level,chunk,true);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.level.ChunkEvent.Unload event) -> {
            if(event.getLevel() instanceof Level level && event.getChunk() instanceof net.minecraft.world.level.chunk.LevelChunk chunk)
                RegionalSea.chunk(level,chunk,false);
        });
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload event) -> {
            if (event.getLevel() instanceof Level level) {
                if (level instanceof ServerLevel server) {
                    LakeEnclosureScheduler.unload(server);
                    com.toin.piratesableseas.flood.ShipFloodManager.unload(server);
                }
                RegionalSea.unload(level);
                CoastalWaveField.unload(level);
                com.toin.piratesableseas.hull.HullInteriorManager.unload(level);
                com.toin.piratesableseas.hull.HullInteriorQuery.unload(level);
            }
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.TagsUpdatedEvent event) -> CoastalWaveField.forgetKinds());
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Load event) -> {
            if (event.getLevel() instanceof ServerLevel level) {
                ChunkPos pos = event.getChunk().getPos();
                CoastalWaveField.terrainChanged(level, pos.x, pos.z);
            }
        });
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Unload event) -> {
            if (event.getLevel() instanceof ServerLevel level) {
                ChunkPos pos = event.getChunk().getPos();
                CoastalWaveField.terrainChanged(level, pos.x, pos.z);
            }
        });
        NeoForge.EVENT_BUS.addListener((BlockEvent.NeighborNotifyEvent event) -> {
            if (event.getLevel() instanceof ServerLevel level
                    && event.getPos().getY() >= level.getSeaLevel() - 1 - WaterEnclosureDetector.MAX_DEPTH_SCAN
                    && event.getPos().getY() <= level.getSeaLevel() + 3) {
                CoastalWaveField.terrainChanged(level, event.getPos().getX() >> 4, event.getPos().getZ() >> 4);
            }
        });
    }

    private static void invalidateHull(BlockEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        try {
            Object sublevel = dev.ryanhcode.sable.Sable.HELPER.getContaining(level, event.getPos());
            if (sublevel != null) com.toin.piratesableseas.hull.HullInteriorManager.invalidate(level, sublevel);
        } catch (Throwable ignored) {}
    }

    private void registerPayloads(final RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(MOD_ID).versioned("2");
        registrar.playToClient(com.toin.piratesableseas.hull.HullReading.TYPE,
                com.toin.piratesableseas.hull.HullReading.CODEC,
                com.toin.piratesableseas.hull.HullReading::handle);
        registrar.playToClient(com.toin.piratesableseas.navigation.WindSample.TYPE,
                com.toin.piratesableseas.navigation.WindSample.CODEC,
                com.toin.piratesableseas.navigation.WindSample::handle);
        registrar.playBidirectional(com.toin.piratesableseas.navigation.WinchControl.TYPE,
                com.toin.piratesableseas.navigation.WinchControl.CODEC,
                com.toin.piratesableseas.navigation.WinchControl::handle);
        registrar.playBidirectional(com.toin.piratesableseas.navigation.WheelControl.TYPE,
                com.toin.piratesableseas.navigation.WheelControl.CODEC,
                com.toin.piratesableseas.navigation.WheelControl::handle);
        registrar.playToServer(com.toin.piratesableseas.navigation.SheetInput.TYPE,
                com.toin.piratesableseas.navigation.SheetInput.CODEC,
                com.toin.piratesableseas.navigation.SheetInput::handle);
        registrar.playToServer(com.toin.piratesableseas.navigation.LoftEdit.TYPE,
                com.toin.piratesableseas.navigation.LoftEdit.CODEC,
                com.toin.piratesableseas.navigation.LoftEdit::handle);
        registrar.playToClient(com.toin.piratesableseas.network.HullDamagePayload.TYPE,
                com.toin.piratesableseas.network.HullDamagePayload.STREAM_CODEC, com.toin.piratesableseas.network.HullDamagePayload::handle);
        registrar.playToClient(com.toin.piratesableseas.network.HullLeakPayload.TYPE,
                com.toin.piratesableseas.network.HullLeakPayload.STREAM_CODEC, com.toin.piratesableseas.network.HullLeakPayload::handle);
        registrar.playToClient(com.toin.piratesableseas.network.SurfaceFloodPayload.TYPE,
                com.toin.piratesableseas.network.SurfaceFloodPayload.STREAM_CODEC, com.toin.piratesableseas.network.SurfaceFloodPayload::handle);
        registrar.playToClient(com.toin.piratesableseas.network.WaterSprayPayload.TYPE,
                com.toin.piratesableseas.network.WaterSprayPayload.STREAM_CODEC, com.toin.piratesableseas.network.WaterSprayPayload::handle);
        registrar.playToClient(com.toin.piratesableseas.network.FloodSyncPayload.TYPE,
                com.toin.piratesableseas.network.FloodSyncPayload.STREAM_CODEC,
                com.toin.piratesableseas.network.FloodSyncPayload::handle);
        registrar.playToClient(com.toin.piratesableseas.network.AnchorImpactPayload.TYPE,
                com.toin.piratesableseas.network.AnchorImpactPayload.STREAM_CODEC,
                com.toin.piratesableseas.network.AnchorImpactPayload::handle);
        registrar.playToClient(com.toin.piratesableseas.network.CapstanAnimationPayload.TYPE,
                com.toin.piratesableseas.network.CapstanAnimationPayload.STREAM_CODEC,
                com.toin.piratesableseas.network.CapstanAnimationPayload::handle);
        registrar.playToClient(com.toin.piratesableseas.network.CapstanControlPayload.TYPE,
                com.toin.piratesableseas.network.CapstanControlPayload.STREAM_CODEC,
                com.toin.piratesableseas.network.CapstanControlPayload::handle);
        registrar.playToServer(com.toin.piratesableseas.network.CapstanInputPayload.TYPE,
                com.toin.piratesableseas.network.CapstanInputPayload.STREAM_CODEC,
                com.toin.piratesableseas.network.CapstanInputPayload::handle);
        registrar.playToClient(CoastalWaveSyncPayload.TYPE, CoastalWaveSyncPayload.STREAM_CODEC, CoastalWaveSyncPayload::handle);
        registrar.playToClient(
                OceanConfigSyncPayload.TYPE,
                OceanConfigSyncPayload.STREAM_CODEC,
                OceanConfigSyncPayload::handle
        );
        registrar.playToClient(
                FoamConfigSyncPayload.TYPE,
                FoamConfigSyncPayload.STREAM_CODEC,
                FoamConfigSyncPayload::handle
        );
        registrar.playToClient(
                LakeEnclosureSyncPayload.TYPE,
                LakeEnclosureSyncPayload.STREAM_CODEC,
                LakeEnclosureSyncPayload::handle
        );
        registrar.playToClient(
                CurrentConfigSyncPayload.TYPE,
                CurrentConfigSyncPayload.STREAM_CODEC,
                CurrentConfigSyncPayload::handle
        );
    }

    private void onPlayerLoggedIn(final PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            com.toin.piratesableseas.flood.SurfaceFloodData.sync(player);
            com.toin.piratesableseas.hull.HullDamageManager.sync(player);
            com.toin.piratesableseas.flood.ShipFloodManager.syncPlayer(player);
            try {
                PacketDistributor.sendToPlayer(player, new FoamConfigSyncPayload(FoamSettings.get()));
            } catch (Throwable ignored) {}
            try {
                PacketDistributor.sendToPlayer(player, new OceanConfigSyncPayload(GerstnerOcean.getConfig()));
                RegionalSea.sync(player);
            } catch (Throwable ignored) {}
            try {
                PacketDistributor.sendToPlayer(player, CurrentConfigSyncPayload.current());
            } catch (Throwable ignored) {}
            try {
                if (player.level() instanceof ServerLevel serverLevel) {
                    int pcx = player.chunkPosition().x;
                    int pcz = player.chunkPosition().z;
                    LakeEnclosureScheduler.watch(player, serverLevel, pcx, pcz, 2);
                }
            } catch (Throwable ignored) {}
        }
    }

    private void onChunkSent(final ChunkWatchEvent.Sent event) {
        ServerPlayer player = event.getPlayer();
        ServerLevel level = event.getLevel();
        if (player.level() != level) return;
        ChunkPos pos = event.getPos();
        LakeEnclosureScheduler.watch(player, level, pos.x, pos.z, 1);
        CoastalWaveField.watch(player, level, pos.x, pos.z);
    }

    public static void resyncAllPlayers(MinecraftServer server) {
        if (server == null) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.level() instanceof ServerLevel serverLevel) {
                int pcx = player.chunkPosition().x;
                int pcz = player.chunkPosition().z;
                LakeEnclosureScheduler.watch(player, serverLevel, pcx, pcz, 2);
            }
        }
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        // Initialize default wave parameters
        GerstnerOcean.setConfig(com.toin.piratesableseas.ocean.OceanConfig.SAILING);
    }

    /**
     * Synchronizes weather parameters with wave intensity deterministically without network packet overhead.
     */
    public void onLevelTick(LevelTickEvent.Post event) {
        Level level = event.getLevel();
        if (level.dimension() == Level.OVERWORLD) {
            RegionalSea.tick(level);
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

        if (level instanceof ServerLevel serverLevel) {
            com.toin.piratesableseas.anchor.AnchorBlockEntity.mind(serverLevel);
            SableSubLevelHandler.onServerLevelTick(serverLevel);
            com.toin.piratesableseas.navigation.Navigation.tick(serverLevel);
            com.toin.piratesableseas.hull.HullDamageManager.tick(serverLevel);
            com.toin.piratesableseas.flood.SurfaceFloodData.tick(serverLevel);
        }
    }

}
