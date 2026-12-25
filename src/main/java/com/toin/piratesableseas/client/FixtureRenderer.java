package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.toin.piratesableseas.crew.*;
import com.toin.piratesableseas.navigation.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.RenderTypeHelper;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Draws the captured blocks with their own models and moves them: the gun trains, kicks and runs out, the wheel turns the rudder. */
public final class FixtureRenderer implements BlockEntityRenderer<FixtureEntity> {
    private static final RenderType WOOD=RenderType.entitySolid(ResourceLocation.withDefaultNamespace("textures/block/stripped_spruce_log.png"));
    private static final RenderType WOOL=RenderType.entitySolid(ResourceLocation.withDefaultNamespace("textures/block/white_wool.png"));
    /** Wheel turns per rudder degree, the ratio of the real transmission. */
    private static final float RATIO=DeckWheelRenderer.RATIO;
    private static final RandomSource RANDOM=RandomSource.create(42);
    public FixtureRenderer(BlockEntityRendererProvider.Context context) {}

    @Override public int getViewDistance() { return Quality.now().small(); }
    @Override public AABB getRenderBoundingBox(FixtureEntity core) {
        var box=new AABB(core.getBlockPos());
        for(var cell:core.cells()) box=box.minmax(new AABB(core.getBlockPos().offset(cell)));
        return box.inflate(2.5);
    }
    @Override public void render(FixtureEntity core,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        if(core.cells().isEmpty()) return;
        if(core.kind()==FixtureEntity.Kind.HELM) helm(core,partial,pose,buffers,light,overlay);
        else gun(core,partial,pose,buffers,overlay);
    }

    private static void helm(FixtureEntity core,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        float rudder=core.yaw(partial);
        for(var offset:core.cells()) {
            var state=core.heldAt(offset);
            if(state==null) continue;
            int lit=light(core,offset);
            pose.pushPose();
            pose.translate(offset.getX(),offset.getY(),offset.getZ());
            if(offset.equals(BlockPos.ZERO) && state.is(Rig.WHEEL.get())) DeckWheelRenderer.draw(core.facing(),rudder*RATIO,pose,buffers,light);
            else if(CrewRig.rudder(state)) {
                // The blades hang from the bearing right under the wheel.
                pose.translate(.5-offset.getX(),.5,.5-offset.getZ());
                pose.mulPose(Axis.YP.rotationDegrees(rudder));
                pose.translate(offset.getX(),0,offset.getZ());
                pose.mulPose(Axis.YP.rotationDegrees(-turn(state)));
                RigRenderer.blade(buffers,pose.last(),lit);
            } else {
                if(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().equals("shaft")) {
                    pose.translate(.5,0,.5);
                    pose.mulPose(Axis.YP.rotationDegrees(rudder*RATIO));
                    pose.translate(-.5,0,-.5);
                }
                model(state,pose,buffers,lit,overlay);
            }
            pose.popPose();
        }
    }
    private static float turn(BlockState state) {
        var facing=net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
        return state.hasProperty(facing)?state.getValue(facing).toYRot():0;
    }

    private static void gun(FixtureEntity core,float partial,PoseStack pose,MultiBufferSource buffers,int overlay) {
        var muzzle=core.facing();
        float yaw=core.yaw(partial),pitch=core.pitch(partial),kick=core.recoil(partial);
        pose.pushPose();
        pose.translate(.5,0,.5);
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        // The whole carriage rolls back on its trucks.
        pose.translate(-muzzle.getStepX()*kick*.72,0,-muzzle.getStepZ()*kick*.72);
        pose.pushPose();
        pose.translate(-.5,0,-.5);
        var carriage=core.heldAt(BlockPos.ZERO);
        if(carriage!=null) model(carriage,pose,buffers,light(core,BlockPos.ZERO),overlay);
        pose.popPose();
        pose.translate(0,1.34,0);
        // Pitch about the trunnions, across the bore.
        var across=muzzle.getClockWise();
        pose.mulPose(new org.joml.Quaternionf().rotationAxis((float)Math.toRadians(pitch),across.getStepX(),0,across.getStepZ()));
        pose.translate(-.5,-.34,-.5);
        BlockPos mouth=null;
        int far=-9;
        for(var offset:core.cells()) {
            if(offset.equals(BlockPos.ZERO)) continue;
            var state=core.heldAt(offset);
            if(state==null) continue;
            pose.pushPose();
            pose.translate(offset.getX(),offset.getY()-1,offset.getZ());
            model(state,pose,buffers,light(core,offset),overlay);
            pose.popPose();
            int out=offset.getX()*muzzle.getStepX()+offset.getZ()*muzzle.getStepZ();
            if(out>far) { far=out; mouth=offset; }
        }
        float depth=core.rammer(partial);
        if(depth>=0 && mouth!=null) {
            int lit=light(core,mouth.relative(muzzle));
            pose.translate(.5,.5,.5);
            pose.mulPose(Axis.YP.rotationDegrees(-muzzle.toYRot()));
            double head=far+.5-(far+.35)*depth;
            RigRenderer.box(buffers.getBuffer(WOOL),pose.last(),lit,0,0,head+.16,.30,.30,.34,0x8d8579);
            RigRenderer.box(buffers.getBuffer(WOOD),pose.last(),lit,0,0,head+1.85,.10,.10,3.1,0xc49a6c);
        }
        pose.popPose();
    }

    private static int light(FixtureEntity core,BlockPos offset) {
        var level=core.getLevel();
        return level==null?LightTexture.FULL_BRIGHT:LevelRenderer.getLightColor(level,core.getBlockPos().offset(offset));
    }
    private static void model(BlockState state,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        var renderer=Minecraft.getInstance().getBlockRenderer();
        var model=renderer.getBlockModel(state);
        RANDOM.setSeed(42);
        for(var type:model.getRenderTypes(state,RANDOM,ModelData.EMPTY))
            renderer.getModelRenderer().renderModel(pose.last(),buffers.getBuffer(RenderTypeHelper.getEntityRenderType(type,false)),state,model,
                    1,1,1,light,overlay,ModelData.EMPTY,type);
    }
}
