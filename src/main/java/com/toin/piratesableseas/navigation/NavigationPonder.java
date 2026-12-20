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
        helper.addStoryBoard(Rig.SAIL.getId(),"navigation",NavigationPonder::rig);
        helper.addStoryBoard(Rig.TOOL.getId(),"navigation",NavigationPonder::rig);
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
        scene.world().showSection(util.select().position(2,1,5),Direction.DOWN);
        scene.overlay().showText(85).text("Steer with the helm. Scroll with the tool aboard to reef the sail")
                .pointAt(util.vector().centerOf(2,1,5)).placeNearTarget().attachKeyFrame();
        scene.idle(90);
        scene.markAsFinished();
    }
}
