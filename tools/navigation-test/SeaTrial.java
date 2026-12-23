package com.toin.piratesableseas.navigation;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import java.util.*;
import static com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.*;

final class SeaTrial {
    final BlockPos origin;
    final ServerLevel level;
    dev.ryanhcode.sable.sublevel.SubLevel vessel;
    BlockPos deck;
    final List<RigEntity> lines=new ArrayList<>(), sails=new ArrayList<>();
    double firstTurn,secondTurn,distance,heading,peak,roll,firstYaw,initialX,initialZ,minYaw=0,maxYaw=0;
    int lost, minOpening=60;
    double bowDown;
    SeaTrial(ServerLevel l,BlockPos origin,boolean assemble) {
        this.origin=origin;
        level=l;
        var panel=net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                net.minecraft.resources.ResourceLocation.parse("create:copycat_panel"));
        boolean panels=Boolean.getBoolean("sableseas.panelView");
        if(panels && panel==Blocks.AIR) throw new AssertionError("Missing Copycat Panel");
        for(int z=-10;z<=10;z++) {
            int half=Math.min(4,11-Math.abs(z));
            for(int x=-half;x<=half;x++) {
                int edge=Math.abs(x)==half ? 1 : 0;
                l.setBlockAndUpdate(origin.offset(x,-1,z),Blocks.SPRUCE_PLANKS.defaultBlockState());
                if(panels && edge>0 && Math.abs(z)<=6) {
                    var pos=origin.offset(x,0,z);
                    var facing=net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;
                    var side=x<0?net.minecraft.core.Direction.WEST:net.minecraft.core.Direction.EAST;
                    var part=panel.defaultBlockState().setValue(facing,side);
                    if((part.getCollisionShape(l,pos).bounds().getCenter().x<.5)!=(x<0))
                        part=part.setValue(facing,side.getOpposite());
                    l.setBlockAndUpdate(pos,part);
                    if(z==0) System.out.println("PANEL "+part.getCollisionShape(l,pos).bounds());
                } else if(Boolean.getBoolean("sableseas.deckView") && (edge>0 || Math.abs(z)==10))
                    l.setBlockAndUpdate(origin.offset(x,0,z),Blocks.STRIPPED_OAK_LOG.defaultBlockState());
                else if(edge>0) l.setBlockAndUpdate(origin.offset(x,0,z),Blocks.DARK_OAK_SLAB.defaultBlockState());
                if(edge>0 || Math.abs(z)==10) for(int i=1;i<=3;i++)
                    l.setBlockAndUpdate(origin.offset(x,-i,z),(i==2?Blocks.STRIPPED_OAK_LOG:Blocks.DARK_OAK_PLANKS).defaultBlockState());
                l.setBlockAndUpdate(origin.offset(x,-4,z),Blocks.DARK_OAK_PLANKS.defaultBlockState());
            }
        }
        mast(l,3,12,9,6,7,4);
        mast(l,-5,9,7,4,5,3);
        // Deliberately mount the helm backwards. The sail side must still determine the bow.
        l.setBlockAndUpdate(origin.offset(-2,0,7),Rig.HELM.block.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,
                        net.minecraft.core.Direction.SOUTH));
        place(l,2,0,7,Rig.SAIL_LOFT);

        if (!assemble) return;
        for(int z=-6;z<=6;z+=3) place(l,0,-5,z,Rig.KEEL);
        for(int y=-5;y<=-3;y++) place(l,0,y,11,Rig.RUDDER);
        var blocks=new ArrayList<BlockPos>();
        for(var pos:BlockPos.betweenClosed(origin.offset(-5,-5,-10),origin.offset(5,13,11))) {
            var state=l.getBlockState(pos);
            if ((panels && state.is(panel)) || state.getBlock() instanceof RigBlock || state.is(Blocks.SPRUCE_PLANKS) || state.is(Blocks.DARK_OAK_SLAB)
                    || state.is(Blocks.DARK_OAK_PLANKS) || state.is(Blocks.STRIPPED_OAK_LOG)) blocks.add(pos.immutable());
        }
        assemble(blocks);
    }

    void disassemble() {
        List<BlockPos> blocks=new ArrayList<>();
        for(var pos:BlockPos.betweenClosed(deck.offset(-5,-5,-10),deck.offset(5,13,11))) {
            if(!level.isEmptyBlock(pos)) blocks.add(pos.immutable());
        }
        var transform=new dev.ryanhcode.sable.api.SubLevelAssemblyHelper.AssemblyTransform(
                deck,origin,0,net.minecraft.world.level.block.Rotation.NONE,level);
        dev.ryanhcode.sable.api.SubLevelAssemblyHelper.moveBlocks(level,transform,blocks);
        deck=origin;
        System.out.println("DRYDOCK blocks="+blocks.size()+" tool="+at(2,0,-4).drumId);
    }

    void remount() {
        var blocks=new ArrayList<BlockPos>();
        for(var pos:BlockPos.betweenClosed(origin.offset(-5,-5,-10),origin.offset(5,13,11))) {
            var state=level.getBlockState(pos);
            if(!state.isAir() && state.getFluidState().isEmpty()) blocks.add(pos.immutable());
        }
        lines.clear();
        sails.clear();
        assemble(blocks);
        System.out.println("REMOUNT tool="+at(2,0,-4).drumId+" active="+lines.stream().filter(w->SheetTool.endpoint(w)!=null).count());
    }

    void assemble(List<BlockPos> blocks) {
        ServerLevel l=level;
        var ship=dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(l,origin.below(),blocks,
                new dev.ryanhcode.sable.companion.math.BoundingBox3i(origin.offset(-5,-5,-10),origin.offset(5,13,11)));
        vessel=ship;
        var bb=ship.getPlot().getBoundingBox();
        deck=new BlockPos(bb.minX()+5,bb.minY()+5,bb.minZ()+10);
        for(var pos:blocks) if(l.getBlockEntity(deck.offset(pos.subtract(origin))) instanceof RigEntity r) {
            if(r.offset!=null) lines.add(r);
            if(r.hasSail) sails.add(r);
        }
        System.out.printf("TRIAL blocks=%d deck=%s sails=%d lines=%d%n",blocks.size(),deck,sails.size(),lines.size());
    }

    RigEntity at(int x,int y,int z) { return (RigEntity)level.getBlockEntity(deck.offset(x,y,z)); }

    BlockPos wheel() { return deck.offset(0,0,11); }

    void transmission() {
        var shaft=net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("create:shaft")).defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS,net.minecraft.core.Direction.Axis.Y);
        var bearing=net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("create:mechanical_bearing")).defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING,net.minecraft.core.Direction.DOWN);
        var wheel=net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse(Boolean.getBoolean("sableseas.deckWheel")?"sableseas:deck_wheel":"simulated:steering_wheel"));
        level.setBlockAndUpdate(wheel().below(2),bearing);
        var mount=(com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity)level.getBlockEntity(wheel().below(2));
        mount.getBehaviour(com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour.TYPE)
                .setValue(com.simibubi.create.content.contraptions.IControlContraption.RotationMode.ROTATE_PLACE_RETURNED.ordinal());
        level.setBlockAndUpdate(wheel().below(),shaft);
        level.setBlockAndUpdate(wheel(),wheel.defaultBlockState());
        var glue=com.simibubi.create.content.contraptions.glue.SuperGlueEntity.span(wheel().below(3),wheel().below(5));
        level.addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(level,glue));
    }

    static int rudder(net.minecraft.world.level.Level level,BlockPos deck) {
        if (level.getBlockEntity(deck.offset(0,-2,11)) instanceof
                com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity b && b.getMovedContraption()!=null)
            return Math.round(net.minecraft.util.Mth.wrapDegrees(b.getMovedContraption().getAngle(1)));
        return 0;
    }

    void step(int tick) { step(tick,true); }
    void step(int tick,boolean automatic) {
        var helm=at(-2,0,7);
        var fore=at(0,5,-6);
        if(automatic) {
            if(tick==1) { transmission(); helm.angle=45; helm.sync(); }
            if(tick==80 || tick==240 || tick==430) {
                try {
                    var wheel=level.getBlockEntity(wheel());
                    wheel.getClass().getField("targetAngleToUpdate").setFloat(wheel,(tick==80?35f:tick==240?-40f:0f)*(wheel instanceof DeckWheel.Drive?1:4));
                } catch(ReflectiveOperationException ex) { throw new AssertionError(ex); }
            }
            if(tick==100 || tick==270 || tick==430) for(var r:sails) {
                r.trimTarget=tick==100?25:tick==270?-30:0;
                r.sync();
            }
            if(tick==140 || tick==330) {
                var end=SheetTool.endpoint(at(2,0,-4));
                if(end!=null) { end.target=tick==140?15:60; end.sync(); }
            }
            if(tick==120 || tick==300) for(var r:lines) if(r.rigging.sheet) {
                r.rigging.trim=(tick==120)==(r.rigging.arm>0)?4:0;
                r.sync();
            }
        }
        var point=new org.joml.Vector3d(vessel.logicalPose().position());
        var q=vessel.logicalPose().orientation();
        var bow=q.transform(new org.joml.Vector3d(0,0,-1));
        bowDown=Math.max(bowDown,-Math.toDegrees(Math.asin(Math.clamp(bow.y,-1,1))));
        if(tick%40==0) System.out.printf(Locale.ROOT,"PITCH t=%d bowDownMax=%.3f%n",tick,bowDown);
        double yaw=Math.toDegrees(Math.atan2(bow.x,-bow.z));
        if(tick==1) {initialX=point.x;initialZ=point.z;firstYaw=yaw;}
        heading=Math.IEEEremainder(yaw-firstYaw,360);
        if(tick==240) firstTurn=heading;
        if(tick==430) secondTurn=heading-firstTurn;
        minYaw=Math.min(minYaw,heading);
        maxYaw=Math.max(maxYaw,heading);
        distance=Math.hypot(point.x-initialX,point.z-initialZ);
        roll=Math.max(roll,Math.toDegrees(Math.acos(Math.clamp(q.transform(new org.joml.Vector3d(0,1,0)).y,-1,1))));
        lost=0;
        for(var r:lines) {
            if(SheetTool.endpoint(r)==null) lost++;
            peak=Math.max(peak,r.rigging.line.tension);
        }
        if(tick>=140) minOpening=Math.min(minOpening,fore.opening);
        if(automatic && (tick==90 || tick==125 || tick==300 || tick==460)
                && level.getBlockEntity(wheel().below(2)) instanceof com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity b) {
            var rotor=b.getMovedContraption();
            System.out.println("BEARING tick="+tick+" rpm="+b.getSpeed()+" running="+b.isRunning()+" angle="+rudder(level,deck)
                    +" blocks="+(rotor==null?0:rotor.getContraption().getBlocks().size())+" error="+b.getLastAssemblyException());
        }
        if(tick%40==0 || tick==1) System.out.printf(Locale.ROOT,
            "TRIAL t=%d x=%.2f y=%.2f z=%.2f net=%.2f yaw=%.2f tiltMax=%.2f helm=%d rudder=%d cloth=%d wind=%.2f peak=%.3f lost=%d%n",
            tick,point.x,point.y,point.z,distance,heading,roll,helm.angle,rudder(level,deck),fore.opening,fore.pressure,peak,lost);
    }
    RigEntity place(net.minecraft.server.level.ServerLevel level,int x,int y,int z,Rig rig) {
        var pos=origin.offset(x,y,z);
        level.setBlockAndUpdate(pos,rig.block.get().defaultBlockState());
        return (RigEntity)level.getBlockEntity(pos);
    }

    void mast(net.minecraft.server.level.ServerLevel l,int z,int high,int width,int depth,int topWidth,int topDepth) {
        int lower=depth+1;
        for(int y=0;y<=high;y++) place(l,0,y,z,y==0?Rig.MAST_BASE:y==lower||y==high?Rig.MAST_BAND:Rig.MAST);
        place(l,0,high+1,z,Rig.WIND_CHICKEN);
        for(int y:new int[]{lower,high}) {
            int w=y==lower?width:topWidth;
            for(int x=-w/2;x<=w/2;x++) place(l,x,y,z-1,Rig.YARD);
            var yard=(RigEntity)l.getBlockEntity(origin.offset(0,y,z-1));
            yard.hasSail=true;
            yard.hungAt=l.getGameTime();
            yard.measured=true;
            yard.width=w;
            yard.height=y==lower?depth:topDepth;
            yard.opening=yard.target=60;
            yard.color=0xfff3d9;
            yard.sync();
            int sign=y==lower?1:-1;
            var winch=place(l,sign*2,0,z+1,Rig.SAIL_WINCH);
            place(l,sign,y,z,Rig.PULLEY);
            winch.rigging.guides=new BlockPos[]{new BlockPos(-sign,y,-1)};
            winch.offset=yard.getBlockPos().subtract(winch.getBlockPos());
            winch.sync();
            for(int side:new int[]{-1,1}) {
                var cleat=place(l,side*3,0,z+(y==lower?2:3),Rig.CLEAT);
                cleat.offset=yard.getBlockPos().subtract(cleat.getBlockPos());
                cleat.rigging.arm=-side;
                cleat.sync();
                var sheet=place(l,side*3,0,z+(y==lower?-1:1),Rig.CLEAT);
                sheet.offset=yard.getBlockPos().subtract(sheet.getBlockPos());
                sheet.rigging.arm=-side;
                sheet.rigging.sheet=true;
                if (y==high) {
                    var fairlead=place(l,side*(width/2+1),lower,z-1,Rig.PULLEY);
                    sheet.rigging.guides=new BlockPos[]{fairlead.getBlockPos().subtract(sheet.getBlockPos())};
                }
                sheet.sync();
            }
        }
        for(int side:new int[]{-1,1}) {
            var shroud=place(l,side*3,0,z,Rig.CLEAT);
            shroud.offset=new BlockPos(-side*3,lower,0);
            shroud.sync();
        }
        int lead=z<0?4:6;
        var stay=place(l,0,0,z+lead,Rig.CLEAT);
        stay.offset=new BlockPos(0,high,-lead);
        stay.sync();
    }

}
