package com.toin.piratesableseas.navigation;

import net.minecraft.core.BlockPos;
import static com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.*;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("sableseas")
@PrefixGameTestTemplate(false)
public class NavigationSmoke {
    @GameTest(templateNamespace="minecraft",template="igloo/top",timeoutTicks=160)
    public static void raft(GameTestHelper test) {
        var level = test.getLevel();
        // Vanilla scatters tests millions of blocks away. Rapier loses sub-block motion there.
        level.setChunkForced(0,0,true);
        BlockPos base = new BlockPos(8,63,8);
        var hull = new java.util.ArrayList<BlockPos>();
        for (var pos:BlockPos.betweenClosed(base.offset(-5,-4,-5),base.offset(5,-1,5)))
            level.setBlock(pos,net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(),2);
        for (var pos:BlockPos.betweenClosed(base.offset(-1,0,-2),base.offset(1,0,2))) {
            hull.add(pos.immutable());
            level.setBlockAndUpdate(pos,net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState());
        }
        for (int i=1;i<=4;i++) {
            var pos=base.above(i);
            hull.add(pos);
            level.setBlockAndUpdate(pos,(i==4 ? Rig.YARD : Rig.MAST).block.get().defaultBlockState());
        }
        var sail=(RigEntity)level.getBlockEntity(base.above(4));
        sail.hasSail=true;
        sail.opening=sail.target=60;
        sail.sync();
        var ship=dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(level,base,hull,
                new dev.ryanhcode.sable.companion.math.BoundingBox3i(base.offset(-1,0,-2),base.offset(1,4,2)));
        test.assertTrue(ship!=null,"Could not assemble raft");
        double[] start = new double[1];
        for (int delay:new int[]{3,10,25}) test.runAfterDelay(delay,() -> {
            var bb=ship.getPlot().getBoundingBox();
            var pos=new BlockPos(bb.minX()+1,bb.maxY(),bb.minZ()+2);
            var point=localToWorld(level,pos.getCenter());
            var world=ship.boundingBox();
            var be=level.getBlockEntity(pos);
            var center=ship.logicalPose().position();
            if (delay==3) start[0]=center.z();
            System.out.println("NavigationSmoke: z "+center.z()+" actual dz "+(center.z()-start[0])+" center velocity "+getVelocityAtWorldPoint(level,pos,new org.joml.Vector3d(center)));
            System.out.println("NavProbe "+delay+" plot "+pos+" hasChunk "+level.hasChunkAt(pos)
                    +" base "+world.minY()+" surface "+floodWaterSurface(level,base.getX(),world.minY(),base.getZ(),level.getGameTime())
                    +" mass "+getSubLevelMass(level,pos)+" point "+point+" orientation "+getOrientationFor(level,pos)
                    +" velocity "+getVelocityAtWorldPoint(level,pos,point)+" rig "+be
                    +" area "+(be instanceof RigEntity r ? r.area()+" pressure "+r.pressure:"none"));
        });
        test.runAfterDelay(30,() -> {
            var v=ship.latestLinearVelocity;
            System.out.println("NavigationSmoke: raft velocity "+v+" bounds "+ship.boundingBox());
            double dz=ship.logicalPose().position().z()-start[0];
            level.setChunkForced(0,0,false);
            System.out.println("NavigationSmoke: net travel "+dz);
            test.assertTrue(v.isFinite() && dz<-.05,"Expected northbound displacement, got "+dz);
            var bb=ship.getPlot().getBoundingBox();
            var yardPos=new BlockPos(bb.minX()+1,bb.maxY(),bb.minZ()+2);
            var mounted=(RigEntity)level.getBlockEntity(yardPos);
            test.assertTrue(mounted.area()==20,"Lost sail during assembly");
            NavalCombat.strike(level,yardPos,false);
            test.assertTrue(mounted.area()==15,"Damaged cloth still at full area");
            NavalCombat.mastFailure(level,yardPos.below());
            test.assertTrue(mounted.area()==0,"Broken mast still driving raft");
            test.succeed();
        });
    }

    @GameTest(templateNamespace="minecraft",template="igloo/top")
    public static void saveAndRestore(GameTestHelper test) {
        BlockPos pos=new BlockPos(2,2,2);
        test.setBlock(pos,Rig.YARD.block.get());
        RigEntity yard=test.getBlockEntity(pos);
        yard.hasSail=true;
        yard.width=8;
        yard.height=6;
        yard.cut=1;
        yard.opening=40;
        yard.target=60;
        yard.art=new byte[3072];
        yard.art[12]=39;
        var registries=test.getLevel().registryAccess();
        var tag=yard.saveWithoutMetadata(registries);
        test.setBlock(pos,Rig.MAST.block.get());
        test.setBlock(pos,Rig.YARD.block.get());
        RigEntity restored=test.getBlockEntity(pos);
        restored.loadCustomOnly(tag,registries);
        test.assertTrue(restored.area()==16 && restored.art[12]==39,"Sail failed to round trip");
        test.runAfterDelay(6,() -> {
            test.assertTrue(restored.opening>40,"Yard did not deploy");
            System.out.println("NavigationSmoke: sail area, art and deployment passed");
            test.succeed();
        });
    }
}
