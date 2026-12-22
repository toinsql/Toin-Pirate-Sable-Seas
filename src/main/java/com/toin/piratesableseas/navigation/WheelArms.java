package com.toin.piratesableseas.navigation;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.player.PlayerModelPart;

/** A single vanilla arm and optional sleeve per side, aimed from the shoulder to the rim. */
final class WheelArms {
    private static final WheelArms[] PARTS=new WheelArms[8];
    static {
        for(int i=0;i<8;i++) PARTS[i]=new WheelArms((i&1)!=0,(i&2)!=0,(i&4)!=0);
    }
    private final ModelPart arm;
    private WheelArms(boolean left,boolean slim,boolean sleeve) {
        int u=left?(sleeve?48:32):40,v=left?48:(sleeve?32:16);
        int w=slim?3:4;
        var def=CubeListBuilder.create().texOffs(u,v).addBox(-w*.5f,-2,-2,w,12,4,
                new net.minecraft.client.model.geom.builders.CubeDeformation(sleeve?.25f:0));
        arm=new ModelPart(List.of(def.getCubes().getFirst().bake(64,64)),Map.of());
    }
    static void render(WheelGrip grip,AbstractClientPlayer player,PoseStack pose,MultiBufferSource buffers,int light) {
        var skin=player.getSkin();
        int index=skin.model()==PlayerSkin.Model.SLIM?2:0;
        var base=buffers.getBuffer(RenderType.entitySolid(skin.texture()));
        PARTS[index].draw(grip.right,pose,base,light);
        PARTS[index+1].draw(grip.left,pose,base,light);
        var sleeve=buffers.getBuffer(RenderType.entityCutoutNoCull(skin.texture()));
        if(player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE)) PARTS[index+4].draw(grip.right,pose,sleeve,light);
        if(player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE)) PARTS[index+5].draw(grip.left,pose,sleeve,light);
    }
    private void draw(WheelGrip.Arm target,PoseStack pose,VertexConsumer vc,int light) {
        pose.pushPose();
        pose.translate(target.shoulder.x,target.shoulder.y,target.shoulder.z);
        pose.mulPose(Axis.YP.rotation(target.yaw));
        pose.mulPose(Axis.XP.rotation(target.pitch));
        pose.mulPose(Axis.ZP.rotationDegrees(180));
        // Keep two pixels behind the pivot while placing the flat end exactly on the rim.
        pose.translate(0,target.length,0);
        pose.scale(1,(target.length+.125f)/.75f,1);
        pose.translate(0,-.625f,0);
        arm.render(pose,vc,light,OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
