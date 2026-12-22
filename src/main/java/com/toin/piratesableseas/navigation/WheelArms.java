package com.toin.piratesableseas.navigation;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import java.util.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.player.PlayerModelPart;
import org.joml.*;

/** Skin UVs are split at the elbow. Palm and fingers wrap the rim in its local frame. */
final class WheelArms {
    private static final WheelArms[] PARTS=new WheelArms[8];
    static {
        for(int i=0;i<8;i++) PARTS[i]=new WheelArms((i&1)!=0,(i&2)!=0,(i&4)!=0);
    }
    private final ModelPart upper,lower,hand,thumb;
    private WheelArms(boolean left,boolean slim,boolean sleeve) {
        int u=left?(sleeve?48:32):40,v=left?48:(sleeve?32:16);
        int w=slim?3:4;
        upper=part(u,v,w,6,4);
        lower=part(u,v+6,w,5,4);
        hand=part(u,v+9,w,3,4);
        thumb=part(u+2,v+10,1,2,2);
    }
    private static ModelPart part(int u,int v,int w,int h,int d) {
        var def=CubeListBuilder.create().texOffs(u,v).addBox(-w*.5f,-h*.5f,-d*.5f,w,h,d);
        return new ModelPart(List.of(def.getCubes().getFirst().bake(64,64)),Map.of());
    }
    static void render(WheelGrip grip,AbstractClientPlayer player,PoseStack pose,MultiBufferSource buffers,int light) {
        var skin=player.getSkin();
        int index=skin.model()==PlayerSkin.Model.SLIM?2:0;
        var base=buffers.getBuffer(RenderType.entitySolid(skin.texture()));
        PARTS[index].draw(grip.right,pose,base,light,1);
        PARTS[index+1].draw(grip.left,pose,base,light,1);
        var sleeve=buffers.getBuffer(RenderType.entityCutoutNoCull(skin.texture()));
        if(player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE)) PARTS[index+4].draw(grip.right,pose,sleeve,light,1.08f);
        if(player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE)) PARTS[index+5].draw(grip.left,pose,sleeve,light,1.08f);
    }
    private void draw(WheelGrip.Arm arm,PoseStack pose,VertexConsumer vc,int light,float scale) {
        bone(upper,arm.shoulder,arm.elbow,6,pose,vc,light,scale);
        bone(lower,arm.elbow,arm.palm,5,pose,vc,light,scale);
        pose.pushPose();
        pose.translate(arm.palm.x,arm.palm.y,arm.palm.z);
        pose.mulPose(Axis.ZP.rotation(-arm.angle));
        pose.scale(.8f*scale,.8f*scale,.66f*scale);
        hand.render(pose,vc,light,OverlayTexture.NO_OVERLAY);
        pose.translate(-arm.side*.105f,.035f,-.11f);
        thumb.render(pose,vc,light,OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
    private static void bone(ModelPart part,Vector3f a,Vector3f b,int height,PoseStack pose,VertexConsumer vc,int light,float scale) {
        pose.pushPose();
        pose.translate((a.x+b.x)*.5f,(a.y+b.y)*.5f,(a.z+b.z)*.5f);
        pose.mulPose(new Quaternionf().rotationTo(0,1,0,b.x-a.x,b.y-a.y,b.z-a.z));
        pose.scale(.82f*scale,(a.distance(b)+.044f)*16/height*scale,.82f*scale);
        part.render(pose,vc,light,OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
