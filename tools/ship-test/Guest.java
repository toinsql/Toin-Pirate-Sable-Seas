package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.flood.ClientFloodCache;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import java.util.*;
import net.minecraft.client.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** O segundo jogador: escreve o que vê, no mesmo formato que o dono do mundo escreve o que é. */
@EventBusSubscriber(modid="sableseas",value=Dist.CLIENT)
public final class Guest {
    private static final boolean ON=System.getProperty("sableseas.guest")!=null;
    private static int seen,photo;
    private static boolean steering;

    static void report(String who,net.minecraft.world.level.Level level) {
        long t=level.getGameTime();
        var box=SubLevelContainer.getContainer(level);
        if(box==null) return;
        for(var ship:box.getAllSubLevels()) {
            var p=ship.logicalPose().position();
            var up=ship.logicalPose().transformNormal(new org.joml.Vector3d(0,1,0));
            float wet=0;
            String id=ship.getUniqueId().toString();
            if(level.isClientSide) { var f=ClientFloodCache.get(id); if(f!=null) for(float v:f.levels()) wet+=v; }
            else { var f=com.toin.piratesableseas.flood.ShipFloodManager.status((net.minecraft.server.level.ServerLevel)level,id); if(f!=null) wet=f.volume(); }
            System.out.printf(Locale.ROOT,"REDE %s t=%d %s pos %.2f %.2f %.2f prumo %.3f agua %.2f onda %.2f%n",who,t,id.substring(0,8),p.x(),p.y(),p.z(),up.y,wet,
                    GerstnerOcean.getVisualSurfaceHeight(level,p.x(),p.z(),t,0));
        }
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if(!ON) return;
        var mc=Minecraft.getInstance();
        mc.options.pauseOnLostFocus=false;
        if(mc.player==null || mc.level==null) { if(seen>0 && mc.screen!=null) { System.out.println("REDE convidado saiu: "+mc.screen.getTitle().getString()); mc.stop(); } return; }
        if(seen++==0) System.out.println("REDE convidado entrou em "+mc.level.getGameTime());
        if(mc.level.getGameTime()%20==0) report("convidado",mc.level);
        if(seen%200==0) Screenshot.grab(mc.gameDirectory,"rede-convidado-"+(char)('a'+photo++)+".png",mc.getMainRenderTarget(),c->{});
        // The host names the wheel through the item in hand: a stick called by its position.
        var stick=mc.player.getMainHandItem();
        if(!steering && stick.is(net.minecraft.world.item.Items.STICK) && stick.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)) {
            steering=true;
            var pos=net.minecraft.core.BlockPos.of(Long.parseLong(stick.getHoverName().getString()));
            System.out.println("REDE convidado pega o timao "+mc.level.getBlockState(pos));
            mc.gameMode.useItemOn(mc.player,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),net.minecraft.core.Direction.UP,pos,false));
        }
        mc.options.keyRight.setDown(steering && seen%200<150);
    }
}
