package com.toin.piratesableseas.client;

import com.toin.piratesableseas.command.WaveCommands;
import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.hull.HullInteriorManager;
import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.registry.ModBlockEntities;
import com.toin.piratesableseas.network.CapstanControlPayload;
import com.toin.piratesableseas.network.CapstanInputPayload;
import net.minecraft.client.Camera;
import com.toin.piratesableseas.navigation.WheelControl;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.material.FogType;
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
        NeoForge.EVENT_BUS.addListener(RigGuide::show);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.InputEvent.Key key) -> {
            var mc = Minecraft.getInstance();
            var helm = WheelControl.client;
            if (helm == null || helm.command()!=0 || mc.screen!=null || key.getAction()==2) return;
            boolean right=mc.options.keyRight.matches(key.getKey(),key.getScanCode());
            boolean left=mc.options.keyLeft.matches(key.getKey(),key.getScanCode());
            boolean down=key.getAction()!=0;
            if (down && (mc.options.keyUp.matches(key.getKey(),key.getScanCode()) || mc.options.keyDown.matches(key.getKey(),key.getScanCode()))) {
                int steer=(mc.options.keyRight.isDown()?1:0)-(mc.options.keyLeft.isDown()?1:0);
                PacketDistributor.sendToServer(new WheelControl(helm.pos(),WheelControl.command(steer,
                        mc.options.keyDown.matches(key.getKey(),key.getScanCode())?WheelControl.ASTERN:WheelControl.AHEAD)));
                return;
            }
            if (!right && !left) return;
            int steer=((right?down:mc.options.keyRight.isDown())?1:0)-((left?down:mc.options.keyLeft.isDown())?1:0);
            if (steer!=lastSteer) PacketDistributor.sendToServer(new WheelControl(helm.pos(),steer));
            lastSteer=steer;
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderHandEvent event)->{
            if (WheelControl.client!=null && WheelControl.client.command()==0) event.setCanceled(true);
        });
        com.toin.piratesableseas.registry.ShipSection.add();
        net.createmod.ponder.foundation.PonderIndex.addPlugin(new com.toin.piratesableseas.navigation.NavigationPonder());
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.InputEvent.MouseScrollingEvent event) -> {
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.player == null || mc.screen != null || event.getScrollDeltaY() == 0
                    || !mc.player.getMainHandItem().is(com.toin.piratesableseas.navigation.Rig.TOOL.get())
                    || dev.ryanhcode.sable.Sable.HELPER.getTrackingOrVehicleSubLevel(mc.player) == null) return;
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                    new com.toin.piratesableseas.navigation.SheetInput(event.getScrollDeltaY()>0,mc.player.isShiftKeyDown()));
            event.setCanceled(true);
        });
        CrewClient.init(modEventBus);
        com.toin.piratesableseas.client.giants.GiantClient.init(modEventBus);
        AnchorRenderer.registerPartials();
        CapstanPlayerAnimation.register();
        modContainer.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);

        // The first shaders load on the thread that draws, before any picture of the mod: the moment to see which card this is.
        modEventBus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, (net.neoforged.neoforge.client.event.RegisterShadersEvent event) ->
                Quality.look(com.mojang.blaze3d.platform.GlUtil.getRenderer()));
        modEventBus.addListener((net.neoforged.fml.event.config.ModConfigEvent.Loading event) -> settings(event));
        modEventBus.addListener((net.neoforged.fml.event.config.ModConfigEvent.Reloading event) -> settings(event));
        modEventBus.addListener(OceanFoamRenderType::onRegisterShaders);
        modEventBus.addListener(MarineViewRenderer::registerShader);
        modEventBus.addListener(SableSeasClient::registerAnchorRenderer);
        modEventBus.addListener(SableSeasClient::registerThrownWaterRenderer);
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Item event) ->
                event.register((stack, tint) -> {
                    Minecraft mc = Minecraft.getInstance();
                    return tint == 0 ? 0xff000000 | (mc.level != null && mc.player != null
                            ? net.minecraft.client.renderer.BiomeColors.getAverageWaterColor(mc.level, mc.player.blockPosition()) : 0x3f76e4) : -1;
                }, com.toin.piratesableseas.registry.ModItems.WOODEN_WATER_BUCKET.get()));
        modEventBus.addListener(SableSeasClient::registerAnchorModel);
        // Capture opaque depth before the ocean pass, then composite marine view after the world.
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, ShipWindowViewRenderer::render);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, MarineViewRenderer::render);
        NeoForge.EVENT_BUS.addListener(OceanRenderer::prepareFrame);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH, OceanRenderer::onRenderLevelStage);
        // Hull fixtures must be in the scene before flood water blends over them and writes depth.
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH, HullDamageRenderer::render);
        NeoForge.EVENT_BUS.addListener(FloodRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(WaterSprayRenderer::render);
        NeoForge.EVENT_BUS.addListener(com.toin.piratesableseas.navigation.WindTrails::render);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderLevelStageEvent event) -> {
            if (event.getStage() == net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES)
                com.toin.piratesableseas.navigation.RigLoom.flush();
        });
        NeoForge.EVENT_BUS.addListener(WaterSprayRenderer::tick);
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent event) ->
                event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) manager -> {
                    net.minecraft.client.Minecraft.getInstance().execute(com.toin.piratesableseas.navigation.RigRenderer::reload);
                    if (com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread()) WaveImpactRenderer.releaseTextures();
                    else com.mojang.blaze3d.systems.RenderSystem.recordRenderCall(WaveImpactRenderer::releaseTextures);
                    Quality.drawing();
                }));
        NeoForge.EVENT_BUS.addListener(SableSeasClient::onComputeFogColor);
        NeoForge.EVENT_BUS.addListener(SableSeasClient::onAnchorImpactCamera);
        NeoForge.EVENT_BUS.addListener(SableSeasClient::onRenderFog);
        NeoForge.EVENT_BUS.addListener(SableSeasClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(SableSeasClient::onMovementInput);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) ->
                clearFloodEffects());
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.level.LevelEvent.Unload event) -> {
            if (event.getLevel().isClientSide()) clearFloodEffects();
        });
        NeoForge.EVENT_BUS.addListener(DeckCinema::draw);
        NeoForge.EVENT_BUS.addListener(DeckCinema::camera);
        NeoForge.EVENT_BUS.addListener(DeckCinema::lens);
        NeoForge.EVENT_BUS.addListener(DeckCinema::click);
        NeoForge.EVENT_BUS.addListener(DeckCinema::hands);
        NeoForge.EVENT_BUS.addListener(WaveCommands::onRegisterClientCommands);
    }

    private static void settings(net.neoforged.fml.event.config.ModConfigEvent event) {
        if (event.getConfig().getSpec() == Quality.SPEC || event.getConfig().getSpec() == com.toin.piratesableseas.SableSeasConfig.CLIENT_SPEC) Quality.refresh();
    }

    /** Only the pictures whose size follows the profile. A full reload of the game for these took longer than opening a world. */
    static void redrawPictures() {
        net.minecraft.client.Minecraft.getInstance().execute(() -> {
            com.toin.piratesableseas.navigation.RigRenderer.reload();
            OceanFoamRenderType.releaseShaderResources();
            WaveImpactRenderer.releaseTextures();
            com.toin.piratesableseas.client.giants.GiantClient.reloadPictures();
        });
    }

    private static void clearFloodEffects() {
        DeckCinema.clear();
        LavaMask.clear();
        StillSeaTops.clear();
        CalmHullWater.clear();
        com.toin.piratesableseas.navigation.WindSample.clear();
        com.toin.piratesableseas.ocean.OceanEnvironment.clearClientLakeEnclosures();
        com.toin.piratesableseas.flood.ClientFloodCache.clear();
        com.toin.piratesableseas.flood.SurfaceFloodData.CLIENT.clear();
        com.toin.piratesableseas.network.HullDamagePayload.CLIENT.clear();
        HullDamageRenderer.clear();
        WaterSprayRenderer.clear();
    }

    private static void registerAnchorRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(com.toin.piratesableseas.navigation.Rig.TYPE.get(),
                com.toin.piratesableseas.navigation.RigRenderer::new);
        event.registerBlockEntityRenderer(com.toin.piratesableseas.navigation.Rig.DRIVE.get(),
                com.toin.piratesableseas.navigation.DeckWheelRenderer::new);
        event.registerBlockEntityRenderer(com.toin.piratesableseas.hull.NavalParts.AXLE.get(),
                com.toin.piratesableseas.navigation.ScrewRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ANCHOR.get(), AnchorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ANCHOR_HEAD.get(), AnchorHeadRenderer::new);
    }

    private static void registerThrownWaterRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(com.toin.piratesableseas.registry.ModEntities.THROWN_WATER.get(),
                net.minecraft.client.renderer.entity.NoopRenderer::new);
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

    private static int lastSteer=2;
    private static void onMovementInput(MovementInputUpdateEvent event) {
        if (!CapstanControlPayload.clientActive && WheelControl.client==null && !DeckCinema.locked()) return;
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
            WaveImpactRenderer.clear();
            MarineViewRenderer.release();
            ShipWindowViewRenderer.release();
            OceanFoamRenderType.releaseShaderResources();
        }
        // Scenes in books never reach the stage that hands the ropes over.
        com.toin.piratesableseas.navigation.RigLoom.flush();
        com.toin.piratesableseas.navigation.SeaWindSound.update(mc);
        CapstanAnimation.tick(mc);
        DeckCinema.tick(mc);
        var helm=WheelControl.client;
        if(helm!=null) {
            if(mc.level==null || mc.player==null || !mc.player.isAlive()
                    || !(mc.level.getBlockEntity(helm.pos()) instanceof com.toin.piratesableseas.navigation.DeckWheel.Drive)) {
                WheelControl.client=null;
            } else {
                int steer=(mc.options.keyRight.isDown()?1:0)-(mc.options.keyLeft.isDown()?1:0);
                int cmd=mc.screen!=null || mc.options.keyShift.isDown()?2:steer;
                WheelControl.constrain(mc.player);
                if(cmd!=lastSteer || mc.player.tickCount%3==0)
                    PacketDistributor.sendToServer(new WheelControl(helm.pos(),cmd));
                lastSteer=cmd;
            }
        }
        if (mc.player == null || mc.level == null) {
            CapstanControlPayload.clientActive = false;
        } else if (CapstanControlPayload.clientActive && mc.player.tickCount % 2 == 0) {
            PacketDistributor.sendToServer(new CapstanInputPayload(mc.screen == null && mc.options.keyUp.isDown()));
        }
        if (mc.level != null) {
            SteelRopeSelection.tick(mc);
            GerstnerOcean.setCurrentWorldTime(mc.level.getGameTime());
        }
        var eye = mc.gameRenderer.getMainCamera().getPosition();
        com.toin.piratesableseas.ocean.OceanEnvironment.renewClient(mc.level, eye.x, eye.z);
        // Refresh the client mask independently of trail visibility and emission.
        var ships = mc.level == null ? java.util.List.<Object>of() : SableSubLevelHandler.getClientSubLevels(mc.level);
        if (mc.level != null) {
            long tick = mc.level.getGameTime();
            if (tick % 200 == 0) HullInteriorManager.cleanup(mc.level);
            HullInteriorQuery.update(mc.level, ships, tick);
        }
        ShipDetail.tick(mc, ships);
        MarineAudio.begin(mc);
        OceanTrails.tick(mc, ships);
        MarineAudio.mix(mc);
        HullInteriorQuery.publishClientSnapshot(mc.level);
        LavaMask.tick(mc);
        StillSeaTops.tick(mc);
        CalmHullWater.tick(mc);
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
            if (camera.getFluidInCamera() == FogType.WATER) {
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
        if (camera.getFluidInCamera() == FogType.WATER) {
            event.setNearPlaneDistance(-8.0f);
            event.setFarPlaneDistance(96.0f);
            event.setCanceled(true);
        }
    }
}
