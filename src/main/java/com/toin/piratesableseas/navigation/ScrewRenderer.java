package com.toin.piratesableseas.navigation;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.toin.piratesableseas.hull.NavalParts;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.Direction;

public final class ScrewRenderer implements BlockEntityRenderer<NavalParts.Axle> {
    private static final RenderType STONE=RenderType.entityCutoutNoCull(ResourceLocation.withDefaultNamespace("textures/block/obsidian.png"));
    public ScrewRenderer(BlockEntityRendererProvider.Context context){}
    @Override public void render(NavalParts.Axle a,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        if(!a.getBlockState().is(NavalParts.SCREW.get()))return;
        Direction dir=a.getBlockState().getValue(NavalParts.Drive.FACING);
        var vc=buffers.getBuffer(STONE);
        pose.pushPose();
        pose.translate(.5,.5,.5);
        pose.mulPose(dir.getRotation());
        pose.mulPose(Axis.YP.rotationDegrees(a.angle+partial*a.getSpeed()*.3f));
        for(int i=0;i<4;i++){
            pose.mulPose(Axis.YP.rotationDegrees(90));
            pose.pushPose();
            pose.mulPose(Axis.XP.rotationDegrees(25));
            RigRenderer.box(vc,pose.last(),light,.28,.12,0,.32,.085,.22,0xffffff);
            RigRenderer.box(vc,pose.last(),light,.39,.12,.07,.18,.1,.2,0xd0b2ff);
            pose.popPose();
        }
        pose.popPose();
    }
}
