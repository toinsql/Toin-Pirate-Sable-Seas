package com.toin.piratesableseas.client;

import com.toin.piratesableseas.navigation.*;
import com.toin.piratesableseas.network.CapstanControlPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;

/** Camera, hands and black bars of every station on deck. */
public final class DeckCinema {
    private static float bars,previous,lens,oldLens;
    private static int linger,last=99;
    private static WinchControl seen;
    private static int age,held,wheel,capstan;
    private static boolean jumped;
    private static long nextClick;
    private static float stride,oldStride,effort,oldEffort;
    public static void camera(ViewportEvent.ComputeCameraAngles e){
        if(!Minecraft.getInstance().options.getCameraType().isFirstPerson())return;
        float t=(float)e.getPartialTick();
        float work=Mth.lerp(t,oldEffort,effort);
        if(bars==0 && work==0)return;
        float a=Mth.lerp(t,oldStride,stride),weight=Mth.lerp(t,previous,bars);
        // The view leans into every pull on the rope.
        double pull=(held+t)*.31;
        e.setRoll(e.getRoll()+.85f*weight*Mth.sin(a)+work*.45f*(float)Math.sin(pull));
        e.setPitch(e.getPitch()+.55f*weight*Mth.sin(2*a)+work*.3f*(float)Math.cos(pull*2));
    }
    /** A slight push in on the sail while somebody works it. */
    public static void lens(ViewportEvent.ComputeFov e){
        float z=Mth.lerp((float)e.getPartialTick(),oldLens,lens);
        if(z>0)e.setFOV(e.getFOV()*(1-.13*z*z*(3-2*z)));
        float glass=Mth.lerp((float)e.getPartialTick(),oldGlass,glass());
        if(glass>0)e.setFOV(e.getFOV()*(1-.8*glass*(2-glass)));
    }
    /** How far the lookout's spyglass is drawn out. */
    private static float spyglass,oldGlass;
    private static float glass(){return spyglass;}
    public static void clear(){
        spyglass=oldGlass=0;
        WinchControl.views.clear(); seen=null; age=linger=held=wheel=capstan=0; bars=previous=lens=oldLens=effort=oldEffort=0;
        WheelControl.client=null;
        CapstanControlPayload.clientActive=false;
    }
    public static boolean locked(){
        var p=Minecraft.getInstance().player;
        return p!=null && (WinchControl.views.containsKey(p.getId()) ||
                WheelControl.client!=null && WheelControl.client.command()==3);
    }
    /** At a sail station the attack key hands the sheet back to the crew instead of hitting the ship. */
    public static void click(InputEvent.InteractionKeyMappingTriggered e){
        var mc=Minecraft.getInstance();
        var w=mc.player==null?null:WinchControl.views.get(mc.player.getId());
        if(w==null || !e.isAttack())return;
        e.setCanceled(true);
        e.setSwingHand(false);
        long now=mc.player.tickCount;
        if(Math.abs(now-nextClick)<8 || w.command()==WinchControl.APPROACH)return;
        nextClick=now;
        PacketDistributor.sendToServer(new WinchControl(w.pos(),WinchControl.AUTO,0));
    }
    public static void tick(Minecraft mc) {
        var p=mc.player;
        if(p==null || !p.isAlive()){clear();return;}
        var w=WinchControl.views.get(p.getId());
        boolean approaching=CapstanControlPayload.clientActive && CapstanControlPayload.clientApproaching ||
                WheelControl.client!=null && WheelControl.client.command()==3 || w!=null && w.command()==WinchControl.APPROACH;
        oldStride=stride;
        if(approaching){linger=5;stride+=.52f;}
        else if(linger>0) linger--;
        previous=bars;
        bars=Math.clamp(bars+(linger>0?.24f:-.14f),0,1);
        oldLens=lens;
        lens=Math.clamp(lens+(w!=null && !WinchControl.gazes(w.duty()) && w.command()!=WinchControl.APPROACH?.07f:-.1f),0,1);
        oldEffort=effort;
        boolean pulling=w!=null && w.effort()!=0;
        effort=Math.clamp(effort+(pulling?.2f:-.15f),0,1);
        if(effort>0)held++;
        capstan=CapstanControlPayload.clientActive && !CapstanControlPayload.clientApproaching?capstan+1:0;
        wheel=WheelControl.client!=null && WheelControl.client.command()==0?wheel+1:0;
        WinchControl.views.keySet().removeIf(id->mc.level.getEntity(id)==null);
        oldGlass=spyglass;
        boolean aloft=w!=null && w.duty()==WinchControl.LOOKOUT && w.command()!=WinchControl.APPROACH && mc.screen==null;
        spyglass=Math.clamp(spyglass+(aloft?(mc.options.keyUp.isDown()?.05f:0)-(mc.options.keyDown.isDown()?.05f:0):-.2f),0,1);
        if(w==null){last=99;return;}
        if(w!=seen){age=0;seen=w;}
        if(++age>16 || !StationHud.stands(mc.level,w.pos())) {
            WinchControl.views.remove(p.getId());return;
        }
        boolean walking=w.command()==WinchControl.APPROACH;
        var at=WinchControl.project(p,w.station());
        if(walking || p.distanceToSqr(at)>.01) p.setPos(at);
        if(walking || !WinchControl.gazes(w.duty())) {
            var aim=WinchControl.project(p,w.focus()).subtract(p.getEyePosition());
            float yaw=(float)Math.toDegrees(Math.atan2(-aim.x,aim.z));
            float pitch=(float)-Math.toDegrees(Math.atan2(aim.y,aim.horizontalDistance()));
            p.setYRot(Mth.rotLerp(walking?.3f:.55f,p.getYRot(),yaw));
            p.setXRot(Mth.lerp(walking?.3f:.55f,p.getXRot(),pitch));
        }
        var hands=WinchControl.project(p,w.pos().getCenter()).subtract(p.position());
        if(w.duty()!=WinchControl.LOOKOUT)p.setYBodyRot((float)Math.toDegrees(Math.atan2(-hands.x,hands.z)));
        boolean busy=mc.screen!=null;
        int input=busy && w.duty()!=WinchControl.LOFT || mc.options.keyShift.isDown()?WinchControl.LEAVE:
                (mc.options.keyDown.isDown()?1:0)-(mc.options.keyUp.isDown()?1:0);
        int turn=busy?0:(mc.options.keyRight.isDown()?1:0)-(mc.options.keyLeft.isDown()?1:0);
        boolean jump=!busy && mc.options.keyJump.isDown();
        if(jump && !jumped) PacketDistributor.sendToServer(new WinchControl(w.pos(),WinchControl.TURN_ABACK,0));
        jumped=jump;
        if(last!=input*8+turn || p.tickCount%3==0)
            PacketDistributor.sendToServer(new WinchControl(w.pos(),input,turn));
        last=input*8+turn;
    }
    /** Both sleeves haul in opposition, on the same phase as the drum and the third-person pose. */
    public static void hands(RenderHandEvent e) {
        var mc=Minecraft.getInstance();
        var w=mc.player==null?null:WinchControl.views.get(mc.player.getId());
        if(w==null)return;
        e.setCanceled(true);
        if(w.command()==WinchControl.APPROACH || w.duty()==WinchControl.WEATHER || w.duty()==WinchControl.LOOKOUT
                || e.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND || mc.player.isInvisible())return;
        if(!(mc.getEntityRenderDispatcher().getRenderer(mc.player) instanceof
                net.minecraft.client.renderer.entity.player.PlayerRenderer body))return;
        double a=w.phase()+(age+e.getPartialTick())*w.effort()*Math.PI/5;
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
        var mc=Minecraft.getInstance();
        var gui=event.getGuiGraphics();
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        if(mc.player!=null && !mc.options.hideGui && mc.screen==null) {
            var w=WinchControl.views.get(mc.player.getId());
            float fade=Mth.lerp(partial,oldLens,lens);
            if(w!=null && w.command()!=WinchControl.APPROACH && (fade>.05f || WinchControl.gazes(w.duty())))
                StationHud.draw(gui,mc,w,WinchControl.gazes(w.duty())?1:Math.min(1,fade*2));
            else if(wheel>4 && wheel<200) StationHud.wheel(gui,mc,Math.min(1,Math.min(wheel-4,200-wheel)/12f));
            else if(capstan>4 && capstan<200) StationHud.capstan(gui,mc,Math.min(1,Math.min(capstan-4,200-capstan)/12f));
        }
        if(previous+bars==0)return;
        float t=Mth.lerp(partial,previous,bars);
        int h=Math.round(gui.guiHeight()*.105f*t*t*(3-2*t));
        gui.fill(0,0,gui.guiWidth(),h,0xff000000);
        gui.fill(0,gui.guiHeight()-h,gui.guiWidth(),gui.guiHeight(),0xff000000);
    }
}
