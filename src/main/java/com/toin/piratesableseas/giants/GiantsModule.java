package com.toin.piratesableseas.giants;

import com.toin.piratesableseas.giants.creature.*;
import com.toin.piratesableseas.giants.event.*;
import com.toin.piratesableseas.registry.ModEntities;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Everything the giants and the events of the sea hook into. The mod itself calls {@link #init} and nothing else. */
public final class GiantsModule {
    private GiantsModule() {}

    public static void init(IEventBus mod,ModContainer container) {
        Creatures.init();
        GiantItems.init();
        GiantSounds.SOUNDS.register(mod);
        container.registerConfig(ModConfig.Type.SERVER,GiantsConfig.SPEC,"sableseas-giants.toml");
        mod.addListener((EntityAttributeCreationEvent event)->{
            for(var k:Kind.all()) event.put(k.type().get(),Mob.createMobAttributes().add(Attributes.MAX_HEALTH,k.health())
                    .add(Attributes.KNOCKBACK_RESISTANCE,1).add(Attributes.FOLLOW_RANGE,96).add(Attributes.ATTACK_DAMAGE,1).build());
        });
        mod.addListener((RegisterPayloadHandlersEvent event)->{
            var r=event.registrar("sableseas_giants").versioned("1");
            r.playToClient(Fx.TYPE,Fx.CODEC,Fx::handle);
            r.playToClient(SeaMood.TYPE,SeaMood.CODEC,SeaMood::handle);
            r.playToClient(SwellCue.TYPE,SwellCue.CODEC,SwellCue::handle);
        });
        var bus=NeoForge.EVENT_BUS;
        bus.addListener((LevelTickEvent.Post event)->{ if(event.getLevel() instanceof ServerLevel level) { Giants.tick(level); Trophies.tick(level); SeaEvents.tick(level); } });
        bus.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event)->{ Trophies.forget(); Belly.forget(); SeaEvents.forget(); });
        bus.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Post event)->Belly.tick(event.getServer()));
        bus.addListener((LevelEvent.Unload event)->{ if(event.getLevel() instanceof net.minecraft.world.level.Level level) { Waters.forget(level); com.toin.piratesableseas.ocean.SeaSwell.forget(level); } });
        bus.addListener((net.neoforged.neoforge.event.AddReloadListenerEvent event)->event.addListener(new GhostCrew()));
        SeaEvents.listen(bus);
        // The ghost ship and the raft aren't saved with the world, so whoever sailed on them doesn't come back alone.
        bus.addListener((net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event)->{ if(event.loadedFromDisk() && (event.getEntity().getTags().contains(com.toin.piratesableseas.giants.creature.Fantasma.MARK) || event.getEntity().getTags().contains("sableseas_castaway"))) event.setCanceled(true); });
        bus.addListener(Strike::flight);
        bus.addListener(Strike::blast);
        bus.addListener((net.neoforged.neoforge.event.VanillaGameEvent event)->{
            if(!(event.getLevel() instanceof ServerLevel level) || Giants.in(level).isEmpty() && SeaEvents.in(level).isEmpty()) return;
            var at=dev.ryanhcode.sable.Sable.HELPER.projectOutOfSubLevel(level,event.getEventPosition());
            SeaEvents.sensed(level,event.getVanillaEvent(),at);
            for(var g:Giants.in(level)) if(!g.carcass() && g.distanceToSqr(at)<90*90) g.sensed(event.getVanillaEvent(),at);
        });
        bus.addListener(GiantCommand::register);
        bus.addListener((PlayLevelSoundEvent.AtPosition event)->{
            if(!(event.getLevel() instanceof ServerLevel level) || event.getSound()==null || Giants.in(level).isEmpty() && SeaEvents.in(level).isEmpty()) return;
            var at=dev.ryanhcode.sable.Sable.HELPER.projectOutOfSubLevel(level,event.getPosition());
            SeaEvents.heard(level,event.getSound().value(),at,event.getNewVolume());
            for(var g:Giants.in(level)) if(!g.carcass() && g.distanceToSqr(at)<120*120) g.heard(event.getSound().value(),at,event.getNewVolume());
        });
    }
}
