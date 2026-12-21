package com.toin.piratesableseas.navigation;

import dev.ryanhcode.sable.Sable;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import java.nio.file.Files;
import java.util.*;
import static com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.localToWorld;

@EventBusSubscriber(modid="sableseas")
public final class Duel {
    static SeaTrial a,b;
    static long start;
    static final String CBC="createbigcannons:";
    static final BlockPos port=CrewServer.origin;
    static final BlockPos starboard=port.east(27);

    @SubscribeEvent public static void shot(EntityJoinLevelEvent event) {
        if(a==null || !(event.getLevel() instanceof ServerLevel l)) return;
        var e=event.getEntity();
        var id=BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
        if(id.getNamespace().equals("createbigcannons")) {
            var va=localToWorld(l,mount(a,1).getCenter());
            var vb=localToWorld(l,mount(b,-1).getCenter());
            double fromA=va.distance(e.getX(),e.getY(),e.getZ());
            double fromB=vb.distance(e.getX(),e.getY(),e.getZ());
            System.out.println("SHOT t="+(l.getGameTime()-start)+" type="+id+" side="+(fromA<fromB?1:-1)
                    +" nearest="+Math.min(fromA,fromB)+" pos="+e.position()+" velocity="+e.getDeltaMovement());
        }
    }
    static Block block(String name) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(name)).orElseThrow();
    }
    static ItemStack ammo(String name) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(CBC+name)).orElseThrow().getDefaultInstance();
    }
    static BlockPos mount(SeaTrial s,int side) {return s.deck.offset(2*side,0,side);}
    static BlockPos wheel(SeaTrial s) {return s.deck.offset(-2,0,7);}

    @SuppressWarnings("unchecked")
    static void arm(SeaTrial s,int side) throws Exception {
        var l=s.level;
        var gun=mount(s,side);
        Direction aim=side==1?Direction.EAST:Direction.WEST;
        var base=block(CBC+"fixed_cannon_mount");
        var rotation=(net.minecraft.world.level.block.state.properties.DirectionProperty)base.getStateDefinition().getProperty("rotation");
        l.setBlockAndUpdate(gun,base.defaultBlockState().setValue(BlockStateProperties.FACING,Direction.UP).setValue(rotation,Direction.NORTH));
        var type=Class.forName("rbasamoyai.createbigcannons.cannons.autocannon.AutocannonBlock");
        for(int i=0;i<4;i++) {
            var point=gun.above().relative(aim,i);
            var part=block(CBC+"steel_autocannon_"+(i==0?"breech":"barrel"));
            l.setBlockAndUpdate(point,part.defaultBlockState().setValue(BlockStateProperties.FACING,aim));
            type.getMethod("onPlace",net.minecraft.world.level.Level.class,BlockPos.class).invoke(null,l,point);
        }
        var breech=l.getBlockEntity(gun.above());
        var queue=(Deque<ItemStack>)breech.getClass().getMethod("getInputBuffer").invoke(breech);
        for(int i=0;i<5;i++) {
            var cartridge=ammo("autocannon_cartridge");
            cartridge.getItem().getClass().getMethod("writeProjectile",ItemStack.class,ItemStack.class)
                .invoke(null,ammo("ap_autocannon_round"),cartridge);
            queue.add(cartridge);
        }
        breech.setChanged();
        System.out.println("ARM side="+side+" rounds="+queue.size()+" gun="+gun);
    }
    static void battery(SeaTrial s,int side,int t) throws Exception {
        var l=s.level;
        var gun=mount(s,side);
        if(t==-70) {
            l.setBlockAndUpdate(wheel(s),block("simulated:steering_wheel").defaultBlockState());
            for(int z=-6;z<=6;z++) if(Math.abs(z-side)>1)
                for(int y=0;y<=3;y++) l.setBlockAndUpdate(s.deck.offset(side*4,y,z),Blocks.OAK_PLANKS.defaultBlockState());
            arm(s,side);
        }
        if(t==-45) l.setBlockAndUpdate(gun.north(),Blocks.REDSTONE_BLOCK.defaultBlockState());
        if(t==-25) {
            var mount=l.getBlockEntity(gun);
            System.out.println("GUN side="+side+" entity="+mount.getClass().getMethod("getContraption").invoke(mount)
                +" error="+mount.getClass().getMethod("getLastAssemblyException").invoke(mount));
        }
        if(t==25 || t==180) l.setBlockAndUpdate(gun.south(),Blocks.REDSTONE_BLOCK.defaultBlockState());
        if(t==41 || t==215) l.removeBlock(gun.south(),false);
        if(t>=0 && t%5==0) {
            int holes=0;
            for(int z=-6;z<=6;z++) if(Math.abs(z-side)>1)
                for(int y=0;y<=3;y++) if(l.isEmptyBlock(s.deck.offset(side*4,y,z))) holes++;
            var rudder=s.at(0,-4,11);
            var fore=s.at(0,5,-6);
            var center=s.vessel.logicalPose().position();
            var bow=s.vessel.logicalPose().orientation().transform(new org.joml.Vector3d(0,0,-1));
            int lines=(int)s.lines.stream().filter(r->SheetTool.endpoint(r)!=null).count();
            System.out.printf(Locale.ROOT,"DUEL t=%d side=%d x=%.2f y=%.2f z=%.2f yaw=%.2f rudder=%d angle=%d open=%d holes=%d lines=%d battle=%s%n",
                t,side,center.x(),center.y(),center.z(),Math.toDegrees(Math.atan2(bow.x,-bow.z)),rudder.angle,fore.angle,fore.opening,
                holes,lines,NavalCombat.watch(l,s.vessel.getUniqueId()).startsWith("Combate"));
        }
    }
    static void tick(ServerLevel l,ServerPlayer pilot,ServerPlayer observer) throws Exception {
        int stage=CrewServer.stage;
        if(stage==0) {
            CrewServer.stage=1;
            l.setDayTime(3000);
            for(int x=-1;x<=3;x++) for(int z=-4;z<=1;z++) l.setChunkForced((port.getX()>>4)+x,(port.getZ()>>4)+z,true);
            for(var p:List.of(pilot,observer)) {
                p.setGameMode(GameType.SPECTATOR);
                p.teleportTo(l,1879,75,-15,0,12);
            }
        }
        if(stage==130) {
            a=new SeaTrial(l,port,true);
            b=new SeaTrial(l,starboard,true);
            start=l.getGameTime()+100;
            Files.writeString(CrewServer.marker,a.deck.asLong()+" "+start+" "+b.deck.asLong());
            var tool=Rig.TOOL.get().getDefaultInstance();
            SheetTool.select(a.at(2,0,-4),pilot,tool);
            pilot.getInventory().setItem(0,tool);
            pilot.getInventory().selected=1;
            pilot.inventoryMenu.broadcastChanges();
            l.getServer().getCommands().performPrefixedCommand(l.getServer().createCommandSourceStack(),"sableseas wave wind 270");
        }
        if(a==null) return;
        int t=(int)(l.getGameTime()-start);
        battery(a,1,t);
        battery(b,-1,t);
        if(t==-30) {
            var deck=localToWorld(l,a.deck.offset(-2,-1,5).getCenter());
            pilot.setGameMode(GameType.CREATIVE);
            pilot.getAbilities().flying=false;
            pilot.onUpdateAbilities();
            pilot.teleportTo(l,deck.x,deck.y+.65,deck.z,0,23);
        }
        var center=a.vessel.logicalPose().position();
        if(t%3==0) observer.teleportTo(l,center.x()+13,center.y()+10,center.z()-23,0,14);
        if(t>=0 && t%10==0) System.out.println("PILOT t="+t+" aboard="+(Sable.HELPER.getTrackingOrVehicleSubLevel(pilot)==a.vessel)
                +" tool="+pilot.getMainHandItem().is(Rig.TOOL.get())+" damage="+a.at(2,0,-4).damage+" target="+a.at(0,5,-6).target);
        if(t==635) {
            pilot.setGameMode(GameType.SURVIVAL);
            pilot.getInventory().setItem(6,new ItemStack(Blocks.OAK_PLANKS,16));
            pilot.getInventory().setItem(7,Rig.KIT.get().getDefaultInstance());
            NavalCombat.repair(a.at(0,5,-6),pilot,pilot.getInventory().getItem(7));
            System.out.println("LOCKED planks="+pilot.getInventory().getItem(6).getCount());
        }
        if(t==645) {
            CrewServer.advanceRepairWindow(l,a.vessel.getUniqueId());
            NavalCombat.repair(a.at(0,5,-6),pilot,pilot.getInventory().getItem(7));
            System.out.println("PATCHED planks="+pilot.getInventory().getItem(6).getCount());
        }
        if(t>=680) l.getServer().halt(false);
    }
}
