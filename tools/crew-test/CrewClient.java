package com.toin.piratesableseas.navigation;

import net.minecraft.client.Minecraft;
import net.minecraft.core.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.nio.file.*;

@EventBusSubscriber(modid="sableseas",value=Dist.CLIENT)
public final class CrewClient {
    static BlockPos deck;
    static long start;
    static int last=-1;
    static final String role=System.getProperty("sableseas.crew");
    static boolean joined;

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) throws Exception {
        if(role==null) return;
        Minecraft mc=Minecraft.getInstance();
        mc.options.pauseOnLostFocus=false;
        if(Files.exists(CrewServer.marker.resolveSibling("stop.txt"))) {mc.stop();return;}
        if(mc.player==null || mc.level==null) {
            if(joined) mc.stop();
            return;
        }
        joined=true;
        mc.options.hideGui=true;
        if(deck==null) {
            if(!Files.isRegularFile(CrewServer.marker)) return;
            var fields=Files.readString(CrewServer.marker).trim().split(" ");
            if(fields.length!=(Boolean.getBoolean("sableseas.duel")?3:2)) return;
            if(fields.length==3) DuelClient.other=BlockPos.of(Long.parseLong(fields[2]));
            deck=BlockPos.of(Long.parseLong(fields[0]));
            start=Long.parseLong(fields[1]);
        }
        int t=(int)(mc.level.getGameTime()-start);
        if(t<0 || t<=last) return;
        if(Boolean.getBoolean("sableseas.duel")) {
            DuelClient.tick(mc,deck,t,last,role);
            last=t;
            return;
        }
        if(t>=1445) {mc.stop();return;}
        if(!(mc.level.getBlockEntity(deck.offset(0,5,-6)) instanceof RigEntity fore)
                || !(mc.level.getBlockEntity(deck.offset(-2,0,7)) instanceof RigEntity helm)) return;
        if(t>=535) {
            if(last/10!=t/10) System.out.println("BATTLEVIEW t="+t+" damage="+fore.damage+" hole="+mc.level.isEmptyBlock(deck.offset(1,-4,0))
                    +" rudder="+((RigEntity)mc.level.getBlockEntity(deck.offset(0,-5,11))).angle);
            if(last<1000 && t>=1000) NavigationGallery.capture(mc,role+"Sink");
            last=t;
            return;
        }
        if(role.equals("Pilot")) {
            for(int i=Math.max(last+1,0);i<=t;i++) {
                if(i==40 || i==50 || i==213 || i==223 || i==233 || i==243 || i==425) {
                    mc.player.getInventory().selected=1;
                    var pos=helm.getBlockPos();
                    double x=i<100?-.32:i<420?.32:0;
                    var hit=new BlockHitResult(pos.getCenter().add(x,0,-.45),Direction.NORTH,pos,false);
                    System.out.println("INPUT helm "+t+" "+mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,hit));
                }
                if(i==60 || i==255 || i==440) mc.player.getInventory().selected=0;
                if(i%5==0 && ((i>=70 && i<95) || (i>=265 && i<320) || (i>=455 && i<485)))
                    PacketDistributor.sendToServer(new SheetInput(i<100 || i>450,true));
                if(i%5==0 && ((i>=120 && i<165) || (i>=340 && i<385)))
                    PacketDistributor.sendToServer(new SheetInput(i>330,false));
            }
        }
        if(last/5!=t/5) {
            System.out.printf("REPLICA t=%d helm=%d angle=%d open=%d tool=%s%n",t,helm.angle,fore.angle,
                    fore.opening,mc.player.getMainHandItem().is(Rig.TOOL.get()));
            NavigationGallery.inspect(mc,deck,t);
        }
        for(int mark:new int[]{105,145,195,325,405,505})
            if(last<mark && t>=mark) NavigationGallery.capture(mc,role+mark);
        last=t;
    }
}
