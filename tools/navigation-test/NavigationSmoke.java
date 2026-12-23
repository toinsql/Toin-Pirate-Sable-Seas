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
    @GameTest(templateNamespace="minecraft",template="igloo/top")
    public static void regionalCommands(GameTestHelper test) {
        var level=test.getLevel();
        var pos=test.absolutePos(new BlockPos(3,2,3)).atY(level.getSeaLevel());
        var server=level.getServer();
        var src=server.createCommandSourceStack().withLevel(level).withPosition(pos.getCenter());
        var global=com.toin.piratesableseas.ocean.GerstnerOcean.getConfig();
        var cmds=server.getCommands();
        try {
            cmds.performPrefixedCommand(src,"sableseas wave windspeed 17");
            cmds.performPrefixedCommand(src,"sableseas wave height 1.25");
            var region=com.toin.piratesableseas.ocean.RegionalSea.config(pos.getX(),pos.getZ());
            test.assertTrue(region.windSpeed()==17 && region.heightScale()==1.25,"Biome profile missing");
            test.assertTrue(com.toin.piratesableseas.ocean.GerstnerOcean.getConfig()==global,"Global modified");
            cmds.performPrefixedCommand(src,"sableseas event clear rough");
            var active=com.toin.piratesableseas.ocean.RegionalSea.config(pos.getX(),pos.getZ());
            if(!level.isRaining()) test.assertTrue(active.windSpeed()==com.toin.piratesableseas.ocean.OceanConfig.Preset.ROUGH.windSpeed,"Event missing");
        } finally {
            cmds.performPrefixedCommand(src,"sableseas event clear reset");
            cmds.performPrefixedCommand(src,"sableseas reset");
        }
        test.assertTrue(com.toin.piratesableseas.ocean.RegionalSea.config(pos.getX(),pos.getZ())==global,"Reset failed");
        test.succeed();
    }

    @GameTest(templateNamespace="minecraft",template="igloo/top")
    public static void rudderExtensions(GameTestHelper test) {
        var level=test.getLevel();
        var player=new net.neoforged.neoforge.common.util.FakePlayer(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"Builder"));
        var local=new BlockPos(3,2,3);
        var pos=test.absolutePos(local);
        var block=(RigBlock)Rig.RUDDER.block.get();
        var helper=new RigPlacement(block);
        for(var face:net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var state=block.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,face);
            for(var dir:java.util.List.of(face,face.getOpposite(),net.minecraft.core.Direction.UP,net.minecraft.core.Direction.DOWN)) {
                level.setBlockAndUpdate(pos,state);
                level.setBlockAndUpdate(pos.relative(dir),state);
                level.setBlockAndUpdate(pos.relative(dir,2),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                var hit=new net.minecraft.world.phys.BlockHitResult(pos.getCenter().relative(dir,.5),dir,pos,false);
                var result=helper.getOffset(player,level,state,pos,hit);
                test.assertTrue(result.isSuccessful() && pos.relative(dir,2).equals(result.getBlockPos()),"Failed extension "+dir);
            }
        }
        test.succeed();
    }

    @GameTest(templateNamespace="minecraft",template="igloo/top")
    public static void pilotAndRig(GameTestHelper test) {
        var player=new net.neoforged.neoforge.common.util.FakePlayer(test.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"Helmsman"));
        var level=test.getLevel();
        var wheel=new BlockPos(3,1,1);
        for(int z=0;z<=5;z++) {
            test.setBlock(3,0,z,net.minecraft.world.level.block.Blocks.OAK_PLANKS);
            for(int y=1;y<=4;y++) test.setBlock(3,y,z,net.minecraft.world.level.block.Blocks.AIR);
        }
        test.setBlock(3,4,5,Rig.YARD.block.get());
        test.setBlock(5,4,5,net.minecraft.world.level.block.Blocks.AIR);
        test.setBlock(wheel,Rig.WHEEL.get().defaultBlockState().setValue(DeckWheel.FACING,net.minecraft.core.Direction.SOUTH));
        DeckWheel.Drive drive=test.getBlockEntity(wheel);
        var station=net.minecraft.world.phys.Vec3.atBottomCenterOf(test.absolutePos(wheel)).add(0,0,1.12);
        player.setPos(station.add(0,0,1.2));
        player.setNoGravity(true);
        test.useBlock(wheel,player);
        for(int tick=2;tick<=68;tick+=2) {
            int command=tick<=50?1:tick<60?0:-1;
            test.runAtTickTime(tick,()->drive.input(player,command));
        }
        test.runAtTickTime(14,()->{
            test.assertTrue(player.position().distanceTo(station)<.1,"Pilot did not approach the wheel");
            player.setYRot(57);
        });
        test.runAtTickTime(58,()->{
            test.assertTrue(drive.held && Rig.WHEEL.get().getAnalogOutputSignalFrom(drive.getBlockState(),level,
                    drive.getBlockPos(),net.minecraft.core.Direction.SOUTH)==15,"Missing analog pilot output");
            test.assertTrue(player.getYRot()==57,"View locked at helm");
            test.assertTrue(drive.targetAngleToUpdate>=30 && drive.targetAngleToUpdate<=34,"Starboard input failed: "+drive.targetAngleToUpdate);
        });
        test.runAtTickTime(70,()->{
            test.assertTrue(drive.targetAngleToUpdate<30,"Port input failed");
            drive.input(player,2);
            test.assertTrue(!drive.held,"Pilot signal stayed active");
            RigEntity yard=test.getBlockEntity(new BlockPos(3,4,5));
            yard.opening=yard.target=60;
            yard.hasSail=true;
            player.setYRot(0);
            player.setXRot(0);
            test.assertTrue(Navigation.pickCloth(player,4.5)==yard,"Cloth was not selectable from "
                    +player.getEyePosition()+" toward "+player.getViewVector(1)+" at "+yard.getBlockPos());
            test.assertTrue(Navigation.pickCloth(player,1)==null,"Selected cloth beyond reach");
            var drum=new BlockPos(1,1,3);
            var cleat=new BlockPos(5,1,3);
            var tip=new BlockPos(4,4,5);
            test.setBlock(drum,Rig.SAIL_WINCH.block.get());
            test.setBlock(cleat,Rig.CLEAT.block.get());
            test.setBlock(tip,Rig.YARD.block.get());
            RigEntity winch=test.getBlockEntity(drum),arm=test.getBlockEntity(cleat),extension=test.getBlockEntity(tip);
            var tool=Rig.TOOL.get().getDefaultInstance();
            player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STRING,2));
            SheetTool.select(winch,player,tool);
            test.assertTrue(SheetTool.cloth(player,tool,4.5) && SheetTool.endpoint(winch)==yard,"Cloth link failed");
            SheetTool.select(arm,player,tool);
            var hit=net.minecraft.world.phys.BlockHitResult.miss(extension.getBlockPos().getCenter(),
                    net.minecraft.core.Direction.UP,extension.getBlockPos());
            extension.interact(player,tool,hit);
            test.assertTrue(SheetTool.endpoint(arm)==yard,"Extension link failed");
            var placement=new RigPlacement(Rig.YARD.block.get());
            test.assertTrue(placement.getOffset(player,level,extension.getBlockState(),extension.getBlockPos(),hit)
                    .isSuccessful(),"No yard placement preview");
            player.setShiftKeyDown(false);
            SheetTool.operate(arm,player);
            test.assertTrue(yard.trimTarget==15,"Normal trim");
        });
        test.runAtTickTime(71,()->{
            RigEntity yard=test.getBlockEntity(new BlockPos(3,4,5));
            player.setShiftKeyDown(true);
            SheetTool.operate(test.getBlockEntity(new BlockPos(5,1,3)),player);
            test.assertTrue(yard.trimTarget==0,"Reverse trim");
        });
        test.runAtTickTime(72,()->{
            RigEntity yard=test.getBlockEntity(new BlockPos(3,4,5));
            player.setShiftKeyDown(false);
            SheetTool.operate(test.getBlockEntity(new BlockPos(1,1,3)),player);
            test.assertTrue(yard.target==40 && yard.trimTarget==0,"Reef changed angle");
        });
        test.runAtTickTime(73,()->{
            RigEntity yard=test.getBlockEntity(new BlockPos(3,4,5));
            player.setShiftKeyDown(true);
            SheetTool.operate(test.getBlockEntity(new BlockPos(1,1,3)),player);
            test.assertTrue(yard.target==60 && yard.trimTarget==0,"Unreef changed angle");
            player.discard();
            test.succeed();
        });
    }

    @GameTest(templateNamespace="minecraft",template="igloo/top")
    public static void ropeTransmission(GameTestHelper test) {
        var blocks=net.minecraft.core.registries.BuiltInRegistries.BLOCK;
        var pos=new BlockPos(3,4,1);
        var end=pos.below(2).south(4);
        var winch=(dev.simulated_team.simulated.content.blocks.rope.rope_winch.RopeWinchBlock)
                blocks.get(net.minecraft.resources.ResourceLocation.parse("simulated:rope_winch"));
        var connector=blocks.get(net.minecraft.resources.ResourceLocation.parse("simulated:rope_connector"));
        var shaft=blocks.get(net.minecraft.resources.ResourceLocation.parse("create:shaft")).defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS,net.minecraft.core.Direction.Axis.Y);
        for(int i=1;i<4;i++) test.setBlock(pos.below(2).south(i),net.minecraft.world.level.block.Blocks.AIR);
        var state=winch.getStateDefinition().getPossibleStates().stream().filter(s->
                winch.getRotationAxis(s)==net.minecraft.core.Direction.Axis.Y &&
                s.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING)==net.minecraft.core.Direction.SOUTH)
                .findFirst().orElseThrow();
        test.setBlock(end,connector.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING,
                net.minecraft.core.Direction.NORTH));
        test.setBlock(pos.below(2),state);
        test.setBlock(pos.below(),shaft);
        test.setBlock(pos,Rig.WHEEL.get());
        DeckWheel.Drive drive=test.getBlockEntity(pos);
        dev.simulated_team.simulated.content.blocks.rope.rope_winch.RopeWinchBlockEntity drum=test.getBlockEntity(pos.below(2));
        dev.simulated_team.simulated.content.blocks.rope.rope_connector.RopeConnectorBlockEntity anchor=test.getBlockEntity(end);
        test.runAtTickTime(6,()->{
            test.assertTrue(drum.getRopeHolder().createRope(anchor.getRopeHolder(),true),"Could not connect physical cable");
            drive.targetAngleToUpdate=135;
        });
        test.runAtTickTime(15,()->{
            test.assertTrue(drum.getRopeHolder().isAttached() && anchor.getRopeHolder().isAttached(),"Rope detached");
            test.assertTrue(drum.getMovementSpeed()!=0,"Wheel did not turn the rope winch");
            test.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.AIR);
        });
        test.runAtTickTime(22,()->{
            test.assertTrue(drum.getMovementSpeed()==0 && drive.getGeneratedSpeed()!=0,"Winch driven across a gap");
            test.succeed();
        });
    }

    @GameTest(templateNamespace="minecraft",template="igloo/top",timeoutTicks=210)
    public static void steeringTransmission(GameTestHelper test) {
        var level=test.getLevel();
        var pos=new BlockPos(3,4,3);
        var hub=pos.below(2);
        var blocks=net.minecraft.core.registries.BuiltInRegistries.BLOCK;
        var shaft=blocks.get(net.minecraft.resources.ResourceLocation.parse("create:shaft")).defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS,net.minecraft.core.Direction.Axis.Y);
        var bearing=blocks.get(net.minecraft.resources.ResourceLocation.parse("create:mechanical_bearing")).defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING,net.minecraft.core.Direction.DOWN);
        test.setBlock(hub.below(),Rig.RUDDER.block.get());
        test.setBlock(hub,bearing);
        test.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.AIR);
        test.setBlock(pos,Rig.WHEEL.get());
        DeckWheel.Drive drive=test.getBlockEntity(pos);
        com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity mount=test.getBlockEntity(hub);
        mount.getBehaviour(com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour.TYPE)
                .setValue(com.simibubi.create.content.contraptions.IControlContraption.RotationMode.ROTATE_PLACE_RETURNED.ordinal());
        test.assertTrue(Rig.WHEEL.get().hasShaftTowards(level,drive.getBlockPos(),drive.getBlockState(),
                net.minecraft.core.Direction.DOWN),"Missing output shaft");
        drive.targetAngleToUpdate=22.5f;
        test.runAtTickTime(36,()->{
            test.assertTrue(drive.getAngle()>22 && !mount.isRunning() && mount.getSpeed()==0,"Disconnected input moved the bearing");
            drive.targetAngleToUpdate=0;
        });
        test.runAtTickTime(75,()->test.setBlock(pos.below(),shaft));
        test.runAtTickTime(83,()->drive.targetAngleToUpdate=180);
        test.runAtTickTime(149,()->{
            test.assertTrue(mount.getMovedContraption()!=null,"No rudder on connected bearing");
            float angle=net.minecraft.util.Mth.wrapDegrees(mount.getMovedContraption().getAngle(1));
            test.assertTrue(Math.abs(Math.abs(angle)-45)<1,"Wrong rudder travel "+angle);
            test.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.AIR);
            test.runAfterDelay(5,()->drive.targetAngleToUpdate=22.5f);
            test.runAfterDelay(31,()->{
                test.assertTrue(mount.getSpeed()==0 && mount.getMovedContraption()!=null &&
                        Math.abs(net.minecraft.util.Mth.wrapDegrees(mount.getMovedContraption().getAngle(1)-angle))<1,
                        "Disconnected rudder followed wheel");
                test.succeed();
            });
        });
    }

    @GameTest(templateNamespace="minecraft",template="igloo/top")
    public static void wheelAndPanel(GameTestHelper test) {
        var pos=new BlockPos(2,2,2);
        test.setBlock(pos,Rig.WHEEL.get());
        DeckWheel.Drive drive=test.getBlockEntity(pos);
        test.assertTrue(drive.angleInput.getValue()==45,"Incorrect wheel travel");
        var panel=net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("create:copycat_panel"));
        test.setBlock(4,2,2,panel);
        var point=test.absolutePos(new BlockPos(4,2,2));
        var bounds=com.toin.piratesableseas.hull.HullInteriorManager.blockShape(test.getLevel().getBlockState(point),test.getLevel(),point).bounds();
        test.assertTrue(Math.min(bounds.getXsize(),Math.min(bounds.getYsize(),bounds.getZsize()))<=.25,"Copycat panel is too thick");
        drive.targetAngleToUpdate=180;
        test.runAfterDelay(66,()->{
            test.assertTrue(Math.abs(drive.getAngle()-45)<.5,"Wheel did not reach lock "+drive.getAngle());
            test.succeed();
        });
    }

    @GameTest(templateNamespace="minecraft",template="igloo/top")
    public static void rotatedRig(GameTestHelper test) {
        var pos=new BlockPos(2,2,2);
        test.setBlock(pos,Rig.SAIL_WINCH.block.get());
        RigEntity drum=test.getBlockEntity(pos);
        drum.offset=new BlockPos(3,4,-2);
        drum.rigging.guides=new BlockPos[]{new BlockPos(1,3,0)};
        drum.drumId=java.util.UUID.randomUUID();
        var lookup=test.getLevel().registryAccess();
        var snapshot=drum.saveWithoutMetadata(lookup);
        for(var rotation:net.minecraft.world.level.block.Rotation.values()) {
            var restored=new RigEntity(drum.getBlockPos(),drum.getBlockState().rotate(rotation));
            restored.loadCustomOnly(snapshot,lookup);
            test.assertTrue(drum.drumId.equals(restored.drumId),"Lost drum ID");
            test.assertTrue(drum.offset.rotate(rotation).equals(restored.offset),"Lost yard on rotation");
            test.assertTrue(drum.rigging.guides[0].rotate(rotation).equals(restored.rigging.guides[0]),"Lost pulley");
        }
        test.succeed();
    }

    @GameTest(templateNamespace="minecraft",template="igloo/top")
    public static void mountingSide(GameTestHelper test) {
        var pos=new BlockPos(2,2,2);
        test.setBlock(pos,Rig.BOOM.block.get());
        RigEntity boom=test.getBlockEntity(pos);
        var level=test.getLevel();
        var player=net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        var block=boom.getBlockPos();
        var side=boom.supportFacing().getOpposite();
        var hit=new net.minecraft.world.phys.BlockHitResult(block.getCenter(),side,block,false);
        boom.interact(player,Rig.SAIL.get().getDefaultInstance(),hit);
        boom.cut=4;
        boom.profile=new byte[]{10,15,9,16};
        test.assertTrue(boom.hasSail && boom.facing()==side,"Ignored installation side");
        var snapshot=boom.saveWithoutMetadata(level.registryAccess());
        var restored=new RigEntity(block,boom.getBlockState());
        restored.loadCustomOnly(snapshot,level.registryAccess());
        test.assertTrue(java.util.Arrays.equals(boom.profile,restored.profile),"Lost corners on save");
        test.assertTrue(restored.facing()==side && restored.hungAt==boom.hungAt,"Lost side on save");
        test.assertTrue(RigEntity.installationSide(side,net.minecraft.core.Direction.UP,-1)==side.getOpposite(),
                "Top placement ignored player's side");
        test.assertTrue(RigEntity.installationSide(side,net.minecraft.core.Direction.DOWN,1)==side,
                "Bottom placement ignored player's side");
        test.succeed();
    }

    @GameTest(templateNamespace="minecraft",template="igloo/top",timeoutTicks=620)
    public static void brig(GameTestHelper test) {
        var level=test.getLevel();
        var base=new BlockPos(88,65,8);
        for(int x=2;x<=7;x++) for(int z=-6;z<=2;z++) level.setChunkForced(x,z,true);
        // Isolated test basin. Keep the vessel near the physics origin.
        for(var p:BlockPos.betweenClosed(base.offset(-52,-10,-96),base.offset(28,15,18))) {
            if(p.getY()<63) level.setBlock(p,net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(),2);
            else if(!level.isEmptyBlock(p)) level.setBlock(p,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),2);
        }
        var trial=new SeaTrial(level,base,true);
        test.assertTrue(trial.lines.size()==26 && trial.sails.size()==4,"Incomplete rig");
        // Run the straight leg with the two sails on the main mast, then deploy the foremast for manoeuvres.
        for (var sail:trial.sails) if (sail.getBlockPos().getZ()<trial.deck.getZ()) {
            sail.opening=sail.target=0;
            sail.sync();
        }
        double[] start = new double[1];
        for(int t=1;t<=480;t++) {
            int tick=t;
            test.runAfterDelay(t,()->{
                trial.step(tick);
                test.assertTrue(trial.lost==0 && Double.isFinite(trial.peak),"Broken rig at "+tick);
                if (tick==40) start[0]=trial.vessel.logicalPose().position().z();
                if (tick==80) {
                    test.assertTrue(trial.sails.stream().filter(s->s.area()>0).count()==2,"Expected two open sails");
                    double speed=(start[0]-trial.vessel.logicalPose().position().z())/2;
                    double area=trial.sails.stream().mapToDouble(s->s.area()*s.exposure).sum();
                    double mass=getSubLevelMass(level,trial.deck.below());
                    System.out.println("M19 "+Navigation.report(level,trial.at(-2,0,7)));
                    System.out.println("TWO SAILS speed="+speed+" mass="+mass+" effectiveArea="+area
                            +" initialAcceleration="+SailingMath.acceleration(mass,area,0,1));
                    for (var sail:trial.sails) { sail.target=60; sail.sync(); }
                }
                if(tick==60) test.assertTrue(SeaTrial.rudder(level,trial.deck)==0 && trial.at(0,-4,11).angle==0,"Remote rudder input");
                if(tick==130 || tick==310) {
                    int blade=SeaTrial.rudder(level,trial.deck);
                    test.assertTrue(Math.abs(blade-(tick==130?-35:40))<=2,"Wrong steering reduction "+blade);
                    var yard=trial.at(0,5,-6);
                    var pulley=trial.at(4,5,-6);
                    test.assertTrue(pulley.guidePivot()==yard && yard.angle==(tick==130?25:-30),"Lost moving pulley");
                    test.assertTrue((yard.portSheet>yard.starboardSheet)==(tick==310)
                            && Math.abs(yard.portSheet-yard.starboardSheet)>.4,"Sheet trim not reversed");
                    test.assertTrue(yard.portLead!=0 && yard.starboardLead!=0,"Lost lead directions");
                }
                if(tick!=480) return;
                for(int x=2;x<=7;x++) for(int z=-6;z<=2;z++) level.setChunkForced(x,z,false);
                test.assertTrue(trial.distance>50 && trial.vessel.logicalPose().position().z()<trial.initialZ-40 && trial.roll<25,"No stable passage");
                test.assertTrue(Math.abs(SeaTrial.rudder(level,trial.deck))<=1,"Rudder failed to centre");
                test.assertTrue(trial.firstTurn < -5 && trial.secondTurn > 5,"No change of tack");
                var helm=trial.at(-2,0,7);
                test.assertTrue(Navigation.report(level,helm).contains("cabos 26"),"Incomplete helm report");
                NavalCombat.strike(level,trial.at(0,5,-6).getBlockPos(),false);
                test.assertTrue(Navigation.report(level,helm).contains("Combate"),"Missing combat timer");
                test.assertTrue(trial.minOpening==15 && trial.at(0,5,-6).opening==60,"Failed reef");
                test.succeed();
            });
        }
    }

    @GameTest(templateNamespace="minecraft",template="igloo/top")
    public static void runningLines(GameTestHelper test) {
        for(int x=1;x<=5;x++) for(int y=0;y<4;y++)
            test.setBlock(x,y,3,net.minecraft.world.level.block.Blocks.AIR);
        for(int y=0;y<=4;y++) test.setBlock(3,y,4,(y==0?Rig.MAST_BASE:Rig.MAST).block.get());
        for(int x=1;x<=5;x++) test.setBlock(x,4,3,Rig.YARD.block.get());
        RigEntity yard=test.getBlockEntity(new BlockPos(3,4,3));
        var layout=RigLayout.inspect(yard);
        test.assertTrue(layout.capacity()==5 && layout.height()==5 && layout.clearance()==4,
                "Wrong mast or yard dimensions: "+layout);
        test.setBlock(3,2,3,net.minecraft.world.level.block.Blocks.OAK_PLANKS);
        test.assertTrue(RigLayout.inspect(yard).clearance()==1,"Missed obstruction");
        test.setBlock(3,2,3,net.minecraft.world.level.block.Blocks.AIR);
        test.setBlock(5,4,3,net.minecraft.world.level.block.Blocks.AIR);
        test.assertTrue(RigLayout.inspect(yard).capacity()==3,"Missing arm still supports cloth");
        test.setBlock(5,4,3,Rig.YARD.block.get());
        test.setBlock(1,2,3,net.minecraft.world.level.block.Blocks.OAK_PLANKS);
        test.assertTrue(!RigLayout.fits(yard,5,4,0,yard.profile),"Missed obstruction at edge");
        test.setBlock(1,2,3,net.minecraft.world.level.block.Blocks.AIR);
        test.assertTrue(RigLayout.fits(yard,5,4,0,yard.profile),"Clear span rejected");
        yard.measured=yard.hasSail=true;
        RigEntity tip=test.getBlockEntity(new BlockPos(5,4,3));
        test.assertTrue(RigLayout.pivot(tip)==yard,"Extension did not resolve to loaded pivot");
        yard.art=new byte[SailArt.BYTES];
        yard.reverse=new byte[SailArt.BYTES];
        yard.art[0]=12;
        yard.reverse[0]=83;
        var snapshot=yard.getUpdateTag(test.getLevel().registryAccess());
        yard.getUpdatePacket();
        var motion=yard.getUpdatePacket().getTag();
        test.assertTrue(!motion.contains("Reverse") && !motion.contains("Art"),"Resent both textures");
        var copy=new RigEntity(yard.getBlockPos(),yard.getBlockState());
        copy.loadCustomOnly(snapshot,test.getLevel().registryAccess());
        copy.loadCustomOnly(motion,test.getLevel().registryAccess());
        test.assertTrue(copy.art[0]==12 && copy.reverse[0]==83,"Lost paint on motion");
        yard.opening=10;
        yard.target=60;
        BlockPos drum=new BlockPos(1,1,4), pulley=new BlockPos(2,3,4);
        test.setBlock(drum,Rig.SAIL_WINCH.block.get());
        test.setBlock(pulley,Rig.PULLEY.block.get());
        RigEntity w=test.getBlockEntity(drum);
        w.offset=yard.getBlockPos().subtract(w.getBlockPos());
        w.rigging.guides=new BlockPos[]{test.absolutePos(pulley).subtract(w.getBlockPos())};
        test.assertTrue(SheetTool.endpoint(w)==yard,"No link through pulley");
        w.rigging.tick(w);
        var reg=test.getLevel().registryAccess();
        var saved=w.saveWithoutMetadata(reg);
        w.offset=null;
        w.rigging.guides=RunningRigging.DIRECT;
        w.loadCustomOnly(saved,reg);
        test.assertTrue(w.rigging.guides.length==1 && w.rigging.line.paid>4 && SheetTool.endpoint(w)==yard,
                "Lost cable or route after load");
        test.setBlock(pulley,net.minecraft.world.level.block.Blocks.AIR);
        test.runAfterDelay(4,()->{
            test.assertTrue(w.offset==null,"Lost pulley did not disconnect the drum");
            test.assertTrue(yard.opening==yard.target && yard.opening>=10 && yard.opening<=12,"Drum kept turning after break");
            test.succeed();
        });
    }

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
            var bracket=yardPos.below().north();
            level.setBlockAndUpdate(bracket,Rig.YARD.block.get().defaultBlockState());
            var fore=(RigEntity)level.getBlockEntity(bracket);
            fore.hasSail=true;
            fore.opening=fore.target=60;
            NavalCombat.mastFailure(level,yardPos.below());
            test.assertTrue(fore.area()==0 && fore.target==0,"Yard in front survived mast loss");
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
