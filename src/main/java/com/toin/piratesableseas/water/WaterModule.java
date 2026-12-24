package com.toin.piratesableseas.water;

import com.toin.piratesableseas.giants.Fx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/** Everything the moving water hooks into. The mod itself calls {@link #init} and nothing else. */
public final class WaterModule {
    private WaterModule() {}

    public static void init(IEventBus mod,ModContainer container) {
        TideDrum.init();
        container.registerConfig(ModConfig.Type.SERVER,WaterConfig.SERVER,"sableseas-water.toml");
        container.registerConfig(ModConfig.Type.CLIENT,WaterConfig.CLIENT,"sableseas-water-client.toml");
        mod.addListener((RegisterPayloadHandlersEvent event)->event.registrar("sableseas_water").versioned("1").playToClient(WaterCue.TYPE,WaterCue.CODEC,WaterCue::handle));
        mod.addListener((RegisterDataMapTypesEvent event)->event.register(WaterTouch.MAP));
        var bus=NeoForge.EVENT_BUS;
        // Last of all: whoever asks for the water in this tick would have to wait for the next step otherwise.
        bus.addListener(EventPriority.LOWEST,(LevelTickEvent.Post event)->{ if(event.getLevel() instanceof ServerLevel level) LiveWater.next(level); });
        bus.addListener((LevelEvent.Unload event)->{ if(event.getLevel() instanceof Level level) LiveWater.forget(level); });
        bus.addListener((EntityTickEvent.Post event)->WaterTouch.tick(event.getEntity()));
        bus.addListener((ExplosionEvent.Detonate event)->{
            if(event.getLevel() instanceof ServerLevel level) blast(level,event);
        });
        bus.addListener((RegisterCommandsEvent event)->WaterCommand.register(event));
        if(net.neoforged.fml.loading.FMLEnvironment.dist==net.neoforged.api.distmarker.Dist.CLIENT) {
            bus.addListener(com.toin.piratesableseas.client.water.WaterSpray::tick);
            bus.addListener(EventPriority.LOWEST,com.toin.piratesableseas.client.water.WaterSpray::next);
        }
    }
    /** An explosion digs the deeper the closer it goes off to the surface. */
    private static void blast(ServerLevel level,ExplosionEvent.Detonate event) {
        if(level.dimension()!=Level.OVERWORLD || !WaterConfig.blasts()) return;
        var at=dev.ryanhcode.sable.Sable.HELPER.projectOutOfSubLevel(level,event.getExplosion().center());
        double r=event.getExplosion().radius(),off=at.y-(level.getSeaLevel()-.1);
        if(r<.8 || off>r+1.5 || off<-r*3 || !LiveWater.sea(level,at.x,at.z)) return;
        double k=off>0?1-off/(r+1.5):1+off/(r*3);
        WaterCue.send(level,new WaterCue(at.x,at.z,0,0,(float)Math.min(14,r*1.25),(float)Math.min(6,r*.75*k)));
        // The column that goes up with it.
        double y=com.toin.piratesableseas.ocean.GerstnerOcean.getVisualSurfaceHeightFast(level,at.x,at.z,level.getGameTime(),0);
        var top=new net.minecraft.world.phys.Vec3(at.x,y,at.z);
        Fx.send(level,Fx.Kind.SPLASH,top,Math.min(14,r*1.1*(.5+.5*k)));
        Fx.send(level,Fx.Kind.JET,top,new net.minecraft.world.phys.Vec3(0,Math.min(26,r*3.2*k),0),Math.min(4,r*.32),0xeaf6ff,30);
    }
}
