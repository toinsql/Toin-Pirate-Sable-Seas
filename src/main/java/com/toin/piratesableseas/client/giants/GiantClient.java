package com.toin.piratesableseas.client.giants;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.toin.piratesableseas.giants.*;
import java.io.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

/** The client half of the giants. SableSeasClient calls {@link #init} and nothing else. */
public final class GiantClient {
    static ShaderInstance body,fx;
    private GiantClient() {}
    public static void reloadPictures() { GiantRenderer.drop(); }

    public static void init(IEventBus mod) {
        GiantHooks.me=()->Minecraft.getInstance().player;
        GiantHooks.leaping=()->Minecraft.getInstance().player.input.jumping;
        GiantHooks.moving=()->{ var i=Minecraft.getInstance().player.input; return i.forwardImpulse!=0 || i.leftImpulse!=0; };
        Fx.show=SeaFx::show;
        com.toin.piratesableseas.giants.event.SeaMood.show=SeaMoods::show;
        mod.addListener((RegisterShadersEvent event)->{
            try {
                event.registerShader(new ShaderInstance(event.getResourceProvider(),id("giant"),DefaultVertexFormat.NEW_ENTITY),s->body=s);
                event.registerShader(new ShaderInstance(event.getResourceProvider(),id("sea_fx"),DefaultVertexFormat.NEW_ENTITY),s->fx=s);
            } catch(IOException e) { throw new UncheckedIOException(e); }
        });
        mod.addListener((EntityRenderersEvent.RegisterRenderers event)->{ for(var k:Kind.all()) event.registerEntityRenderer(k.type().get(),GiantRenderer::new); });
        mod.addListener((RegisterDimensionSpecialEffectsEvent event)->event.register(id("belly"),new BellyEffects()));
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.HIGHEST,GiantRenderer::stage);
        bus.addListener(EventPriority.LOWEST,GiantRenderer::late);
        bus.addListener(EventPriority.LOW,SeaFx::render);
        bus.addListener((ClientTickEvent.Post event)->{
            var mc=Minecraft.getInstance();
            if(mc.level==null || mc.isPaused()) return;
            Footing.turned=0;
            Giants.clientTick();
            SeaFx.tick(mc);
            SeaMoods.tick(mc);
        });
        bus.addListener((ViewportEvent.ComputeCameraAngles event)->{
            // The body turned under the player during the tick; the view follows it a little every frame.
            if(Footing.turned!=0) event.setYaw(event.getYaw()-Footing.turned*(1-(float)event.getPartialTick()));
            SeaFx.shake(event);
        });
        bus.addListener(SeaFx::veil);
        bus.addListener(SeaMoods::fog);
        bus.addListener(SeaMoods::tone);
        bus.addListener((ClientPlayerNetworkEvent.LoggingOut event)->clear());
        bus.addListener((LevelEvent.Unload event)->{ if(event.getLevel().isClientSide()) clear(); });
    }
    private static void clear() { SeaFx.clear(); SeaMoods.clear(); Giants.clearClient(); Footing.under=null; Footing.piece=-1; }
    static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("sableseas",path); }
}
