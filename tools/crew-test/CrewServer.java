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
        if(Files.exists(marker.resolveSibling("stop.txt")) || stage>0 && ++stage>2000) {
            server.halt(false);
            return;
        }
        if(pilot==null || observer==null) {
            if(stage>0 && trial!=null && l.getGameTime()-start>=535) server.halt(false);
            return;
        }
        if(Boolean.getBoolean("sableseas.duel")) {
            Duel.tick(l,pilot,observer);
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
            start=l.getGameTime()+145;
            var tool=Rig.TOOL.get().getDefaultInstance();
            SheetTool.select(trial.at(2,0,-4),pilot,tool);
            pilot.getInventory().setItem(0,tool);
            pilot.getInventory().selected=0;
            pilot.inventoryMenu.broadcastChanges();
            System.out.println("ASSEMBLED tool="+trial.at(2,0,-4).drumId);
        }
        if(stage==150) trial.disassemble();
        if(stage==180) {
            trial.remount();
            Files.writeString(marker,trial.deck.asLong()+" "+start);
        }
        if(trial==null || stage<180) return;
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
        if(t>=535) {
            damageTest(l,pilot,t);
            if(t==1450) server.halt(false);
            return;
        }
        trial.step(t,false);
        if(t%5==0) {
            var helm=trial.at(-2,0,7);
            var fore=trial.at(0,5,-6);
            System.out.printf("AUTH t=%d helm=%d angle=%d open=%d aboard=%s lines=%d%n",t,helm.angle,fore.angle,
                fore.opening,dev.ryanhcode.sable.Sable.HELPER.getTrackingOrVehicleSubLevel(pilot)==trial.vessel,26-trial.lost);
        }
    }

    static void damageTest(net.minecraft.server.level.ServerLevel l,net.minecraft.server.level.ServerPlayer pilot,int t) throws Exception {
        var yard=trial.at(0,5,-6);
        var id=trial.vessel.getUniqueId();
        var pos=trial.deck.offset(1,-4,0);
        var inv=pilot.getInventory();
        var wheelPos=trial.deck.offset(1,0,7);
        if(t==535) {
            pilot.setGameMode(GameType.SURVIVAL);
            inv.setItem(3,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DARK_OAK_PLANKS,2));
            inv.setItem(4,Rig.PATCH.get().getDefaultInstance());
            inv.setItem(5,Rig.KIT.get().getDefaultInstance());
            var wheel=net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("simulated:steering_wheel"));
            l.setBlockAndUpdate(wheelPos,wheel.defaultBlockState());
            System.out.println("WHEEL "+wheel);
        }
        if(t==548 || t==560) {
            var w=l.getBlockEntity(wheelPos);
            if(w!=null) w.getClass().getMethod("updateTargetAngle",float.class).invoke(w,30f);
        }
        if(t==550) {
            var shot=net.minecraft.world.entity.EntityType.ARROW.create(l);
            var muzzle=localToWorld(l,yard.getBlockPos().getCenter().add(1.5,-2,-2));
            var velocity=trial.vessel.logicalPose().orientation().transform(new org.joml.Vector3d(0,0,2.5));
            shot.setPos(muzzle.x,muzzle.y,muzzle.z);
            shot.setDeltaMovement(velocity.x,velocity.y,velocity.z);
            l.addFreshEntity(shot);
            NavalCombat.strike(l,pos,true);
            l.removeBlock(pos,false);
            NavalCombat.repair(yard,pilot,inv.getItem(5));
        }
        if(t==595) {
            advanceRepairWindow(l,id);
            NavalCombat.repair(yard,pilot,inv.getItem(5));
            yard.interact(pilot,inv.getItem(4),null);
        }
        if(t==650) {
            for(int x=-3;x<=3;x++) for(int z=-5;z<=5;z++) {
                var hole=pos.offset(x-1,0,z);
                NavalCombat.strike(l,hole,true);
                l.removeBlock(hole,false);
            }
        }
        if(t%10==0) System.out.println("BATTLE t="+t+" damage="+yard.damage+" hole="+l.isEmptyBlock(pos)
            +" planks="+inv.getItem(3).getCount()+" patch="+inv.getItem(4).getCount()+" rudder="+trial.at(0,-5,11).angle
            +" y="+trial.vessel.logicalPose().position().y()+" "+NavalCombat.watch(l,id)+" "
            +com.toin.piratesableseas.flood.ShipFloodManager.status(l,id.toString()));
    }

    static void advanceRepairWindow(net.minecraft.server.level.ServerLevel l,java.util.UUID id) throws Exception {
        // Advance only the battle timer, leaving interpolation and Sable ticks alone.
        var get=NavalCombat.class.getDeclaredMethod("get",net.minecraft.server.level.ServerLevel.class);
        get.setAccessible(true);
        var field=NavalCombat.class.getDeclaredField("battles");
        field.setAccessible(true);
        var b=((java.util.Map<?,?>)field.get(get.invoke(null,l))).get(id);
        if(b==null) throw new IllegalStateException("No battle recorded for "+id);
        var last=b.getClass().getDeclaredField("last");
        last.setAccessible(true);
        last.setLong(b,l.getGameTime()-6001);
    }
}
