package com.toin.piratesableseas.giants;

import com.toin.piratesableseas.client.giants.*;
import com.toin.piratesableseas.giants.event.SeaMood;
import com.toin.piratesableseas.ocean.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** O segundo jogador da rede: escreve o que vê, no formato em que o dono do mundo escreve o que é. */
@EventBusSubscriber(modid="sableseas",value=Dist.CLIENT)
public final class GiantGuest {
    private static final boolean ON=System.getProperty("sableseas.guest")!=null;
    private static int seen,photo;
    private static String last="";
    private static Vec3 home;
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if(!ON) return;
        var mc=Minecraft.getInstance();
        mc.options.pauseOnLostFocus=false;
        if(mc.player==null || mc.level==null) { if(seen>0 && mc.screen!=null) { System.out.println("REDE convidado saiu: "+mc.screen.getTitle().getString()); mc.stop(); } return; }
        if(seen++==0) System.out.println("REDE convidado entrou em "+mc.level.getGameTime());
        var all=Giants.in(mc.level);
        var g=all.isEmpty()?null:all.get(0);
        var p=mc.player;
        long t=mc.level.getGameTime();
        if(g!=null && t%20==0) System.out.println(String.format(Locale.ROOT,"REDE convidado t=%d %s ato %d vida %.0f pos %.2f %.2f %.2f rumo %.1f eu %.2f %.2f %.2f no corpo %b chão %b desenho %dus fps %d",t,g.kind.name(),g.act(),g.getHealth(),g.getX(),g.getY(),g.getZ(),g.m.yaw,p.getX(),p.getY(),p.getZ(),
                g.solid!=null && Footing.under(g.solid,p.getBoundingBox())>=0,p.onGround(),GiantRenderer.spent/1000,mc.getFps()));
        var mood=new StringBuilder();
        for(var k:SeaMood.Kind.values()) if(SeaMoods.of(k)>.05f) mood.append(k).append(' ');
        if(!mood.toString().equals(last)) { last=mood.toString(); System.out.println("REDE convidado clima: "+last+"gigantes "+all.size()); }
        if(t%40==0) System.out.println(String.format(Locale.ROOT,"REDE convidado mar t=%d ondulações %d %s",t,SeaSwell.in(mc.level).size(),mc.level.dimension().location()));
        if(t%5==0 && com.toin.piratesableseas.water.LiveWater.moving(mc.level)!=null && GiantGallery.sea==null && home==null && !p.isCreative() && !p.isSpectator() && g==null) home=p.position();
        if(home!=null && t%5==0 && com.toin.piratesableseas.water.LiveWater.moving(mc.level)!=null) System.out.println(String.format(Locale.ROOT,"REDE convidado agua t=%d %.2f, eu em %.1f",t,com.toin.piratesableseas.water.LiveWater.height(mc.level,home.x,home.z,t),p.getX()-home.x));
        if(seen%160==0) Screenshot.grab(mc.gameDirectory,"rede-convidado-"+String.format("%02d",photo++)+".png",mc.getMainRenderTarget(),c->{});
        // A knife in hand means business: hit whatever part of the body is at the feet.
        boolean hunt=p.getMainHandItem().is(GiantItems.KNIFE.get()) && g!=null && g.solid!=null && !g.kind.name().equals("barriga") && p.getInventory().getItem(1).is(net.minecraft.world.item.Items.STICK);
        if(hunt) {
            p.setXRot(80);
            if(p.getAttackStrengthScale(0)>=1 && mc.hitResult instanceof EntityHitResult e && e.getEntity()==g) KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey(mc.options.keyAttack.saveString()));
        }
    }
}
