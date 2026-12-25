package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.registry.ModItems;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredItem;

/** Everything the crewed ships hook into. The mod itself calls {@link #init} and nothing else. */
public final class CrewModule {
    static final DeferredItem<BottledShip> BOTTLE=ModItems.ITEMS.register("bottled_ship",
            ()->new BottledShip(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));
    private CrewModule() {}

    public static void init(IEventBus mod,ModContainer container) {
        Fixture.init();
        ModItems.TAB_ITEMS.add(BOTTLE);
        container.registerConfig(ModConfig.Type.SERVER,CrewConfig.SPEC,"sableseas-crew.toml");
        mod.addListener((RegisterPayloadHandlersEvent event)->{
            var r=event.registrar("sableseas_crew").versioned("1");
            r.playToClient(FixtureMotion.TYPE,FixtureMotion.CODEC,FixtureMotion::handle);
            r.playToClient(CrewPose.TYPE,CrewPose.CODEC,CrewPose::handle);
            r.playToClient(BeaconCue.TYPE,BeaconCue.CODEC,BeaconCue::handle);
        });
        var bus=NeoForge.EVENT_BUS;
        bus.addListener((AddReloadListenerEvent event)->event.addListener(new ShipDefinitions()));
        bus.addListener((LevelTickEvent.Post event)->{ if(event.getLevel() instanceof ServerLevel level) CrewFleet.tick(level); });
        bus.addListener((LevelEvent.Unload event)->{ if(event.getLevel() instanceof ServerLevel level) CrewFleet.unload(level); });
        bus.addListener(ShipCommand::register);
        bus.addListener((net.neoforged.neoforge.event.tick.EntityTickEvent.Pre event)->{ if(!event.getEntity().level().isClientSide && CrewShip.drowsy(event.getEntity())) event.setCanceled(true); });
        bus.addListener(CrewFleet::joined);
        bus.addListener(CrewFleet::seen);
        bus.addListener(CrewFleet::hurt);
        bus.addListener(CrewFleet::impact);
        bus.addListener(CrewFleet::talked);
        bus.addListener(CrewFleet::opened);
    }
}
