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
        for(String item:new String[]{"mast_hoop","stay","cut_sail","sail_loft","mast","cleat","deck_wheel"})
            helper.addStoryBoard(ResourceLocation.parse("sableseas:"+item),"navigation",NavigationPonder::along);
        helper.addStoryBoard(Rig.SWEEP.block.getId(),"navigation",NavigationPonder::sweeps);
        lessons(helper,"sail_loft,cut_sail","loft_design","Sailmaking",
                new Step("sableseas:sail_loft",1,1,2,"Right-drag a corner to size the sail. Left-drag to cut its outline."),
                new Step("minecraft:white_wool",2,1,2,"Paint either side or drop a photo. Save the pattern and use wool on the table."),
                new Step("sableseas:yard",4,4,3,"Install the sail on the bow-facing side of the yard. Shears recover it."));
        lessons(helper,"mast,mast_base,mast_band,mast_hoop,stay,boom,ratlines,yard","spar_support","Mast and supports",
                new Step("sableseas:mast_base",3,1,3,"Set a mast base on the deck. Leave enough height for the open sail."),
                new Step("sableseas:mast",3,2,3,"Build the mast vertically. Use the placement arrows to extend it."),
                new Step("sableseas:mast_band",3,3,3,"Tie the band to a deck cleat to brace the mast."),
                new Step("sableseas:mast_hoop",3,4,3,"A hoop, stay or boom can carry a sail. Face the bow when attaching it."),
                new Step("sableseas:ratlines",4,2,3,"Place ratlines beside the mast. Rig support lines separately."));
        lessons(helper,"rigging_tool,sail_winch,pulley,cleat","sheets","Running rigging",
                new Step("sableseas:sail_winch",1,1,2,"Carry string. Start with the rigging tool on the winch."),
                new Step("sableseas:pulley",3,3,3,"Select up to six pulleys in cable order."),
                new Step("sableseas:yard",3,4,3,"Finish on the cloth or any yard section. Use the winch. Hold W to furl, S to open. Shift releases."),
                new Step("sableseas:cleat",5,1,2,"Link a cleat to trim the sail. Scroll the linked tool aboard to change hoist."));
        lessons(helper,"wind_chicken,keel,helm","seamanship","Wind and drift",
                new Step("sableseas:keel",3,1,3,"Align the submerged keel with the bow to reduce sideways drift."),
                new Step("sableseas:mast",3,2,3,"The installation face of the first sail sets the bow."),
                new Step("sableseas:wind_chicken",3,3,3,"Watch the beak for wind direction. Reef in strong gusts."),
                new Step("sableseas:helm",5,2,2,"Inspect damage here with the tool. Steer with a wheel connected to a bearing."));
        lessons(helper,"anchor,anchor_head,anchor_head_small,anchor_head_large,steel_rope,cable_guide,cable_guide_elbow","anchoring","Anchor cable",
                new Step("sableseas:anchor",3,5,3,"Mount the capstan on deck with room to walk around it."),
                new Step("sableseas:cable_guide",3,3,3,"Align the guide openings. Use an elbow at a bend."),
                new Step("sableseas:anchor_head_small",3,1,3,"Select both ends with steel rope. Keep the full path within 48 blocks."),
                new Step("sableseas:anchor",3,5,3,"Use the capstan with an empty hand. Keep the cable path clear."));
        lessons(helper,"hull_panel,bulkhead,bilge,hull_gauge,naval_manual","hull_design","Hull and stability",
                new Step("sableseas:bilge",2,1,3,"Build a closed floor. A stepped bilge changes displacement."),
                new Step("sableseas:hull_panel",2,2,3,"Keep the sides continuous up to the rim."),
                new Step("sableseas:bulkhead",3,2,3,"Divide the hold and keep cargo low. Inspect the assembled hull with a draft gauge."));
        lessons(helper,"obsidian_bilge,obsidian_plate,obsidian_seal,obsidian_propeller,obsidian_patch","lava_drive","Obsidian propulsion",
                new Step("sableseas:obsidian_plate",3,1,4,"Protect every exposed surface with obsidian."),
                new Step("sableseas:obsidian_seal",3,2,4,"Pass a horizontal shaft through a sealed stern."),
                new Step("sableseas:obsidian_propeller",3,2,3,"Place the propeller outside. Power the seal from inside. Reverse shaft speed for reverse thrust."));
        lessons(helper,"repair_plank,wooden_bucket,wooden_water_bucket,sail_patch,ship_repair_kit,repair_extender","damage_control","Damage control",
                new Step("minecraft:spruce_planks",2,1,3,"Seal hull leaks with repair planks first."),
                new Step("minecraft:water",3,1,3,"Scoop out the remaining water with a wooden bucket and empty it overboard."),
                new Step("sableseas:yard",3,4,3,"Use a patch on damaged rigging. Each patch restores one level."),
                new Step("sableseas:mast",3,3,3,"After five minutes without hits, use the kit on a yard with original materials. Extenders add five minutes."));
    }
    private record Step(String block,int x,int y,int z,String text) {}
    private static void lessons(PonderSceneRegistrationHelper<ResourceLocation> helper,String items,String id,String title,Step... steps) {
        for(String item:items.split(",")) helper.addStoryBoard(ResourceLocation.parse("sableseas:"+item),"navigation",(scene,util)->{
            scene.title(id,title);
            scene.configureBasePlate(0,0,7);
            scene.scaleSceneView(id.equals("anchoring")?.65f:.76f);
            scene.showBasePlate();
            var boards=net.minecraft.world.level.block.Blocks.SPRUCE_PLANKS.defaultBlockState();
            var mast=Rig.MAST.block.get().defaultBlockState();
            // Build visible supports before showing each part, leaving the cable path open.
            if(id.equals("anchoring")) {
                for(int x=1;x<=5;x++) for(int z=1;z<=5;z++) {
                    if(x==3 && z==3) continue;
                    scene.world().setBlock(new BlockPos(x,4,z),boards,false);
                    scene.world().showSection(util.select().position(x,4,z),Direction.DOWN);
                }
                for(int y=1;y<=3;y++) {
                    scene.world().setBlock(new BlockPos(1,y,1),boards,false);
                    scene.world().showSection(util.select().position(1,y,1),Direction.UP);
                }
            } else if(id.equals("seamanship")) {
                scene.world().setBlock(new BlockPos(5,1,2),boards,false);
                scene.world().showSection(util.select().position(5,1,2),Direction.UP);
            } else if(id.equals("sheets") || id.equals("damage_control") || id.equals("loft_design")) {
                int x=id.equals("loft_design")?4:3;
                for(int y=1;y<=3;y++) scene.world().setBlock(new BlockPos(x,y,4),mast,false);
                scene.world().showSection(util.select().fromTo(x,1,4,x,3,4),Direction.UP);
                scene.world().setBlock(new BlockPos(x,4,4),mast,false);
                scene.world().showSection(util.select().position(x,4,4),Direction.UP);
            }
            scene.idle(15);
            for(var step:steps) {
                var pos=new BlockPos(step.x,step.y,step.z);
                var state=net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(ResourceLocation.parse(step.block)).defaultBlockState();
                if(!id.equals("anchoring") || step!=steps[steps.length-1]) {
                    scene.world().setBlock(pos,state,false);
                    scene.world().showSection(util.select().position(step.x,step.y,step.z),Direction.DOWN);
                }
                scene.idle(12);
                scene.overlay().showText(100).text(step.text).pointAt(util.vector().centerOf(step.x,step.y,step.z))
                        .placeNearTarget().attachKeyFrame();
                scene.idle(108);
            }
            scene.markAsFinished();
        });
    }
    private static void say(SceneBuilder scene,SceneBuildingUtil util,String text,int x,int y,int z,int ticks) {
        scene.overlay().showText(ticks).text(text).pointAt(util.vector().centerOf(x,y,z)).placeNearTarget().attachKeyFrame();
    }
    private static void change(SceneBuilder scene,BlockPos pos,int ticks,java.util.function.BiConsumer<RigEntity,Integer> act) {
        for(int i=1;i<=ticks;i++) {
            int k=i;
            scene.world().modifyBlockEntity(pos,RigEntity.class,r->act.accept(r,k));
            scene.idle(1);
        }
    }
    /** Fore-and-aft sails, and how to stop a ship and send her astern with canvas alone. */
    private static void along(SceneBuilder scene,SceneBuildingUtil util) {
        scene.title("fore_and_aft","Fore-and-aft sails and going astern");
        scene.configureBasePlate(0,0,7);
        scene.scaleSceneView(.76f);
        scene.showBasePlate();
        var hoop=new BlockPos(3,5,3);
        var stay=new BlockPos(3,1,0);
        for(int y=1;y<=4;y++) scene.world().setBlock(new BlockPos(3,y,3),Rig.MAST.block.get().defaultBlockState(),false);
        scene.world().setBlock(hoop,Rig.MAST_HOOP.block.get().defaultBlockState(),false);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(3,1,3,3,5,3),Direction.DOWN);
        say(scene,util,"Put a mast hoop where the head of the sail will be. Cut a sail along the ship at the Sail Loft.",3,5,3,95);
        scene.idle(100);
        say(scene,util,"Click the hoop from the stern. The boom follows the wind by itself.",3,3,4,95);
        scene.world().modifyBlockEntity(hoop,RigEntity.class,r->{
            r.hasSail=true; r.measured=true; r.cut=ForeAft.GAFF.cut(); r.width=3; r.height=4; r.angle=12;
        });
        change(scene,hoop,30,(r,k)->r.opening=2*k);
        change(scene,hoop,24,(r,k)->r.angle=12+k);
        scene.idle(45);
        say(scene,util,"Click the mast to take command. W / S raise and lower the sail, A / D work the sheet.",3,2,3,100);
        change(scene,hoop,20,(r,k)->r.angle=36-k);
        change(scene,hoop,20,(r,k)->r.opening=60-2*k);
        change(scene,hoop,20,(r,k)->r.opening=20+2*k);
        scene.idle(45);
        scene.world().setBlock(stay,Rig.STAY.block.get().defaultBlockState(),false);
        scene.world().showSection(util.select().position(stay),Direction.DOWN);
        say(scene,util,"A jib hangs from a stay at the bow, with a mast in line behind it.",3,1,0,90);
        scene.world().modifyBlockEntity(stay,RigEntity.class,r->{
            r.hasSail=true; r.measured=true; r.cut=ForeAft.JIB.cut(); r.width=2; r.height=4; r.rake=.6f; r.angle=14;
        });
        change(scene,stay,30,(r,k)->r.opening=2*k);
        scene.idle(65);
        say(scene,util,"Space lays the canvas aback. The wind then stops the ship and pushes her astern. S at a wheel or a cleat does the same.",3,3,3,120);
        for(int i=1;i<=30;i++) {
            int k=i;
            for(var pos:new BlockPos[]{hoop,stay}) scene.world().modifyBlockEntity(pos,RigEntity.class,r->{ r.backing=true; r.aback=2*k; r.angle=Math.round((r.kind==Rig.STAY?14:16)-k*1.9f); });
            scene.idle(1);
        }
        scene.idle(85);
        scene.markAsFinished();
    }
    private static void sweeps(SceneBuilder scene,SceneBuildingUtil util) {
        scene.title("sweeps","Rowing without wind");
        scene.configureBasePlate(0,0,7);
        scene.scaleSceneView(.7f);
        scene.showBasePlate();
        var side=net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
        for(int x=2;x<=4;x++) for(int z=1;z<=5;z++) scene.world().setBlock(new BlockPos(x,1,z),net.minecraft.world.level.block.Blocks.SPRUCE_PLANKS.defaultBlockState(),false);
        scene.world().showSection(util.select().fromTo(2,1,1,4,1,5),Direction.DOWN);
        scene.idle(10);
        var oars=new BlockPos[]{new BlockPos(2,2,2),new BlockPos(4,2,2),new BlockPos(2,2,4),new BlockPos(4,2,4)};
        for(var pos:oars) scene.world().setBlock(pos,Rig.SWEEP.block.get().defaultBlockState().setValue(side,pos.getX()<3?Direction.WEST:Direction.EAST),false);
        scene.world().showSection(util.select().fromTo(2,2,2,4,2,4),Direction.DOWN);
        say(scene,util,"Set sweeps on the rail, facing outward, up to four blocks above the water.",2,2,2,95);
        scene.idle(100);
        say(scene,util,"Click one of them to row. W pulls ahead and S goes astern. Every sweep of the ship keeps your stroke.",4,2,2,110);
        for(var pos:oars) scene.world().modifyBlockEntity(pos,RigEntity.class,r->{ r.angle=Direction.NORTH.get2DDataValue(); r.stroke=1; });
        scene.idle(115);
        say(scene,util,"A / D turn the ship on the spot, to leave a harbour without wind.",2,2,4,95);
        for(var pos:oars) scene.world().modifyBlockEntity(pos,RigEntity.class,r->r.stroke=pos.getX()<3?1:-1);
        scene.idle(100);
        for(var pos:oars) scene.world().modifyBlockEntity(pos,RigEntity.class,r->r.stroke=0);
        scene.idle(10);
        scene.markAsFinished();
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
        scene.overlay().showText(100).text("Listen for a click each full turn. The bell marks the centered rudder shaft.")
                .pointAt(util.vector().centerOf(3,6,3)).placeNearTarget().attachKeyFrame();
        scene.world().rotateSection(rudder,0,35,0,18);
        scene.idle(105);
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
