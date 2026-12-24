package com.toin.piratesableseas.navigation;

import java.util.*;
import java.util.function.*;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.registration.*;
import net.createmod.ponder.api.scene.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.Vec3;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/**
 * The lessons of the shipyard. Each one builds what it talks about and moves it as the game does.
 * The bow points to the lower left of the picture, which is north. Texts live in the language files,
 * under sableseas.ponder; the English here is the fallback.
 */
public final class NavigationPonder implements PonderPlugin {
    @Override public String getModId() { return "sableseas"; }
    private static ResourceLocation id(String name) { return name.contains(":")?ResourceLocation.parse(name):ResourceLocation.fromNamespaceAndPath("sableseas",name); }

    private static final List<String> SHIP=List.of("hull_panel","mast","yard","sail_loft","cut_sail","mast_hoop","stay","sail_winch","cleat","deck_wheel","rudder","sweep","keel",
            "anchor","bowsprit","cutwater","beakhead","figurehead","ram","hawsehole","bilge_pump","scupper","fender","ship_bell","crows_nest","binnacle","bollard","davit","ship_lantern");

    @Override public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        helper.registerTag(id("ships")).addToIndex().item(Rig.WHEEL.get(),true,false).title("Ships").description("Everything a sailing ship is built and handled with").register();
        for(var name:SHIP) helper.addToTag(id("ships")).add(id(name));
    }
    @Override public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        // The first lesson of a block is the one that answers "what is this for".
        teach(helper,"sail_loft,cut_sail",NavigationPonder::loft);
        teach(helper,"yard,sail_winch,cut_sail,rigging_tool,pulley",NavigationPonder::square);
        teach(helper,"mast_hoop,stay,cut_sail,sail_loft,mast",NavigationPonder::along);
        teach(helper,"yard,cut_sail",NavigationPonder::studs);
        teach(helper,"mast,mast_base,mast_band,ratlines,boom,yard,mast_hoop,stay,cleat",NavigationPonder::spars);
        teach(helper,"cleat,sail_winch,pulley,rigging_tool,yard",NavigationPonder::sheets);
        teach(helper,"rudder,deck_wheel,simulated:steering_wheel",NavigationPonder::rudder);
        teach(helper,"binnacle,deck_wheel",NavigationPonder::course);
        teach(helper,"wind_chicken,keel,helm",NavigationPonder::wind);
        teach(helper,"sweep",NavigationPonder::sweeps);
        teach(helper,"cutwater,beakhead,bowsprit,figurehead,ram,hawsehole",NavigationPonder::bow);
        teach(helper,"bowsprit,beakhead",NavigationPonder::headsails);
        teach(helper,"figurehead",NavigationPonder::figures);
        teach(helper,"bilge_pump,scupper,ship_bell",NavigationPonder::bilge);
        teach(helper,"crows_nest,ship_lantern,ship_bell",NavigationPonder::watch);
        teach(helper,"bollard,fender",NavigationPonder::mooring);
        teach(helper,"davit",NavigationPonder::davits);
        teach(helper,"anchor,anchor_head,anchor_head_small,anchor_head_large,steel_rope,cable_guide,cable_guide_elbow,hawsehole",NavigationPonder::anchoring);
        teach(helper,"hull_panel,bulkhead,bilge,hull_gauge,naval_manual",NavigationPonder::hull);
        teach(helper,"obsidian_propeller,obsidian_plate,obsidian_bilge,obsidian_seal,obsidian_patch",NavigationPonder::lava);
        teach(helper,"repair_plank,wooden_bucket,wooden_water_bucket,sail_patch,ship_repair_kit,repair_extender,bilge_pump",NavigationPonder::repairs);
    }
    private static void teach(PonderSceneRegistrationHelper<ResourceLocation> helper,String items,Consumer<Stage> lesson) {
        for(var name:items.split(",")) helper.addStoryBoard(id(name),"navigation",(scene,util)->{ var s=new Stage(scene,util); lesson.accept(s); scene.markAsFinished(); });
    }

    /** A 7 by 7 floor and the few gestures that every lesson is made of. */
    private static final class Stage {
        final SceneBuilder scene;
        final SceneBuildingUtil util;
        Stage(SceneBuilder scene,SceneBuildingUtil util) { this.scene=scene; this.util=util; }
        /** An empty floor. */
        void open(String id,String title,float scale) {
            fill(Blocks.AIR.defaultBlockState(),0,1,0,6,7,6);
            rigged(id,title,scale);
        }
        /** The floor with the mast, yard, winch and pulley of the structure file on it, still out of sight. */
        void rigged(String id,String title,float scale) {
            scene.title(id,title);
            scene.configureBasePlate(0,0,7);
            scene.scaleSceneView(scale);
            scene.showBasePlate();
        }
        static BlockState state(String name) { return BuiltInRegistries.BLOCK.get(id(name)).defaultBlockState(); }
        static BlockState state(String name,Direction facing) { return state(name).setValue(HORIZONTAL_FACING,facing); }
        static ItemStack item(String name) { return BuiltInRegistries.ITEM.get(id(name)).getDefaultInstance(); }
        void set(BlockState state,int x,int y,int z) { scene.world().setBlock(new BlockPos(x,y,z),state,false); }
        void fill(BlockState state,int x,int y,int z,int x1,int y1,int z1) { for(var q:BlockPos.betweenClosed(x,y,z,x1,y1,z1)) scene.world().setBlock(q.immutable(),state,false); }
        void show(int x,int y,int z,int x1,int y1,int z1,Direction from) { scene.world().showSection(util.select().fromTo(x,y,z,x1,y1,z1),from); }
        /** Sets one block and lets it come down into its place. */
        BlockPos put(BlockState state,int x,int y,int z) { return put(state,x,y,z,Direction.DOWN); }
        BlockPos put(BlockState state,int x,int y,int z,Direction from) {
            set(state,x,y,z);
            show(x,y,z,x,y,z,from);
            return new BlockPos(x,y,z);
        }
        /** Swaps a block that is already on show. */
        void swap(BlockState state,int x,int y,int z) { scene.world().setBlock(new BlockPos(x,y,z),state,true); }
        /** Speaks for as long as the line takes to read, and waits. */
        void say(String text,double x,double y,double z) { speak(text,x,y,z); scene.idle(pace(text)); }
        void speak(String text,double x,double y,double z) {
            scene.overlay().showText(pace(text)-6).text(text).pointAt(new Vec3(x+.5,y+.5,z+.5)).placeNearTarget().attachKeyFrame();
        }
        static int pace(String text) { return Math.clamp(46+(int)(text.length()*.72),84,150); }
        void hand(double x,double y,double z,String item,int ticks) {
            var it=scene.overlay().showControls(new Vec3(x+.5,y+.5,z+.5),Pointing.DOWN,ticks).rightClick();
            if(item!=null) it.withItem(item(item));
        }
        void rig(BlockPos pos,Consumer<RigEntity> act) { scene.world().modifyBlockEntity(pos,RigEntity.class,act); }
        /** One small change a tick, so that sails and booms run as they do at sea. */
        void run(BlockPos pos,int ticks,BiConsumer<RigEntity,Integer> act) {
            for(int i=1;i<=ticks;i++) { int k=i; rig(pos,r->act.accept(r,k)); scene.idle(1); }
        }
        void wait(int ticks) { scene.idle(ticks); }
        void mast(int x,int y,int z,int top) { fill(state("mast"),x,y,z,x,top,z); show(x,y,z,x,top,z,Direction.DOWN); }
        void sea(int x,int z,int x1,int z1) { fill(Blocks.WATER.defaultBlockState(),x,1,z,x1,1,z1); show(x,1,z,x1,1,z1,Direction.UP); }
    }
    private static final Direction BOW=Direction.NORTH;
    private static BlockState planks() { return Blocks.SPRUCE_PLANKS.defaultBlockState(); }
    private static void hang(RigEntity r,int cut,int w,int h,int angle) { r.hasSail=true; r.measured=true; r.cut=cut; r.width=w; r.height=h; r.angle=angle; }

    // Sails

    private static void loft(Stage s) {
        s.open("loft_design","Cutting a sail",.9f);
        s.wait(10);
        s.put(Stage.state("sail_loft",BOW),3,1,2);
        s.wait(10);
        s.hand(3,2,2,null,50);
        s.say("Click the Sail Loft and pick a sail: square ones hang from a yard, the others go along the ship, on a mast or a stay.",3,1,2);
        s.say("Drag a corner with the right button to change its size. With the free cut, the left button shapes the edge.",3,1,2);
        s.say("Paint each face with the brush, or drop a picture on the window. Then save the pattern.",3,1,2);
        s.hand(3,2,2,"minecraft:white_wool",60);
        s.say("Click the Sail Loft again with wool in hand to cut the sail. The screen says how much it takes.",3,1,2);
        s.fill(Stage.state("mast"),3,1,5,3,6,5);
        s.show(3,1,5,3,6,5,Direction.DOWN);
        var hoop=s.put(Stage.state("mast_hoop",BOW),3,5,5);
        s.wait(8);
        s.rig(hoop,r->hang(r,ForeAft.GAFF.cut(),3,4,24));
        s.run(hoop,30,(r,k)->r.opening=2*k);
        s.hand(3,4,5,"minecraft:shears",60);
        s.say("Shears take a sail down again, with its cut and its painting.",3,3,5);
    }
    private static void square(Stage s) {
        s.rigged("navigation","Rigging a square sail",.8f);
        s.wait(10);
        s.show(3,1,3,3,6,3,Direction.DOWN);
        s.wait(8);
        s.show(1,5,3,2,5,3,Direction.EAST);
        s.show(4,5,3,5,5,3,Direction.WEST);
        s.say("Build a yard across the mast, as wide as the sail. Leave the height of the sail free under it.",3,5,3);
        s.hand(3,5,2,"cut_sail",50);
        s.speak("Click the yard with the sail from the bow side. The first sail of a ship tells her which way is ahead.",3,5,3);
        s.wait(30);
        var yard=new BlockPos(3,5,3);
        s.rig(yard,r->{ r.hasSail=true; r.measured=true; });
        s.run(yard,30,(r,k)->r.opening=2*k);
        s.wait(60);
        s.show(5,1,2,5,1,2,Direction.DOWN);
        s.show(4,5,2,4,5,2,Direction.DOWN);
        s.hand(5,2,2,"rigging_tool",60);
        s.say("Carry string and use the rigging tool: first on the winch, then on the pulleys along the way, last on the yard.",5,1,2);
        s.rig(new BlockPos(5,1,2),r->{ r.offset=new BlockPos(-2,4,1); r.rigging.guides=new BlockPos[]{new BlockPos(-1,4,0)}; });
        s.wait(10);
        s.speak("Click the winch to take it. Hold W to take in canvas and S to set it. Shift lets go.",5,1,2);
        s.wait(30);
        s.run(yard,24,(r,k)->r.opening=60-2*k);
        s.wait(14);
        s.run(yard,24,(r,k)->r.opening=12+2*k);
        s.wait(20);
        s.speak("Space lays the canvas aback: the wind pushes on the wrong side, the ship stops and then goes astern. Space again fills it.",3,3,3);
        s.wait(20);
        s.run(yard,40,(r,k)->{ r.backing=true; r.aback=k*3/2; });
        s.wait(60);
        s.run(yard,40,(r,k)->{ r.backing=false; r.aback=60-k*3/2; });
        s.wait(10);
    }
    private static void along(Stage s) {
        s.open("fore_and_aft","Sails along the ship, and going astern",.76f);
        var hoop=new BlockPos(3,5,3);
        var stay=new BlockPos(3,1,0);
        s.fill(Stage.state("mast"),3,1,3,3,4,3);
        s.set(Stage.state("mast_hoop",BOW),3,5,3);
        s.wait(10);
        s.show(3,1,3,3,5,3,Direction.DOWN);
        s.say("Put a mast hoop where the head of the sail will be. Gaff, bermuda, lateen, junk and the like all hang from it.",3,5,3);
        s.hand(3,5,4,"cut_sail",50);
        s.speak("Click the hoop with the sail from the stern side. The boom then finds the wind by itself.",3,3,4);
        s.wait(20);
        s.rig(hoop,r->hang(r,ForeAft.GAFF.cut(),3,4,12));
        s.run(hoop,30,(r,k)->r.opening=2*k);
        s.run(hoop,24,(r,k)->r.angle=12+k);
        s.wait(50);
        s.speak("Click the mast to take command. W takes in and S sets the sail, A and D work the sheet.",3,2,3);
        s.wait(16);
        s.run(hoop,20,(r,k)->r.angle=36-k);
        s.run(hoop,20,(r,k)->r.opening=60-2*k);
        s.run(hoop,20,(r,k)->r.opening=20+2*k);
        s.wait(44);
        s.put(Stage.state("stay",BOW),3,1,0);
        s.speak("Jibs and staysails go on a stay, or on the bowsprit, with a mast in line behind it.",3,1,0);
        s.rig(stay,r->{ hang(r,ForeAft.JIB.cut(),2,4,14); r.rake=.6f; });
        s.run(stay,30,(r,k)->r.opening=2*k);
        s.wait(80);
        s.speak("Space lays the canvas aback. The ship stops and goes astern. S at the deck wheel or at a cleat gives the same order.",3,3,3);
        for(int i=1;i<=30;i++) {
            int k=i;
            for(var pos:new BlockPos[]{hoop,stay}) s.rig(pos,r->{ r.backing=true; r.aback=2*k; r.angle=Math.round((r.kind==Rig.STAY?14:16)-k*1.9f); });
            s.wait(1);
        }
        s.wait(100);
    }
    private static void studs(Stage s) {
        s.rigged("studding","Studding sails",.76f);
        s.wait(10);
        s.show(3,1,3,3,6,3,Direction.DOWN);
        s.show(1,5,3,5,5,3,Direction.DOWN);
        var yard=new BlockPos(3,5,3);
        s.rig(yard,r->{ r.hasSail=true; r.measured=true; r.width=4; r.opening=60; });
        s.wait(20);
        s.hand(3,5,2,"cut_sail",60);
        s.say("Cut a Studding Sail at the Sail Loft and click a yard that already carries a square sail. One gives the pair.",3,5,3);
        s.rig(yard,r->r.stud=2);
        s.speak("They run out by themselves with the wind behind the ship and the sail fully set. No line is needed.",1,4,3);
        s.wait(30);
        s.run(yard,30,(r,k)->{ r.running=true; r.studOpen=k; });
        s.wait(70);
        s.speak("When the wind comes from the side or the sail is taken in, they come in too.",3,3,3);
        s.run(yard,30,(r,k)->{ r.running=false; r.studOpen=30-k; });
        s.wait(70);
    }
    private static void spars(Stage s) {
        s.open("spar_support","The mast and what it carries",.72f);
        s.wait(10);
        s.put(Stage.state("mast_base"),3,1,3);
        s.say("Start with a mast base on the deck.",3,1,3);
        s.fill(Stage.state("mast"),3,2,3,3,5,3);
        for(int y=2;y<=5;y++) { s.show(3,y,3,3,y,3,Direction.DOWN); s.wait(5); }
        s.hand(3,4,3,"mast",50);
        s.say("Click the mast with another one in hand and it goes on top. Taller masts hold taller sails.",3,4,3);
        for(int x=1;x<=5;x++) if(x!=3) s.put(Stage.state("yard",BOW),x,5,3,x<3?Direction.EAST:Direction.WEST);
        s.put(Stage.state("yard",BOW),3,5,2,Direction.SOUTH);
        s.say("A yard holds a square sail. It goes through the mast or one block ahead of it.",4,5,3);
        s.put(Stage.state("mast_hoop",BOW),3,4,3);
        s.say("A mast hoop holds a sail that goes along the ship.",3,4,3);
        s.put(Stage.state("stay",BOW),3,1,0);
        s.say("A stay holds a jib or a staysail, up to 20 blocks ahead of a mast. A boom holds a square sail with no mast at all.",3,1,0);
        s.put(Stage.state("mast_band"),3,3,3);
        s.put(Stage.state("cleat"),0,1,3);
        s.put(Stage.state("cleat"),6,1,3);
        s.hand(6,2,3,"rigging_tool",60);
        s.say("Tie cleats on both sides to a mast band with the rigging tool. Each one helps the sails to stand a storm without tearing.",3,3,3);
        s.put(Stage.state("ratlines",Direction.EAST),4,1,3);
        s.put(Stage.state("ratlines",Direction.EAST),4,2,3);
        s.say("Ratlines are the way up.",4,2,3);
    }
    private static void sheets(Stage s) {
        s.rigged("sheets","Winches, cleats and lines",.8f);
        s.wait(10);
        s.show(3,1,3,3,6,3,Direction.DOWN);
        s.show(1,5,3,5,5,3,Direction.DOWN);
        var yard=new BlockPos(3,5,3);
        s.rig(yard,r->{ r.hasSail=true; r.measured=true; r.opening=60; });
        s.show(5,1,2,5,1,2,Direction.DOWN);
        s.show(4,5,2,4,5,2,Direction.DOWN);
        s.wait(8);
        s.hand(5,2,2,"rigging_tool",60);
        s.say("With string in the inventory, use the rigging tool on a winch, on up to six pulleys and then on the yard or the cloth.",5,1,2);
        s.rig(new BlockPos(5,1,2),r->{ r.offset=new BlockPos(-2,4,1); r.rigging.guides=new BlockPos[]{new BlockPos(-1,4,0)}; });
        s.speak("The winch sets and takes in the sail. A Create shaft behind it, or redstone, works it too.",5,1,2);
        s.wait(30);
        s.run(yard,20,(r,k)->r.opening=60-2*k);
        s.wait(20);
        s.run(yard,20,(r,k)->r.opening=20+2*k);
        s.wait(30);
        s.put(Stage.state("cleat",BOW),1,1,5);
        s.say("A cleat is tied the same way, and turns the sail. Click it to take it.",1,1,5);
        s.speak("A and D swing every yard of that mast. The green mark on the screen shows where the wind fills them best.",3,5,3);
        s.run(yard,30,(r,k)->r.angle=k);
        s.wait(10);
        s.run(yard,50,(r,k)->r.angle=30-k);
        s.wait(20);
        s.speak("S lays the canvas aback to stop and go astern. W fills it again.",3,3,3);
        s.run(yard,20,(r,k)->r.angle=k-20);
        s.run(yard,40,(r,k)->{ r.backing=true; r.aback=k*3/2; });
        s.wait(60);
        s.hand(1,2,5,"minecraft:string",60);
        s.say("String on the cleat changes the line from the yard to the corner of the sail, and back. Shears cut it.",1,1,5);
    }

    // Steering

    private static void rudder(Stage s) {
        var wheel=Stage.state("deck_wheel",Direction.SOUTH);
        var shaft=Stage.state("create:shaft").setValue(BlockStateProperties.AXIS,Direction.Axis.Y);
        var bearing=Stage.state("create:mechanical_bearing").setValue(BlockStateProperties.FACING,Direction.DOWN);
        var scene=s.scene;
        s.open("rudder","Steering with a Mechanical Bearing",.85f);
        var pivot=new BlockPos(3,4,3);
        scene.world().setBlock(pivot.above(2),wheel,false);
        scene.world().setBlock(pivot.above(),shaft,false);
        scene.world().setBlock(pivot,bearing,false);
        s.show(3,4,3,3,6,3,Direction.DOWN);
        s.say("At the stern, lead the shaft of the wheel down to a Mechanical Bearing that faces down.",3,5,3);
        s.say("On the bearing, choose Only Place near Initial Angle, so that the blade stays turned.",3,4,3);
        var blades=s.util.select().fromTo(3,1,3,3,3,3);
        scene.world().setBlocks(blades,Rig.RUDDER.block.get().defaultBlockState(),false);
        var rudder=scene.world().showIndependentSection(blades,Direction.UP);
        scene.world().configureCenterOfRotation(rudder,pivot.getCenter());
        s.say("Glue the rudder blades together under the bearing, in line with the ship. Only blades under water steer.",3,2,3);
        s.speak("Click the deck wheel and steer with A and D. One turn and a half gives 45 degrees of rudder.",3,6,3);
        scene.world().rotateSection(rudder,0,35,0,18);
        s.wait(36);
        scene.world().rotateSection(rudder,0,-70,0,36);
        s.wait(54);
        s.speak("Each full turn clicks. The bell says that the rudder is amidships.",3,6,3);
        scene.world().rotateSection(rudder,0,35,0,18);
        s.wait(100);
        s.say("From the deck wheel, S orders every sail aback, to go astern, and W fills them again.",3,6,3);
    }
    private static void course(Stage s) {
        s.open("course","Keeping a course",1.15f);
        s.fill(planks(),1,1,1,5,1,5);
        s.wait(6);
        s.show(1,1,1,5,1,5,Direction.DOWN);
        s.wait(8);
        s.put(Stage.state("deck_wheel",Direction.SOUTH),3,2,3);
        var card=s.put(Stage.state("binnacle",BOW),2,2,3);
        s.say("The binnacle carries the compass. The red point is north.",2,2,3);
        s.say("Within five blocks of a deck wheel it can also keep the course.",3,2,3);
        s.hand(2,3,3,null,60);
        s.scene.world().modifyBlock(card,b->b.setValue(Fittings.ON,true),false);
        s.rig(card,r->r.gauge=0);
        s.say("Click it and let go of the wheel: it steers by itself, and the gold mark shows the course. Wind and waves no longer turn the ship away.",2,2,3);
        s.say("Whoever takes the wheel is in charge again. On letting go, the new heading becomes the course.",3,2,3);
        s.say("Click the binnacle once more to free the wheel.",2,2,3);
    }
    private static void wind(Stage s) {
        s.open("seamanship","Wind and leeway",.8f);
        s.fill(planks(),2,2,1,4,2,5);
        for(int z=2;z<=4;z++) s.set(Stage.state("keel",BOW),3,1,z);
        s.wait(8);
        s.show(2,2,1,4,2,5,Direction.DOWN);
        s.wait(8);
        s.show(3,1,2,3,1,4,Direction.UP);
        s.say("Keels run in line with the bow under the hull. While they are in the water, the wind can't push the ship sideways.",3,1,3);
        s.fill(Stage.state("mast"),3,3,3,3,5,3);
        s.show(3,3,3,3,5,3,Direction.DOWN);
        s.put(Stage.state("wind_chicken"),3,6,3);
        s.say("On top of the mast, the beak of the wind chicken points where the wind goes.",3,6,3);
        s.hand(3,6,3,null,60);
        s.say("Click it to see how strong the wind is. In a storm, take in canvas before it tears.",3,6,3);
        s.put(Stage.state("helm",BOW),4,3,4);
        s.hand(4,4,4,"rigging_tool",60);
        s.say("The old helm does not turn the rudder. Use the rigging tool on it to read the damage, the load of the lines and the water in the hold.",4,3,4);
    }
    private static void sweeps(Stage s) {
        s.open("sweeps","Rowing without wind",.8f);
        for(int x=2;x<=4;x++) for(int z=1;z<=5;z++) s.set(planks(),x,1,z);
        s.show(2,1,1,4,1,5,Direction.DOWN);
        s.wait(10);
        var oars=new BlockPos[]{new BlockPos(2,2,2),new BlockPos(4,2,2),new BlockPos(2,2,4),new BlockPos(4,2,4)};
        for(var pos:oars) s.scene.world().setBlock(pos,Stage.state("sweep",pos.getX()<3?Direction.WEST:Direction.EAST),false);
        s.show(2,2,2,4,2,4,Direction.DOWN);
        s.say("Set sweeps on the rail, facing outward, up to four blocks above the water.",2,2,2);
        s.speak("Click one of them to row. W pulls ahead and S goes astern. Every sweep of the ship keeps your stroke.",4,2,2);
        for(var pos:oars) s.rig(pos,r->{ r.angle=Direction.NORTH.get2DDataValue(); r.stroke=1; });
        s.wait(125);
        s.speak("A and D turn the ship on the spot, to leave a harbour without wind.",2,2,4);
        for(var pos:oars) s.rig(pos,r->r.stroke=pos.getX()<3?1:-1);
        s.wait(105);
        for(var pos:oars) s.rig(pos,r->r.stroke=0);
        s.wait(10);
    }

    // The bow

    /** A stem of planks with a deck three blocks up. */
    private static void prow(Stage s) {
        var p=planks();
        s.fill(p,2,1,3,4,1,6);
        s.fill(p,1,2,3,5,3,6);
        s.fill(p,2,2,2,4,3,2);
        s.fill(p,3,1,1,3,3,2);
        s.show(1,1,1,5,3,6,Direction.DOWN);
    }
    private static void bow(Stage s) {
        s.open("bow_parts","The bow, piece by piece",.98f);
        s.wait(6);
        prow(s);
        s.wait(16);
        for(int y=1;y<=2;y++) { s.put(Stage.state("cutwater",BOW),3,y,0,Direction.SOUTH); s.wait(6); }
        s.say("Cutwater: the edge that parts the sea. Up to four, one above the other, take away almost a third of the drag, so the ship runs faster.",3,1,0);
        s.put(Stage.state("beakhead",BOW),2,3,1,Direction.SOUTH);
        s.put(Stage.state("beakhead",BOW),4,3,1,Direction.SOUTH);
        s.say("Beakhead: the grated platform ahead of the deck. You can walk on it, and from it all the sails of the bow are handled at once.",2,3,1);
        for(int z=2;z>=0;z--) { s.put(Stage.state("bowsprit",BOW).setValue(Fittings.ON,z==0),3,4,z,Direction.SOUTH); if(z<2) s.swap(Stage.state("bowsprit",BOW),3,4,z+1); s.wait(6); }
        s.say("Bowsprit: the spar that reaches out over the water. It carries the jib farther ahead, where it pulls and turns the ship best.",3,4,0);
        s.put(Stage.state("figurehead",BOW),3,3,0,Direction.SOUTH);
        s.say("Figurehead: the carved figure under the bowsprit. There are four, and each one helps the crew in its own way.",3,3,0);
        s.swap(Stage.state("hawsehole").setValue(BlockStateProperties.AXIS,Direction.Axis.X),2,2,2);
        s.say("Hawsehole: the ringed hole that lets the anchor cable out through the planking. The sea stays outside.",2,2,2);
        s.swap(Stage.state("ram",BOW),3,1,0);
        s.say("Ram: an iron beak at the waterline. Run into another ship with it and it opens her hull, and your own does not break.",3,1,0);
    }
    private static void headsails(Stage s) {
        s.open("headsails","Jibs on the bowsprit",.72f);
        s.wait(6);
        s.fill(planks(),2,1,2,4,1,6);
        s.show(2,1,2,4,1,6,Direction.DOWN);
        s.mast(3,2,5,6);
        for(int z=2;z>=0;z--) s.set(Stage.state("bowsprit",BOW).setValue(Fittings.ON,z==0),3,2,z);
        s.show(3,2,0,3,2,2,Direction.SOUTH);
        s.wait(8);
        s.hand(3,2,0,"cut_sail",50);
        s.speak("Click the tip of the bowsprit with a jib or a staysail. It needs a mast in line behind it, up to 20 blocks away.",3,2,0);
        var tack=new BlockPos(3,2,0);
        s.wait(20);
        s.rig(tack,r->{ hang(r,ForeAft.JIB.cut(),3,4,14); r.rake=1.25f; });
        s.run(tack,30,(r,k)->r.opening=2*k);
        s.wait(80);
        s.put(Stage.state("beakhead",BOW),2,1,1,Direction.SOUTH);
        s.hand(2,2,1,null,60);
        s.say("From a beakhead, one click takes command of every sail ahead of the masts. No need to walk out along the spar.",2,1,1);
        s.speak("W takes them in and S sets them, A and D work the sheets, and Space lays them aback to help the ship turn or go astern.",3,3,1);
        s.run(tack,20,(r,k)->r.opening=60-2*k);
        s.run(tack,20,(r,k)->r.opening=20+2*k);
        s.run(tack,24,(r,k)->r.angle=14+k);
        s.wait(70);
    }
    private static void figures(Stage s) {
        s.open("figureheads","Four figureheads",1.2f);
        s.wait(6);
        s.fill(Blocks.DARK_OAK_PLANKS.defaultBlockState(),0,1,3,6,3,3);
        s.show(0,1,3,6,3,3,Direction.DOWN);
        s.wait(8);
        s.put(Stage.state("figurehead",BOW),3,2,2,Direction.SOUTH);
        s.say("Hang one at the bow. Only one figure works for each ship.",3,2,2);
        s.hand(3,3,2,"rigging_tool",60);
        s.say("The rigging tool changes the figure.",3,2,2);
        s.scene.world().hideSection(s.util.select().position(3,2,2),Direction.NORTH);
        s.wait(16);
        for(int i=0;i<4;i++) s.put(Stage.state("figurehead",BOW).setValue(Fittings.STYLE,i),6-2*i,2,2,Direction.SOUTH);
        s.wait(10);
        s.say("Carranca: its scowl keeps three out of five sea monsters away from the ship.",6,2,2);
        s.say("Mermaid: luck for whoever fishes on board, and the song of the sirens does nothing to the crew.",4,2,2);
        s.say("Lion: in battle the crew takes less damage.",2,2,2);
        s.say("Serpent: whoever falls into the sea near the ship breathes under water.",0,2,2);
    }

    // Deck and hold

    private static void bilge(Stage s) {
        s.open("bilge","Water in the hold",1f);
        s.wait(6);
        var p=planks();
        s.fill(p,1,1,1,5,1,5);
        s.fill(p,1,2,5,5,3,5);
        s.fill(p,5,2,1,5,3,5);
        s.fill(p,4,3,3,4,3,4);
        s.show(1,1,1,5,3,5,Direction.DOWN);
        s.wait(8);
        for(int z=1;z<=4;z++) for(int x=1;x<=4;x++) s.set(Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL,x==1 || z==1?5:3),x,2,z);
        s.show(1,2,1,4,2,4,Direction.DOWN);
        s.wait(6);
        var pump=s.put(Stage.state("bilge_pump",Direction.EAST),4,4,3);
        s.say("Set the bilge pump on the deck with its spout over the side. It draws from the whole hold.",4,4,3);
        s.hand(4,5,3,null,60);
        s.rig(pump,r->r.stroke=1);
        s.speak("Click it and hold W or S. By hand it throws out two blocks and a half of water each second, much more than a bucket.",4,4,3);
        s.wait(50);
        for(int z=1;z<=4;z++) for(int x=1;x<=4;x++) s.set(x==1 || z==1?Blocks.AIR.defaultBlockState():Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL,6),x,2,z);
        s.wait(40);
        s.fill(Blocks.AIR.defaultBlockState(),1,2,1,4,2,4);
        s.wait(30);
        s.say("A Create shaft from below or from behind pumps without anybody, up to four times faster.",4,4,3);
        s.rig(pump,r->r.stroke=0);
        s.swap(Stage.state("scupper",Direction.EAST),5,3,2);
        s.say("A scupper goes in the bulwark, level with the deck. Rain and spray run out through it, and its flap keeps the sea out.",5,3,2);
        var bell=s.put(Stage.state("ship_bell",BOW),4,4,4);
        s.speak("The ship's bell strikes by itself while the hold takes water or a sea monster is near, and gives a redstone signal.",4,4,4);
        for(int i=0;i<4;i++) { int k=i; s.rig(bell,r->r.stroke=k%2==0?1:-1); s.wait(34); }
    }
    private static void watch(Stage s) {
        s.open("deck_watch","Lookout, bell and lanterns",.68f);
        s.wait(6);
        s.fill(planks(),1,1,1,5,1,5);
        s.show(1,1,1,5,1,5,Direction.DOWN);
        s.mast(3,2,3,5);
        s.fill(Stage.state("ratlines",Direction.EAST),4,2,3,4,5,3);
        s.show(4,2,3,4,5,3,Direction.WEST);
        s.wait(8);
        s.put(Stage.state("crows_nest"),3,6,3);
        s.say("The crow's nest goes on top of the mast. Climb and step into it.",3,6,3);
        s.hand(3,7,3,null,60);
        s.say("Click it to keep a lookout: ships, monsters and players around show up on the horizon, with name and distance.",3,6,3);
        s.say("W draws out the spyglass and S closes it. The arrows say whether something is coming or going away.",3,6,3);
        var bell=s.put(Stage.state("ship_bell",BOW),2,2,2);
        s.speak("Ring the ship's bell to warn everybody on board. While it sounds the alarm, a click keeps it quiet for a minute.",2,2,2);
        for(int i=0;i<4;i++) { int k=i; s.rig(bell,r->r.stroke=k%2==0?1:-1); s.wait(32); }
        s.put(Stage.state("ship_lantern",Direction.SOUTH),3,2,1);
        s.wait(6);
        s.scene.world().modifyBlock(new BlockPos(3,2,1),b->b.setValue(Fittings.ON,true),false);
        s.say("The ship's lantern lights itself at dusk and in thunder. Click it to put it out.",3,2,1);
        s.hand(3,3,1,"rigging_tool",60);
        s.scene.world().modifyBlock(new BlockPos(3,2,1),b->b.setValue(Fittings.STYLE,1),false);
        s.say("The rigging tool changes the glass: amber, red for port, green for starboard and white for the stern.",3,2,1);
    }
    private static void mooring(Stage s) {
        s.open("mooring","Tying up at the quay",1f);
        s.wait(6);
        s.sea(2,0,3,6);
        s.fill(Blocks.STONE_BRICKS.defaultBlockState(),0,1,0,1,2,6);
        s.show(0,1,0,1,2,6,Direction.DOWN);
        s.fill(planks(),4,1,0,6,2,6);
        s.show(4,1,0,6,2,6,Direction.DOWN);
        s.wait(10);
        var quay=s.put(Stage.state("bollard"),1,3,2);
        var ship=s.put(Stage.state("bollard"),4,3,4);
        s.say("One bollard ashore, one on the ship. It also works from ship to ship.",1,3,2);
        s.hand(4,4,4,"minecraft:lead",60);
        s.speak("Click one and then the other with a lead, up to 24 blocks apart. The rope holds the ship when the wind blows.",4,3,4);
        s.wait(40);
        s.rig(ship,r->{ r.moor=quay; r.slack=4.6f; });
        s.wait(100);
        s.speak("Click the bollard and hold W to haul the ship in, or S to give rope.",4,3,4);
        s.wait(20);
        s.run(ship,30,(r,k)->r.slack=4.6f-k*.034f);
        s.wait(70);
        s.hand(4,4,4,null,50);
        s.scene.overlay().showControls(new Vec3(4.5,4.5,4.5),Pointing.DOWN,50).rightClick().whileSneaking();
        s.say("Sneak and click to cast off. The lead comes back.",4,3,4);
        s.put(Stage.state("fender",Direction.WEST),3,2,2,Direction.EAST);
        s.put(Stage.state("fender",Direction.WEST),3,2,5,Direction.EAST);
        s.say("Hang fenders along the side. Within two blocks of one, a knock does a third of the harm to the hull.",3,2,2);
    }
    private static void davits(Stage s) {
        s.open("davits","The ship's boat",.95f);
        s.wait(6);
        s.sea(0,0,2,6);
        s.fill(planks(),3,1,0,6,3,6);
        s.show(3,1,0,6,3,6,Direction.DOWN);
        s.wait(10);
        var davit=s.put(Stage.state("davit",Direction.WEST),3,4,3);
        s.say("Set the davits on the rail, facing the water.",3,4,3);
        s.hand(3,5,3,"minecraft:oak_boat",60);
        s.wait(20);
        s.rig(davit,r->r.stowed=Items.OAK_BOAT.getDefaultInstance());
        s.say("Click them with a boat, with or without a chest. It travels hanging outside the rail.",2,4,3);
        s.speak("Click with an empty hand and you go down to the water in the boat, up to 18 blocks below.",2,2,3);
        s.wait(30);
        s.rig(davit,r->r.stowed=ItemStack.EMPTY);
        var boat=s.scene.world().createEntity(l->{ var b=new net.minecraft.world.entity.vehicle.Boat(net.minecraft.world.entity.EntityType.BOAT,l); b.setPos(1.5,1.9,3.5); b.setYRot(180); b.yRotO=180; return b; });
        s.wait(80);
        s.speak("Back alongside, click the davits again: the boat is hoisted and you are on deck.",3,4,3);
        s.wait(40);
        s.scene.world().modifyEntity(boat,net.minecraft.world.entity.Entity::discard);
        s.rig(davit,r->r.stowed=Items.OAK_BOAT.getDefaultInstance());
        s.wait(70);
    }
    private static void anchoring(Stage s) {
        s.open("anchoring","Anchor and cable",.72f);
        for(int x=1;x<=5;x++) for(int z=1;z<=5;z++) if(x!=3 || z!=3) { s.set(planks(),x,4,z); s.show(x,4,z,x,4,z,Direction.DOWN); }
        for(int y=1;y<=3;y++) { s.set(planks(),5,y,5); s.show(5,y,5,5,y,5,Direction.UP); }
        s.wait(12);
        s.put(Stage.state("anchor"),3,5,3);
        s.say("Set the capstan on the deck and leave room to walk around it. The cable goes down through the hole under it.",3,5,3);
        s.put(Stage.state("cable_guide"),3,4,3,Direction.UP);
        // Two rows of planks give way, or nobody sees what is inside the deck.
        s.scene.world().hideSection(s.util.select().fromTo(1,4,1,5,4,2),Direction.NORTH);
        s.wait(12);
        s.say("Cable guides lead the cable. An elbow turns it, and a hawsehole takes it out through the side of the hull. Their openings must meet.",3,4,3);
        s.put(Stage.state("anchor_head_small"),3,1,3,Direction.UP);
        s.hand(3,2,3,"steel_rope",60);
        s.scene.overlay().showBigLine(net.createmod.ponder.api.PonderPalette.WHITE,new Vec3(3.5,4,3.5),new Vec3(3.5,1.9,3.5),330);
        s.say("Join the capstan and the anchor with steel rope, clicking one and then the other. The whole way may be 48 blocks long.",3,1,3);
        s.say("Pick the anchor for the size of the ship: small up to 600 blocks, medium up to 2,500, large up to 6,000. On a ship that is too big it drags.",3,1,3);
        s.hand(3,6,3,null,60);
        s.say("Click the capstan with an empty hand to drop the anchor. Click again and hold W to walk it up. Shift lets go of the bar.",3,5,3);
    }

    // Hull

    private static void hull(Stage s) {
        s.open("hull_design","A hull that floats well",.95f);
        s.wait(8);
        s.fill(planks(),2,1,1,4,1,5);
        s.show(2,1,1,4,1,5,Direction.DOWN);
        for(int z=1;z<=5;z++) { s.set(Stage.state("bilge",Direction.EAST),1,1,z); s.set(Stage.state("bilge",Direction.WEST),5,1,z); }
        s.show(1,1,1,1,1,5,Direction.EAST);
        s.show(5,1,1,5,1,5,Direction.WEST);
        s.say("Close the bottom first. A bilge corner rounds the edge: the ship drags less water, and floats a little deeper.",1,1,3);
        for(int y=2;y<=3;y++) for(int z=1;z<=5;z++) s.set(Stage.state("hull_panel",Direction.EAST),5,y,z);
        for(int y=2;y<=3;y++) for(int x=1;x<=5;x++) s.set(Stage.state("hull_panel",Direction.SOUTH),x,y,5);
        s.show(1,2,5,5,3,5,Direction.DOWN);
        s.show(5,2,1,5,3,4,Direction.DOWN);
        s.say("Raise the sides without a gap. Hull panels are thin and light. The sea comes in over the lowest point of the rim.",5,3,3);
        for(int x=1;x<=4;x++) s.set(Stage.state("bulkhead",Direction.SOUTH),x,2,3);
        s.show(1,2,3,4,2,3,Direction.DOWN);
        s.say("A bulkhead divides the hold, so that one leak floods only one side of it.",2,2,3);
        s.put(Blocks.BARREL.defaultBlockState(),3,2,2);
        s.put(Blocks.BARREL.defaultBlockState(),3,2,4);
        s.say("Cargo and guns weigh. Keep the weight low and in the middle, or the ship leans.",3,2,2);
        s.hand(5,4,2,"hull_gauge",60);
        s.say("Once the ship is assembled, use the draft gauge on the hull. Keep at least one block between the water and the rim, with the cargo on board.",5,3,2);
    }
    private static void lava(Stage s) {
        s.open("lava_drive","Sailing on lava",1f);
        s.wait(8);
        s.fill(Stage.state("obsidian_plate"),1,1,4,5,3,4);
        s.fill(Stage.state("obsidian_plate"),1,1,5,5,1,6);
        s.fill(Stage.state("obsidian_plate"),1,2,5,1,3,6);
        s.show(1,1,4,5,3,6,Direction.DOWN);
        s.say("Everything that touches the lava has to be obsidian: hollow plates, bilge corners and the shaft seal.",2,2,4);
        s.swap(Stage.state("obsidian_seal").setValue(BlockStateProperties.FACING,Direction.NORTH),3,2,4);
        s.put(Stage.state("create:shaft").setValue(BlockStateProperties.AXIS,Direction.Axis.Z),3,2,5);
        s.say("The seal lets a level shaft through the stern without a drop getting in.",3,2,4);
        s.put(Stage.state("obsidian_propeller").setValue(BlockStateProperties.FACING,Direction.NORTH),3,2,3,Direction.SOUTH);
        s.say("The propeller goes outside, on the seal. Turn the shaft inside to go ahead, and the other way round to go astern.",3,2,3);
        s.say("A leak that lava comes through takes a thermal patch. Wooden repair planks burn.",4,2,4);
    }
    private static void repairs(Stage s) {
        s.open("damage_control","Leaks and repairs",.9f);
        s.wait(8);
        s.fill(planks(),1,1,1,5,1,5);
        s.fill(planks(),5,2,1,5,3,5);
        s.fill(planks(),1,2,5,5,3,5);
        s.show(1,1,1,5,3,5,Direction.DOWN);
        s.wait(8);
        s.hand(5,2,2,"repair_plank",60);
        s.say("Close a hole in the hull first, with repair planks, from the inside or from the outside.",5,2,2);
        s.fill(Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL,4),2,2,2,4,2,4);
        s.show(2,2,2,4,2,4,Direction.DOWN);
        s.hand(3,3,3,"wooden_bucket",60);
        s.say("Then get the water out: a wooden bucket scoops it up, and a bilge pump does it much faster. Empty the bucket over the side.",3,2,3);
        s.fill(Blocks.AIR.defaultBlockState(),2,2,2,4,2,4);
        s.mast(3,2,3,6);
        s.put(Stage.state("mast_hoop",BOW),3,6,3);
        s.hand(3,6,3,"sail_patch",60);
        s.say("A sail patch mends sails, winches and the other parts of the rigging, one level of damage each.",3,6,3);
        s.put(Stage.state("yard",BOW),3,5,2,Direction.SOUTH);
        s.hand(3,5,2,"ship_repair_kit",60);
        s.say("Five minutes after the last hit, a repair kit on a yard puts back the planks, logs and iron that cannons took, 15 at a time. Carry the same blocks with you.",3,5,2);
        s.say("The time to rebuild runs out five minutes later. Each repair extender gives five minutes more.",3,5,2);
    }
}
