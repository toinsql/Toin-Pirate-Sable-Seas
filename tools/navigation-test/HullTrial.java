package com.toin.piratesableseas.navigation;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("sableseas")
@PrefixGameTestTemplate(false)
public class HullTrial {
    @GameTest(templateNamespace="minecraft",template="igloo/top")
    public static void winch(GameTestHelper test){
        var level=test.getLevel();
        var player=new net.neoforged.neoforge.common.util.FakePlayer(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"Sailor"));
        for(int z=0;z<=5;z++){
            test.setBlock(3,0,z,Blocks.OAK_PLANKS);
            for(int y=1;y<=4;y++)test.setBlock(3,y,z,Blocks.AIR);
        }
        var drum=new BlockPos(3,1,1);
        var spar=new BlockPos(3,4,5);
        test.setBlock(drum,Rig.SAIL_WINCH.block.get());
        test.setBlock(spar,Rig.YARD.block.get());
        RigEntity w=test.getBlockEntity(drum),s=test.getBlockEntity(spar);
        s.hasSail=true;s.opening=s.target=44;
        w.offset=s.getBlockPos().subtract(w.getBlockPos());
        player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(w.getBlockPos()).add(0,0,2.2));
        player.setNoGravity(true);
        WinchControl.board(player,w,s);
        test.assertTrue(WinchControl.occupied(w),"Winch not reserved");
        int[] paused={0};
        test.runAfterDelay(12,()->WinchControl.input(player,w.getBlockPos(),-1));
        test.runAfterDelay(17,()->{
            WinchControl.input(player,w.getBlockPos(),0);
            paused[0]=s.opening;
            test.assertTrue(s.opening<44 && s.opening>0,"W failed");
        });
        test.runAfterDelay(21,()->{
            test.assertTrue(paused[0]==s.opening,"Continued after release");
            WinchControl.input(player,w.getBlockPos(),1);
        });
        test.runAfterDelay(26,()->{
            test.assertTrue(s.opening>paused[0],"S failed");
            WinchControl.input(player,w.getBlockPos(),2);
        });
        test.runAfterDelay(29,()->{
            test.assertTrue(!WinchControl.occupied(w),"Winch still occupied");
            player.discard();
            test.succeed();
        });
    }

    @GameTest(templateNamespace="minecraft",template="igloo/top",timeoutTicks=150)
    public static void lavaLaunch(GameTestHelper test) {
        var level=test.getLevel();
        var origin=new BlockPos(136,152,8);
        var parts=new java.util.ArrayList<BlockPos>();
        level.setChunkForced(8,0,true);
        var facing=com.toin.piratesableseas.hull.NavalParts.Drive.FACING;
        for(int x=-3;x<=3;x++)for(int z=-4;z<=4;z++)for(int y=0;y<4;y++){
            if(y>0 && Math.abs(x)<3 && Math.abs(z)<4)continue;
            var pos=origin.offset(x,y,z);
            var state=com.toin.piratesableseas.hull.NavalParts.PLATE.get().defaultBlockState();
            if(x==0 && y==1 && z==4) state=com.toin.piratesableseas.hull.NavalParts.SEAL.get()
                    .defaultBlockState().setValue(facing,net.minecraft.core.Direction.SOUTH);
            level.setBlock(pos,state,2);
            parts.add(pos);
        }
        var screw=origin.offset(0,1,5);
        level.setBlock(screw,com.toin.piratesableseas.hull.NavalParts.SCREW.get().defaultBlockState()
                .setValue(facing,net.minecraft.core.Direction.SOUTH),2);
        parts.add(screw);
        var motor=origin.offset(0,1,3);
        var engine=net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                net.minecraft.resources.ResourceLocation.parse("create:creative_motor")).defaultBlockState()
                .setValue(facing,net.minecraft.core.Direction.SOUTH);
        level.setBlock(motor,engine,2);
        parts.add(motor);
        var body=dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(level,origin,parts,
                new dev.ryanhcode.sable.companion.math.BoundingBox3i(origin.offset(-3,0,-4),origin.offset(3,3,5)));
        test.assertTrue(body!=null,"lava hull assembly");
        for(var p:BlockPos.betweenClosed(origin.offset(-7,-7,-7),origin.offset(7,1,7)))
            level.setBlock(p,Blocks.LAVA.defaultBlockState(),2);
        var box=body.getPlot().getBoundingBox();
        var motorPos=new BlockPos(box.minX()+3,box.minY()+1,box.minZ()+7);
        double[] start=new double[1];
        test.runAfterDelay(60,()->{
            var point=body.logicalPose().position();
            System.out.println("LAVA_TRIAL "+point+" "+com.toin.piratesableseas.hull.NavalPhysics.report(level,body,true));
            test.assertTrue(point.y()>151 && point.y()<155,"Obsidian shell did not float");
            test.assertTrue(Math.abs(body.latestLinearVelocity.y())<1,"Unstable lava draft");
            var drive=(com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity)level.getBlockEntity(motorPos);
            start[0]=point.z();
            drive.generatedSpeed.setValue(192);
            drive.updateGeneratedRotation();
        });
        test.runAfterDelay(100,()->{
            var axle=(com.toin.piratesableseas.hull.NavalParts.Axle)level.getBlockEntity(motorPos.south(2));
            double dz=body.logicalPose().position().z()-start[0];
            System.out.println("LAVA_DRIVE rpm="+axle.getSpeed()+" dz="+dz);
            test.assertTrue(Math.abs(axle.getSpeed())>100 && Math.abs(dz)>.12,"No powered lava propulsion");
            test.succeed();
        });
    }

    @GameTest(templateNamespace="minecraft",template="igloo/top",timeoutTicks=120)
    public static void immersion(GameTestHelper test) {
        var level=test.getLevel();
        for(int i=0;i<3;i++){
            final int index=i;
            level.setChunkForced(i+3,0,true);
            var base=new BlockPos(56+16*i,160,8);
            var medium=i==0?Blocks.AIR:i==1?Blocks.WATER:Blocks.LAVA;
            var blocks=new java.util.ArrayList<BlockPos>();
            for(var p:BlockPos.betweenClosed(base.offset(-1,0,-1),base.offset(1,0,1))){
                blocks.add(p.immutable());
                level.setBlock(p,Blocks.OAK_PLANKS.defaultBlockState(),2);
            }
            var body=dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(level,base,blocks,
                    new dev.ryanhcode.sable.companion.math.BoundingBox3i(base.offset(-1,0,-1),base.offset(1,0,1)));
            test.assertTrue(body!=null,"assembly");
            for(var p:BlockPos.betweenClosed(base.offset(-5,-10,-5),base.offset(5,2,5)))
                level.setBlock(p,medium.defaultBlockState(),2);
            for(int delay:new int[]{2,5,10,15,20}) test.runAfterDelay(delay,()->{
                if(delay==20 && com.toin.piratesableseas.SableSeasConfig.displacement.get()) {
                    double y=body.logicalPose().position().y();
                    test.assertTrue(index==1 ? y>160.5 : y<160,"Incorrect flotation for medium "+index);
                }
                System.out.println("HULL_PROBE "+index+" t="+delay+" y="+body.logicalPose().position().y()
                        +" vy="+body.latestLinearVelocity.y()+" mass="+body.getMassTracker().getMass());
            });
        }
        test.runAfterDelay(22,test::succeed);
    }

    /** Rafts and hulls built only of slabs. The slab hold must stay dry and wood must weigh less than water. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",timeoutTicks=160)
    public static void lightCraft(GameTestHelper test) {
        var level=test.getLevel();
        var origin=new BlockPos(136,170,72);
        for(int x=6;x<=10;x++)for(int z=3;z<=5;z++)level.setChunkForced(x,z,true);
        var bodies=new java.util.ArrayList<dev.ryanhcode.sable.sublevel.ServerSubLevel>();
        for(int kind=0;kind<2;kind++){
            var o=origin.offset(24*kind,0,0);
            var parts=new java.util.ArrayList<BlockPos>();
            for(var p:BlockPos.betweenClosed(o.offset(kind==0?-1:-3,0,kind==0?-2:-5),o.offset(kind==0?1:3,kind==0?0:4,kind==0?2:5))){
                if(p.getY()>170 && Math.abs(p.getX()-o.getX())<3 && Math.abs(p.getZ()-o.getZ())<5)continue;
                level.setBlock(p,(kind==0?Blocks.OAK_LOG:Blocks.SPRUCE_SLAB).defaultBlockState(),2);
                parts.add(p.immutable());
            }
            var min=parts.getFirst();var max=parts.getLast();
            bodies.add((dev.ryanhcode.sable.sublevel.ServerSubLevel)dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(level,o,parts,
                    new dev.ryanhcode.sable.companion.math.BoundingBox3i(min,max)));
            for(var p:BlockPos.betweenClosed(o.offset(-9,-8,-10),o.offset(9,0,10)))
                level.setBlock(p,(p.getY()==162 || Math.abs(p.getX()-o.getX())==9 || Math.abs(p.getZ()-o.getZ())==10
                        ?Blocks.STONE:Blocks.WATER).defaultBlockState(),2);
        }
        test.assertTrue(dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyHelper.getMass(level,origin,
                Blocks.BOOKSHELF.defaultBlockState())<=.5,"Untagged wood weighs as much as water");
        test.runAfterDelay(110,()->{
            for(int kind=0;kind<2;kind++){
                var body=bodies.get(kind);
                double keel=body.boundingBox().minY(),vy=body.latestLinearVelocity.y();
                double wet=com.toin.piratesableseas.flood.ShipFloodManager.load(level,body.getUniqueId().toString())[0];
                System.out.println("LIGHT_CRAFT "+kind+" keel="+keel+" vy="+vy+" wet="+wet+" "
                        +com.toin.piratesableseas.hull.NavalPhysics.report(level,body,false));
                test.assertTrue(keel>169.5 && keel<171 && Math.abs(vy)<.2,"Light craft did not float "+kind);
                test.assertTrue(wet<.01,"Water entered through slabs");
            }
            test.succeed();
        });
    }

    /** Above the asynchronous map threshold. It must not drop while the map is pending. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",timeoutTicks=160)
    public static void largeHull(GameTestHelper test) {
        var level=test.getLevel();
        var origin=new BlockPos(240,150,40);
        for(int x=13;x<=16;x++)for(int z=0;z<=4;z++)level.setChunkForced(x,z,true);
        var parts=new java.util.ArrayList<BlockPos>();
        for(var p:BlockPos.betweenClosed(origin.offset(-21,0,-21),origin.offset(21,11,21))){
            int x=p.getX()-origin.getX(),z=p.getZ()-origin.getZ();
            if(p.getY()>origin.getY() && Math.abs(x)<21 && Math.abs(z)<21)continue;
            level.setBlock(p,Blocks.OAK_PLANKS.defaultBlockState(),2);
            parts.add(p.immutable());
        }
        var body=dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(level,origin,parts,
                new dev.ryanhcode.sable.companion.math.BoundingBox3i(origin.offset(-21,0,-21),origin.offset(21,11,21)));
        test.assertTrue(body!=null,"large hull assembly");
        for(var p:BlockPos.betweenClosed(origin.offset(-24,-6,-24),origin.offset(24,1,24)))
            level.setBlock(p,(p.getY()==origin.getY()-6 || Math.abs(p.getX()-origin.getX())==24 || Math.abs(p.getZ()-origin.getZ())==24
                    ?Blocks.STONE:Blocks.WATER).defaultBlockState(),2);
        double[] lowest={1e9};
        var maps=java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<Object,Boolean>());
        for(int t=1;t<=80;t++)test.runAfterDelay(t,()->{
            lowest[0]=Math.min(lowest[0],body.boundingBox().minY());
            maps.add(com.toin.piratesableseas.hull.HullInteriorManager.getOrCompute(level,body,level.getGameTime()));
        });
        test.runAfterDelay(82,()->{
            double y=body.boundingBox().minY(),vy=body.latestLinearVelocity.y();
            long start=System.nanoTime();
            var times=new double[60];
            for(int i=0;i<60;i++){
                long before=System.nanoTime();
                com.toin.piratesableseas.hull.NavalPhysics.tick(level,body);
                times[i]=(System.nanoTime()-before)/1e6;
            }
            double first=times[0];
            java.util.Arrays.sort(times);
            System.out.println("LARGE_COST first="+first+" median="+times[30]+" max="+times[59]+" maps="+maps.size());
            System.out.println("LARGE_HULL keel="+y+" lowest="+lowest[0]+" vy="+vy+" ms="+(System.nanoTime()-start)/6e7
                    +" "+com.toin.piratesableseas.hull.NavalPhysics.report(level,body,false));
            test.assertTrue(lowest[0]>147.5,"Large hull fell while its map was pending");
            test.assertTrue(y>149 && y<152 && Math.abs(vy)<1,"Large hull did not settle");
            test.succeed();
        });
    }
}
