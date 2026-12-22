package com.toin.piratesableseas.navigation;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.resources.ResourceLocation;
import static com.toin.piratesableseas.navigation.RigRenderer.box;

public final class DeckWheelRenderer implements BlockEntityRenderer<DeckWheel.Drive> {
    private static RenderType texture(String name) {
        return RenderType.entitySolid(ResourceLocation.withDefaultNamespace("textures/block/"+name+".png"));
    }
    private static final RenderType WOOD=texture("stripped_spruce_log"), BRASS=texture("gold_block"),
            MARK=texture("white_glazed_terracotta");
    public DeckWheelRenderer(BlockEntityRendererProvider.Context ctx) {}
    @Override public void render(DeckWheel.Drive wheel,float pt,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        pose.pushPose();
        pose.translate(.5,1.12,.5);
        pose.mulPose(Axis.YP.rotationDegrees(-wheel.getBlockState().getValue(DeckWheel.FACING).toYRot()));
        pose.translate(0,0,.42);
        var wood=buffers.getBuffer(WOOD);
        box(wood,pose.last(),light,0,-.59,-.41,.30,1.05,.31,0x826150);
        box(wood,pose.last(),light,0,-1.03,-.41,.65,.18,.63,0x523b37);
        box(wood,pose.last(),light,0,0,-.26,.28,.28,.66,0x795144);
        pose.pushPose();
        float angle=wheel.getInteractionAngle(pt)*DeckWheel.shaftSign(wheel.getBlockState().getValue(DeckWheel.FACING));
        pose.mulPose(Axis.ZP.rotationDegrees(-angle));
        for(int i=0;i<16;i++) {
            box(wood,pose.last(),light,0,.44,0,.19,.085,.09,0xb07554);
            if(i%2==0) {
                box(wood,pose.last(),light,0,.30,0,.048,.61,.048,0xe4ac74);
                box(wood,pose.last(),light,0,.55,0,.075,.145,.075,0x94634a);
            }
            pose.mulPose(Axis.ZP.rotationDegrees(22.5f));
        }
        var brass=buffers.getBuffer(BRASS);
        for(int i=0;i<8;i++) {
            box(brass,pose.last(),light,0,.44,0,.086,.11,.11,0xffd17c);
            box(brass,pose.last(),light,0,.617,0,.078,.036,.078,0xffeaa7);
            pose.mulPose(Axis.ZP.rotationDegrees(45));
        }
        box(brass,pose.last(),light,0,0,0,.19,.19,.19,0xffda93);
        box(buffers.getBuffer(MARK),pose.last(),light,0,.56,0,.086,.12,.086,0xf1ffff);
        pose.popPose();
        var mc=Minecraft.getInstance();
        if(WheelControl.client!=null && WheelControl.client.command()==0 && WheelControl.client.pos().equals(wheel.getBlockPos())
                && mc.options.getCameraType().isFirstPerson() && !mc.options.hideGui
                && mc.getEntityRenderDispatcher().getRenderer(mc.player) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer renderer) {
            // Regrip every spoke. Render in wheel space so looking around leaves the hands on the rim.
            for(int sign=-1;sign<=1;sign+=2) {
                double roll=Math.sin(Math.toRadians(angle*8))*.30;
                float x=sign*.205f,y=.23f,z=.34f;
                var reach=new org.joml.Vector3f((float)(sign*.44*Math.cos(roll))-x,(float)(-sign*.44*Math.sin(roll))-y,.046f-z);
                pose.pushPose();
                pose.translate(x,y,z);
                pose.mulPose(new org.joml.Quaternionf().rotationTo(new org.joml.Vector3f(0,1,0),reach));
                pose.scale(.82f,reach.length()/.72f,.82f);
                pose.translate(sign*.375,0,0);
                if(sign<0) renderer.renderLeftHand(pose,buffers,light,mc.player);
                else renderer.renderRightHand(pose,buffers,light,mc.player);
                pose.popPose();
            }
        }
        pose.popPose();
    }
}
