package com.toin.piratesableseas.navigation;

import net.createmod.ponder.api.registration.*;
import net.createmod.ponder.api.scene.*;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;

public final class NavigationPonder implements PonderPlugin {
    @Override public String getModId() { return "sableseas"; }

    @Override public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        for (Rig part : new Rig[]{Rig.SAIL_LOFT,Rig.MAST,Rig.YARD,Rig.SAIL_WINCH,Rig.HELM,Rig.CLEAT,Rig.PULLEY})
            helper.addStoryBoard(part.block.getId(),"navigation",NavigationPonder::rig);
        helper.addStoryBoard(Rig.WHEEL.getId(),"navigation",NavigationPonder::rudder);
        helper.addStoryBoard(Rig.RUDDER.block.getId(),"navigation",NavigationPonder::rudder);
        helper.addStoryBoard(ResourceLocation.parse("simulated:steering_wheel"),"navigation",NavigationPonder::rudder);
        helper.addStoryBoard(Rig.SAIL.getId(),"navigation",NavigationPonder::rig);
        helper.addStoryBoard(Rig.TOOL.getId(),"navigation",NavigationPonder::rig);
    }
    private static void rudder(SceneBuilder scene, SceneBuildingUtil util) {
        var blocks=net.minecraft.core.registries.BuiltInRegistries.BLOCK;
        var wheel=blocks.get(ResourceLocation.parse("simulated:steering_wheel")).defaultBlockState();
        var shaft=blocks.get(ResourceLocation.parse("create:shaft")).defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS,Direction.Axis.Y);
        var bearing=blocks.get(ResourceLocation.parse("create:mechanical_bearing")).defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING,Direction.DOWN);
        scene.title("rudder","Steering with a Mechanical Bearing");
        scene.configureBasePlate(0,0,7);
        scene.scaleSceneView(.85f);
        scene.showBasePlate();
        var pivot=new BlockPos(3,4,3);
        scene.world().setBlock(pivot.above(2),wheel,false);
        scene.world().setBlock(pivot.above(),shaft,false);
        scene.world().setBlock(pivot,bearing,false);
        scene.world().showSection(util.select().fromTo(3,4,3,3,6,3),Direction.DOWN);
        scene.overlay().showText(90).text("Connect the wheel to a downward-facing Mechanical Bearing at the stern.")
                .pointAt(util.vector().centerOf(3,5,3)).placeNearTarget();
        scene.idle(95);
        scene.overlay().showText(90).text("Choose Only Place near Initial Angle so the blade stays turned.")
                .pointAt(util.vector().centerOf(3,4,3)).placeNearTarget().attachKeyFrame();
        scene.idle(95);
        var blades=util.select().fromTo(3,1,3,3,3,3);
        scene.world().setBlocks(blades,Rig.RUDDER.block.get().defaultBlockState(),false);
        var rudder=scene.world().showIndependentSection(blades,Direction.UP);
        scene.world().configureCenterOfRotation(rudder,pivot.getCenter());
        scene.overlay().showText(95).text("Glue the blades together. Align them with the bow and keep them underwater.")
                .pointAt(util.vector().centerOf(3,2,3)).placeNearTarget().attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(100).text("The Deck Wheel turns 1.5 times for 45 degrees at the shaft. Click the Deck Wheel and steer with A / D.")
                .pointAt(util.vector().centerOf(3,6,3)).placeNearTarget().attachKeyFrame();
        scene.world().rotateSection(rudder,0,35,0,18);
        scene.idle(36);
        scene.world().rotateSection(rudder,0,-70,0,36);
        scene.idle(54);
        scene.overlay().showText(100).text("The Deck Wheel turns 1.5 times for 45 degrees at the shaft. Click the Deck Wheel and steer with A / D.")
                .pointAt(util.vector().centerOf(3,6,3)).placeNearTarget().attachKeyFrame();
        scene.world().rotateSection(rudder,0,35,0,18);
        scene.idle(30);
        scene.markAsFinished();
    }

    private static void rig(SceneBuilder scene,SceneBuildingUtil util) {
        scene.title("navigation","Rigging a sail");
        scene.configureBasePlate(0,0,7);
        scene.scaleSceneView(.8f);
        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(util.select().position(1,1,1),Direction.DOWN);
        scene.overlay().showText(80).text("Save a pattern at the Sail Loft and use wool to cut a sail")
                .pointAt(util.vector().centerOf(1,1,1)).placeNearTarget();
        scene.idle(85);
        scene.world().showSection(util.select().fromTo(3,1,3,3,6,3),Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(1,5,3,2,5,3),Direction.EAST);
        scene.world().showSection(util.select().fromTo(4,5,3,5,5,3),Direction.WEST);
        scene.overlay().showText(80).text("Build a five-block yard. Attach the 5 × 4 sail to its centre.")
                .pointAt(util.vector().centerOf(3,5,3)).placeNearTarget().attachKeyFrame();
        scene.idle(30);
        for(int i=0;i<=30;i++) {
            int opening=i*2;
            scene.world().modifyBlockEntity(new BlockPos(3,5,3),RigEntity.class,r -> {
                r.hasSail=true;
                r.measured=true;
                r.opening=opening;
            });
            scene.idle(1);
        }
        scene.idle(30);
        scene.world().showSection(util.select().position(5,1,2),Direction.DOWN);
        scene.world().showSection(util.select().position(4,5,2),Direction.DOWN);
        scene.world().modifyBlockEntity(new BlockPos(5,1,2),RigEntity.class,r -> {
            r.offset=new BlockPos(-2,4,1);
            r.rigging.guides=new BlockPos[]{new BlockPos(-1,4,0)};
        });
        scene.overlay().showText(85).text("Carry string. Select the winch, pulley and yard in that order.")
                .pointAt(util.vector().centerOf(5,1,2)).placeNearTarget().attachKeyFrame();
        scene.idle(90);
        scene.world().setBlock(new BlockPos(2,1,5),net.minecraft.core.registries.BuiltInRegistries.BLOCK
                .get(ResourceLocation.parse("simulated:steering_wheel")).defaultBlockState(),false);
        scene.world().showSection(util.select().position(2,1,5),Direction.DOWN);
        scene.overlay().showText(85).text("Connect the Aeronautics wheel to a vertical Mechanical Bearing carrying the rudder.")
                .pointAt(util.vector().centerOf(2,1,5)).placeNearTarget().attachKeyFrame();
        scene.idle(90);
        scene.markAsFinished();
    }
}
