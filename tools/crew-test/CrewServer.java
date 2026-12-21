package com.toin.piratesableseas.navigation;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.nio.file.*;
import static com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.localToWorld;

@EventBusSubscriber(modid="sableseas")
public final class CrewServer {
    static int stage;
    static SeaTrial trial;
    static long start;
    static final BlockPos origin=new BlockPos(1866,65,3);
    static final Path marker=Path.of(System.getProperty("sableseas.crewRoot","."),System.getProperty("sableseas.crewTrial","run")+".clock");

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) throws Exception {
        if(!"Bridge".equals(System.getProperty("sableseas.crew"))) return;
        var server=event.getServer();
        var l=server.overworld();
        var pilot=server.getPlayerList().getPlayerByName("Pilot");
        var observer=server.getPlayerList().getPlayerByName("Observer");
        if(Files.exists(marker.resolveSibling("stop.txt")) || stage>0 && ++stage>900) {
            server.halt(false);
            return;
        }
        if(pilot==null || observer==null) {
            if(stage>0 && trial!=null && l.getGameTime()-start>=535) server.halt(false);
            return;
        }
        if(stage==0) {
            stage=1;
            l.setDayTime(3000);
            for(int x=-1;x<=1;x++) for(int z=-3;z<=1;z++) l.setChunkForced((origin.getX()>>4)+x,(origin.getZ()>>4)+z,true);
            for(var p:java.util.List.of(pilot,observer)) {
                p.setGameMode(GameType.SPECTATOR);
                p.teleportTo(l,1878,74,-15,35,6);
            }
        }
        if(stage==130) {
            trial=new SeaTrial(l,origin,true);
            start=l.getGameTime()+80;
            var tool=Rig.TOOL.get().getDefaultInstance();
            SheetTool.select(trial.at(2,0,-4),pilot,tool);
            pilot.getInventory().setItem(0,tool);
            pilot.getInventory().selected=0;
            pilot.inventoryMenu.broadcastChanges();
            Files.writeString(marker,trial.deck.asLong()+" "+start);
        }
        if(trial==null) return;
        int t=(int)(l.getGameTime()-start);
        var center=trial.vessel.logicalPose().position();
        if(t==-55) {
            var deck=localToWorld(l,trial.deck.offset(-2,-1,6).getCenter());
            pilot.setGameMode(GameType.CREATIVE);
            pilot.getAbilities().flying=false;
            pilot.onUpdateAbilities();
            pilot.teleportTo(l,deck.x,deck.y+.65,deck.z,180,-18);
        }
        if(t%3==0) observer.teleportTo(l,center.x()+11,center.y()+6,center.z()-16,35,5);
        if(t==1 || t==130 || t==335)
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
                    "sableseas wave wind "+(t==130?"90":"270"));
        if(t<1) return;
        trial.step(t,false);
        if(t%5==0) {
            var helm=trial.at(-2,0,7);
            var fore=trial.at(0,5,-6);
            System.out.printf("AUTH t=%d helm=%d angle=%d open=%d aboard=%s lines=%d%n",t,helm.angle,fore.angle,
                fore.opening,dev.ryanhcode.sable.Sable.HELPER.getTrackingOrVehicleSubLevel(pilot)==trial.vessel,26-trial.lost);
        }
        if(t==560) server.halt(false);
    }
}
