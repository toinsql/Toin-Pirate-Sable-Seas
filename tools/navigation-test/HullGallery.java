package com.toin.piratesableseas.navigation;

import com.toin.piratesableseas.hull.*;
import java.util.ArrayList;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Pictures of the 0.5.0 stations, hull damage, parts, lava hold and inspection screens. */
@EventBusSubscriber(modid="sableseas",value=Dist.CLIENT)
public final class HullGallery {
    private static final BlockPos O=new BlockPos(8,180,8);
    private static int frames;
    private static boolean entered;
    private static dev.ryanhcode.sable.sublevel.ServerSubLevel wood,dark;
    private static BlockPos motor;
    private static final long start=System.nanoTime();

    private static void at(ServerLevel l,ServerPlayer p,BlockPos o,double x,double y,double z,float yaw,float pitch){
        p.teleportTo(l,o.getX()+x,o.getY()+y,o.getZ()+z,yaw,pitch);
    }
    private static dev.ryanhcode.sable.sublevel.ServerSubLevel launch(ServerLevel l,BlockPos o,BlockState shell,BlockState fluid,boolean powered){
        for(int cx=-1;cx<=1;cx++)for(int cz=-1;cz<=1;cz++)l.setChunkForced((o.getX()>>4)+cx,(o.getZ()>>4)+cz,true);
        var facing=NavalParts.Drive.FACING;
        var parts=new ArrayList<BlockPos>();
        for(int x=-3;x<=3;x++)for(int z=-4;z<=4;z++)for(int y=0;y<4;y++){
            if(y>0 && Math.abs(x)<3 && Math.abs(z)<4)continue;
            var state=powered && x==0 && y==1 && z==4?NavalParts.SEAL.get().defaultBlockState().setValue(facing,Direction.SOUTH):shell;
            l.setBlock(o.offset(x,y,z),state,2);
            parts.add(o.offset(x,y,z));
        }
        if(powered){
            l.setBlock(o.offset(0,1,5),NavalParts.SCREW.get().defaultBlockState().setValue(facing,Direction.SOUTH),2);
            l.setBlock(o.offset(0,1,3),net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                    net.minecraft.resources.ResourceLocation.parse("create:creative_motor")).defaultBlockState().setValue(facing,Direction.SOUTH),2);
            parts.add(o.offset(0,1,5));parts.add(o.offset(0,1,3));
        }
        var ship=(dev.ryanhcode.sable.sublevel.ServerSubLevel)dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(l,o,parts,
                new dev.ryanhcode.sable.companion.math.BoundingBox3i(o.offset(-3,0,-4),o.offset(3,3,5)));
        for(var p:BlockPos.betweenClosed(o.offset(-9,-4,-13),o.offset(9,1,9))){
            int x=Math.abs(p.getX()-o.getX()),z=p.getZ()-o.getZ();
            l.setBlock(p,p.getY()==o.getY()-4 || x==9 || z==-13 || z==9?Blocks.POLISHED_BLACKSTONE.defaultBlockState():fluid,2);
        }
        return ship;
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        if(!Boolean.getBoolean("sableseas.hullView"))return;
        var mc=Minecraft.getInstance();
        if(System.nanoTime()-start>150_000_000_000L){System.out.println("HULLVIEW TIMEOUT "+frames);mc.stop();return;}
        mc.options.pauseOnLostFocus=false;
        if(!entered && mc.screen instanceof TitleScreen && mc.getOverlay()==null){
            entered=true;
            mc.createWorldOpenFlows().createFreshLevel("Hull-"+System.currentTimeMillis(),
                    new LevelSettings("Hull",GameType.CREATIVE,false,Difficulty.PEACEFUL,true,new GameRules(),WorldDataConfiguration.DEFAULT),
                    new WorldOptions(771L,false,false),WorldPresets::createNormalWorldDimensions,mc.screen);
            return;
        }
        if(mc.player==null || mc.level==null || mc.getSingleplayerServer()==null)return;
        frames++;
        final int f=frames;
        if(f==82 || f==106 || f==116 || f==129)System.out.println("WINCH "+f+" "+WinchControl.views.get(mc.player.getId()));
        switch(f){
            case 82->NavigationGallery.capture(mc,"approach");
            case 96->mc.options.keyUp.setDown(true);
            case 106->NavigationGallery.capture(mc,"haul");
            case 110->{mc.options.keyUp.setDown(false);mc.options.keyDown.setDown(true);mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);}
            case 116->NavigationGallery.capture(mc,"haul3");
            case 129->NavigationGallery.capture(mc,"open3");
            case 131->{mc.options.keyDown.setDown(false);mc.options.keyShift.setDown(true);mc.options.setCameraType(CameraType.FIRST_PERSON);}
            case 136->mc.options.keyShift.setDown(false);
            case 60->NavigationGallery.capture(mc,"parts");
            case 230->NavigationGallery.capture(mc,"holes");
            case 262->NavigationGallery.capture(mc,"lava");
            case 312->NavigationGallery.capture(mc,"lavaMoved");
            case 330->NavigationGallery.capture(mc,"gauge");
            case 331->{if(mc.screen!=null)for(var w:mc.screen.children())if(w instanceof net.minecraft.client.gui.components.Button b)b.onPress();}
            case 336->NavigationGallery.capture(mc,"section");
            case 337->{mc.setScreen(null);net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                    net.minecraft.resources.ResourceLocation.parse("sableseas:naval_manual")).use(mc.level,mc.player,net.minecraft.world.InteractionHand.MAIN_HAND);}
            case 342->NavigationGallery.capture(mc,"manual");
            case 346->{System.out.println("HULLVIEW DONE");mc.stop();}
            default->{}
        }
        mc.getSingleplayerServer().execute(()->server(f,mc.getSingleplayerServer()));
    }
    private static void server(int f,net.minecraft.server.MinecraftServer server){
        var l=server.overworld();
        var p=server.getPlayerList().getPlayers().getFirst();
        if(f==5){
            l.setDayTime(4000);
            for(var q:BlockPos.betweenClosed(O.offset(-9,0,-9),O.offset(9,0,12)))l.setBlock(q,Blocks.SPRUCE_PLANKS.defaultBlockState(),2);
            var parts=new Object[]{NavalParts.PLANK.get(),NavalParts.WALL.get(),NavalParts.BILGE.get(),NavalParts.DARK_BILGE.get(),
                    NavalParts.PLATE.get(),NavalParts.SEAL.get(),NavalParts.SCREW.get(),Rig.SAIL_WINCH.block.get()};
            for(int i=0;i<parts.length;i++){
                var s=((net.minecraft.world.level.block.Block)parts[i]).defaultBlockState();
                if(s.hasProperty(BlockStateProperties.FACING))s=s.setValue(BlockStateProperties.FACING,Direction.NORTH);
                l.setBlock(O.offset(6-2*i,1,-4),s,3);
            }
            l.setBlock(O.offset(0,1,1),Rig.SAIL_WINCH.block.get().defaultBlockState(),3);
            for(int y=1;y<=8;y++)l.setBlock(O.offset(0,y,8),Blocks.SPRUCE_LOG.defaultBlockState(),3);
            l.setBlock(O.offset(0,7,7),Rig.YARD.block.get().defaultBlockState(),3);
            var w=(RigEntity)l.getBlockEntity(O.offset(0,1,1));
            var s=(RigEntity)l.getBlockEntity(O.offset(0,7,7));
            s.hasSail=true;s.opening=s.target=44;
            w.offset=s.getBlockPos().subtract(w.getBlockPos());
            s.sync();w.sync();
        }
        if(f==8 || f==30){p.setGameMode(GameType.SPECTATOR);at(l,p,O,-.5,2.2,-11.5,0,18);}
        if(f==66){p.setGameMode(GameType.CREATIVE);p.getAbilities().flying=false;p.onUpdateAbilities();at(l,p,O,3.2,1,-1.5,30,0);}
        if(f==74)WinchControl.board(p,(RigEntity)l.getBlockEntity(O.offset(0,1,1)),(RigEntity)l.getBlockEntity(O.offset(0,7,7)));
        if(f==140){
            wood=launch(l,O.offset(48,0,0),Blocks.OAK_PLANKS.defaultBlockState(),Blocks.WATER.defaultBlockState(),false);
            dark=launch(l,O.offset(-48,0,0),NavalParts.PLATE.get().defaultBlockState(),Blocks.LAVA.defaultBlockState(),true);
            var b=dark.getPlot().getBoundingBox();
            motor=new BlockPos(b.minX()+3,b.minY()+1,b.minZ()+7);
            p.setGameMode(GameType.SPECTATOR);
        }
        if(f>=142 && f<232 && f%10==2){
            var c=wood.logicalPose().position();
            p.teleportTo(l,c.x()+8,c.y()+1.2,c.z(),90,20);
        }
        if(f==200){
            var b=wood.getPlot().getBoundingBox();
            var data=HullDamageData.get(l);
            for(int i=0;i<4;i++){
                var q=new BlockPos(b.maxX(),b.minY()+3,b.minZ()+1+2*i);
                System.out.println("PUNCTURE "+HullDamageManager.puncture(l,q,Direction.EAST,false));
                if(i==1)for(int n=0;n<3;n++)HullDamageManager.puncture(l,q,Direction.EAST,true);
                if(i>1)repair(data,q);
            }
        }
        if(f==234 || f==250)at(l,p,O.offset(-48,0,0),.5,11,-6,0,64);
        if(f==264){
            var drive=(com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity)l.getBlockEntity(motor);
            drive.generatedSpeed.setValue(192);drive.updateGeneratedRotation();
        }
        if(f==300)System.out.println("LAVA_POSE "+dark.logicalPose().position());
        if(f==318)net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p,NavalPhysics.reading(l,dark,true));
    }
    private static void repair(HullDamageData data,BlockPos q){
        data.damage.computeIfPresent(q.asLong(),(k,d)->d.repair(d.outside(),false));
        data.revision++;
    }
}
