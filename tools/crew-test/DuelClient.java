package com.toin.piratesableseas.navigation;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

final class DuelClient {
    static Object handler;
    static BlockPos other;
    static int holes(Minecraft mc,BlockPos deck,int side) {
        if(!(mc.level.getBlockEntity(deck.offset(0,5,-6)) instanceof RigEntity)) return -1;
        int holes=0;
        for(int z=-6;z<=6;z++) if(Math.abs(z-side)>1)
            for(int y=0;y<=3;y++) if(mc.level.isEmptyBlock(deck.offset(side*4,y,z))) holes++;
        return holes;
    }
    static void tick(Minecraft mc,BlockPos deck,int t,int last,String role) throws Exception {
        if(t>=710) { mc.stop(); return; }
        var pos=deck.offset(-2,0,7);
        if(!(mc.level.getBlockEntity(deck.offset(0,5,-6)) instanceof RigEntity fore)
                || !(mc.level.getBlockEntity(deck.offset(0,-4,11)) instanceof RigEntity rudder)) return;
        if(role.equals("Pilot")) {
            if(last<65 && t>=65) {
                handler=Class.forName("dev.simulated_team.simulated.index.SimClickInteractions")
                    .getField("STEERING_WHEEL_MANAGER").get(null);
                handler.getClass().getMethod("startHold",Level.class,Player.class,BlockPos.class)
                    .invoke(handler,mc.level,mc.player,pos);
                System.out.println("HOLD "+handler.getClass());
            }
            for(int i=last+1;i<=t;i++) {
                if(i==75 || i==210 || i==365) {
                    double yaw=i==210?-600:300;
                    handler.getClass().getMethod("activeOnMouseMove",double.class,double.class).invoke(handler,yaw,0.);
                    System.out.println("TURN t="+t+" yaw="+yaw);
                }
                if(i==380) {
                    Class.forName("dev.simulated_team.simulated.util.hold_interaction.HoldInteractionManager").getMethod("stop").invoke(null);
                    mc.player.getInventory().selected=0;
                    mc.player.connection.send(new net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket(0));
                }
                if(i%5==0 && ((i>=395 && i<485)||(i>=535 && i<625)))
                    PacketDistributor.sendToServer(new SheetInput(i>=535,false));
            }
        }
        if(last/5!=t/5) {
            System.out.println("REPLICA t="+t+" rudder="+rudder.angle+" angle="+fore.angle+" open="+fore.opening
                    +" holesA="+holes(mc,deck,1)+" holesB="+holes(mc,other,-1)
                    +" tool="+mc.player.getMainHandItem().is(Rig.TOOL.get()));
            NavigationGallery.inspect(mc,deck,t);
        }
        for(int mark:new int[]{32,48,150,300,510}) if(last<mark && t>=mark) NavigationGallery.capture(mc,role+"Duel"+mark);
    }
}
