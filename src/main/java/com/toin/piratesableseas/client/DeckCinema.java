package com.toin.piratesableseas.client;

import com.toin.piratesableseas.navigation.*;
import com.toin.piratesableseas.network.CapstanControlPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class DeckCinema {
    private static float bars,previous;
    private static int linger,last=9;
    private static WinchControl seen;
    private static int age;
    private static float stride,oldStride;
    public static void camera(net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles e){
        if(bars==0 || !Minecraft.getInstance().options.getCameraType().isFirstPerson())return;
        float t=(float)e.getPartialTick();
        float a=Mth.lerp(t,oldStride,stride),weight=Mth.lerp(t,previous,bars);
        e.setRoll(e.getRoll()+.85f*weight*Mth.sin(a));
        e.setPitch(e.getPitch()+.55f*weight*Mth.sin(2*a));
    }
    public static void clear(){
        WinchControl.views.clear(); seen=null; age=linger=0; bars=previous=0;
        WheelControl.client=null;
        CapstanControlPayload.clientActive=false;
    }
    public static boolean locked(){
        var p=Minecraft.getInstance().player;
        return p!=null && (WinchControl.views.containsKey(p.getId()) ||
                WheelControl.client!=null && WheelControl.client.command()==3);
    }
    public static void tick(Minecraft mc) {
        var p=mc.player;
        if(p==null || !p.isAlive()){clear();return;}
        var w=WinchControl.views.get(p.getId());
        boolean approaching=CapstanControlPayload.clientActive && CapstanControlPayload.clientApproaching ||
                WheelControl.client!=null && WheelControl.client.command()==3 || w!=null && w.command()==3;
        oldStride=stride;
        if(approaching){linger=5;stride+=.52f;}
        else if(linger>0) linger--;
        previous=bars;
        bars=Math.clamp(bars+(linger>0?.24f:-.14f),0,1);
        WinchControl.views.keySet().removeIf(id->mc.level.getEntity(id)==null);
        if(w==null){last=9;return;}
        if(w!=seen){age=0;seen=w;}
        if(++age>16 || !(mc.level.getBlockEntity(w.pos()) instanceof RigEntity)) {
            WinchControl.views.remove(p.getId());return;
        }
        var at=WinchControl.project(p,w.station());
        if(w.command()==3 || p.distanceToSqr(at)>.01) p.setPos(at);
        var aim=WinchControl.project(p,w.focus()).subtract(p.getEyePosition());
        float yaw=(float)Math.toDegrees(Math.atan2(-aim.x,aim.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(aim.y,aim.horizontalDistance()));
        p.setYRot(Mth.rotLerp(w.command()==3?.3f:1,p.getYRot(),yaw));
        p.setXRot(Mth.lerp(w.command()==3?.3f:1,p.getXRot(),pitch));
        var hands=WinchControl.project(p,w.pos().getCenter()).subtract(p.position());
        p.setYBodyRot((float)Math.toDegrees(Math.atan2(-hands.x,hands.z)));
        int input=mc.screen!=null || mc.options.keyShift.isDown()?2:
                (mc.options.keyDown.isDown()?1:0)-(mc.options.keyUp.isDown()?1:0);
        if(last!=input || p.tickCount%3==0)
            PacketDistributor.sendToServer(new WinchControl(w.pos(),0,input,Vec3.ZERO,Vec3.ZERO,0));
        last=input;
    }
    /** Both sleeves haul in opposition, on the same phase as the drum and the third-person pose. */
    public static void hands(net.neoforged.neoforge.client.event.RenderHandEvent e) {
        var mc=Minecraft.getInstance();
        var w=mc.player==null?null:WinchControl.views.get(mc.player.getId());
        if(w==null)return;
        e.setCanceled(true);
        if(w.command()==3 || e.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND || mc.player.isInvisible())return;
        if(!(mc.getEntityRenderDispatcher().getRenderer(mc.player) instanceof
                net.minecraft.client.renderer.entity.player.PlayerRenderer body))return;
        double a=w.phase()+(age+e.getPartialTick())*w.command()*Math.PI/5;
        var pose=e.getPoseStack();
        for(int side=-1;side<=1;side+=2){
            float pull=side*(float)Math.sin(a),reach=side*(float)Math.cos(a);
            pose.pushPose();
            pose.translate(-.2f*side,.05f+.13f*pull,-.06f*reach);
            // Vanilla bare-arm frame.
            pose.translate(side*.64f,-.6f,-.72f);
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(side*45));
            pose.translate(-side,3.6f,3.5f);
            pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(side*120));
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(200));
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(side*-135));
            pose.translate(side*5.6f,0,0);
            if(side>0)body.renderRightHand(pose,e.getMultiBufferSource(),e.getPackedLight(),mc.player);
            else body.renderLeftHand(pose,e.getMultiBufferSource(),e.getPackedLight(),mc.player);
            pose.popPose();
        }
    }
    public static void draw(RenderGuiEvent.Post event) {
        if(previous+bars==0)return;
        var gui=event.getGuiGraphics();
        float t=Mth.lerp(event.getPartialTick().getGameTimeDeltaPartialTick(false),previous,bars);
        int h=Math.round(gui.guiHeight()*.105f*t*t*(3-2*t));
        gui.fill(0,0,gui.guiWidth(),h,0xff000000);
        gui.fill(0,gui.guiHeight()-h,gui.guiWidth(),gui.guiHeight(),0xff000000);
    }
}
