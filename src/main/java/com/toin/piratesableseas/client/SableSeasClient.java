package com.toin.piratesableseas.client;

import com.toin.piratesableseas.command.WaveCommands;
import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.registry.ModBlockEntities;
import com.toin.piratesableseas.network.CapstanControlPayload;
import com.toin.piratesableseas.network.CapstanInputPayload;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Client-only event handler for Toin Pirate Sable Seas.
 * <p>
 * Eliminates separate mesh rendering completely: vanilla water blocks themselves
 * undulate into 3D waves directly in place (Physics Mod parity).
 */
public class SableSeasClient {

    public static void init(IEventBus modEventBus, ModContainer modContainer) {
        AnchorRenderer.registerPartials();
        CapstanPlayerAnimation.register();
        modContainer.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);

        modEventBus.addListener(OceanFoamRenderType::onRegisterShaders);
        modEventBus.addListener(OceanWaterRenderType::registerShader);
        modEventBus.addListener(OceanDistanceFog::registerShader);
        modEventBus.addListener(MarineViewRenderer::registerShader);
        modEventBus.addListener(SableSeasClient::registerAnchorRenderer);
        modEventBus.addListener(SableSeasClient::registerAnchorModel);
        // Capture opaque depth before the ocean pass, then composite marine view after the world.
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, MarineViewRenderer::render);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH, OceanRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(OceanDistanceFog::renderHorizon);
        NeoForge.EVENT_BUS.addListener(SableSeasClient::onComputeFogColor);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, OceanDistanceFog::captureAir);
        NeoForge.EVENT_BUS.addListener(SableSeasClient::onAnchorImpactCamera);
        NeoForge.EVENT_BUS.addListener(SableSeasClient::onRenderFog);
        NeoForge.EVENT_BUS.addListener(SableSeasClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(SableSeasClient::onMovementInput);
        NeoForge.EVENT_BUS.addListener(WaveCommands::onRegisterClientCommands);
    }

    private static void registerAnchorRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.ANCHOR.get(), AnchorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ANCHOR_HEAD.get(), AnchorHeadRenderer::new);
    }

    private static void registerAnchorModel(ModelEvent.RegisterAdditional event) {
        event.register(AnchorRenderer.ROTOR_MODEL);
        event.register(AnchorHeadRenderer.LARGE_MODEL);
    }

    private static void onAnchorImpactCamera(ViewportEvent.ComputeCameraAngles event) {
        long started = com.toin.piratesableseas.network.AnchorImpactPayload.clientStartNanos;
        int ticks = com.toin.piratesableseas.network.AnchorImpactPayload.clientDurationTicks;
        if (started == 0 || ticks <= 0) return;
        double elapsed = (System.nanoTime() - started) / 1_000_000_000.0;
        double duration = ticks / 20.0;
        if (elapsed < 0 || elapsed >= duration) return;
        double strength = com.toin.piratesableseas.network.AnchorImpactPayload.clientAmplitude * (1.0 - elapsed / duration);
        event.setPitch(event.getPitch() + (float) (strength * Math.sin(elapsed * 30.0)));
        event.setRoll(event.getRoll() + (float) (strength * 0.55 * Math.sin(elapsed * 23.0)));
    }

    private static void onMovementInput(MovementInputUpdateEvent event) {
        if (!CapstanControlPayload.clientActive) return;
        event.getInput().forwardImpulse = 0.0F;
        event.getInput().leftImpulse = 0.0F;
        event.getInput().jumping = false;
    }


    /**
     * Continuously synchronizes client world game time for chunk meshing and fluid displacement.
     */
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            OceanDistanceFog.release();
            MarineViewRenderer.release();
            OceanFoamRenderType.releaseShaderResources();
        }
        CapstanAnimation.tick(mc);
        if (mc.player == null || mc.level == null) {
            CapstanControlPayload.clientActive = false;
        } else if (CapstanControlPayload.clientActive && mc.player.tickCount % 2 == 0) {
            PacketDistributor.sendToServer(new CapstanInputPayload(mc.screen == null && mc.options.keyUp.isDown()));
        }
        if (mc.level != null) {
            SteelRopeSelection.tick(mc);
            GerstnerOcean.setCurrentWorldTime(mc.level.getGameTime());
            SableSubLevelHandler.onClientTick(mc.level);
        }
        HullInteriorQuery.publishClientSnapshot(mc.level);
    }

    /**
     * Tints fog to marine underwater blue whenever camera eye is below dynamic wave surface.
     */
    public static void onComputeFogColor(ViewportEvent.ComputeFogColor event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }

        Camera camera = event.getCamera();
        Vec3 pos = camera.getPosition();
        if (HullInteriorQuery.isDryInterior(level, pos.x, pos.y, pos.z)) return;
        double seaLevel = GerstnerOcean.getSeaLevel();

        if (pos.y <= seaLevel + 30.0 && pos.y >= seaLevel - 40.0) {
            float partialTick = (float) event.getPartialTick();
            GerstnerOcean.setCurrentPartialTick(partialTick);
            float waveHeight = GerstnerOcean.getVisualSurfaceHeight(pos.x, pos.z, level.getGameTime(), partialTick);
            if (pos.y < waveHeight) {
                // Marine blue underwater fog
                event.setRed(0.04f);
                event.setGreen(0.22f);
                event.setBlue(0.38f);
            }
        }
    }

    /**
     * Adjusts fog render distance for realistic underwater immersion when camera is submerged in waves.
     */
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        Camera camera = event.getCamera();
        Vec3 pos = camera.getPosition();
        if (HullInteriorQuery.isDryInterior(Minecraft.getInstance().level, pos.x, pos.y, pos.z)) return;
        if (camera.getFluidInCamera() == net.minecraft.world.level.material.FogType.WATER) {
            event.setNearPlaneDistance(-8.0f);
            event.setFarPlaneDistance(96.0f);
            event.setCanceled(true);
        } else if (event.getType() == net.minecraft.world.level.material.FogType.NONE
                && event.getMode() == net.minecraft.client.renderer.FogRenderer.FogMode.FOG_TERRAIN
                && event.getFarPlaneDistance() > 32) {
            var level = Minecraft.getInstance().level;
            double height = pos.y - GerstnerOcean.getSeaLevel();
            if (level == null || level.dimension() != net.minecraft.world.level.Level.OVERWORLD
                    || height <= 0 || IrisCompat.isShaderPackActive(level.getGameTime())) return;
            if (!OceanDistanceFog.nearOcean(level, pos.x, pos.z)) return;
            // Sphere distance includes altitude. Project the same horizontal
            // chunk boundary into that sphere for BOTH land and ocean material.
            double radius = Math.min(event.getFarPlaneDistance(), OceanDistanceFogMath.radius(512,
                    Minecraft.getInstance().options.getEffectiveRenderDistance() * 16));
            event.setNearPlaneDistance(OceanDistanceFogMath.aerialDistance(OceanDistanceFogMath.fogStart(radius),height));
            event.setFarPlaneDistance(OceanDistanceFogMath.aerialDistance(OceanDistanceFogMath.fogEnd(radius),height));
            event.setFogShape(com.mojang.blaze3d.shaders.FogShape.SPHERE);
            event.setCanceled(true);
        }
    }
}
