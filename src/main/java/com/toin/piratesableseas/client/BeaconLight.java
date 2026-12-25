package com.toin.piratesableseas.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.toin.piratesableseas.crew.BeaconCue;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** The two arms of light of a lightship. Drawn over the finished world like the wind, so a shader pack leaves them alone. */
final class BeaconLight extends RenderType {
    private static final int SIDES=20,RINGS=7;
    private static final double LENGTH=62,TURN=2.4;
    private static final RenderType GLOW=create("sableseas_beacon",DefaultVertexFormat.POSITION_COLOR,VertexFormat.Mode.QUADS,32768,false,true,
            CompositeState.builder().setShaderState(POSITION_COLOR_SHADER).setCullState(NO_CULL).setTransparencyState(LIGHTNING_TRANSPARENCY)
                    .setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
    private static final MultiBufferSource.BufferSource batch=MultiBufferSource.immediate(new ByteBufferBuilder(32768));
    private BeaconLight() { super("unused",DefaultVertexFormat.POSITION_COLOR,VertexFormat.Mode.QUADS,256,false,true,()->{},()->{}); }

    static void render(RenderLevelStageEvent event) {
        var mc=Minecraft.getInstance();
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL || mc.level==null) return;
        var lamps=BeaconCue.burning(mc.level.getGameTime());
        if(lamps.isEmpty()) return;
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var eye=event.getCamera().getPosition();
        double turn=Math.toRadians(((mc.level.getGameTime()%36000)+partial)*TURN);
        float rain=mc.level.getRainLevel(partial);
        var out=batch.getBuffer(GLOW);
        var pose=event.getPoseStack().last();
        for(var lamp:lamps) {
            if(!(Sable.HELPER.getContaining(mc.level,lamp) instanceof ClientSubLevel ship) || ship.isRemoved()) continue;
            var from=ship.renderPose().transformPosition(lamp.getCenter()).subtract(eye);
            if(from.lengthSqr()>320*320) continue;
            // Mist and rain make a beam easier to see.
            for(int arm=0;arm<2;arm++) {
                cone(out,pose,from,turn+arm*Math.PI,.95+rain*.5,1);
                cone(out,pose,from,turn+arm*Math.PI,.55+rain*.3,.45);
            }
            flare(out,pose,from,turn);
        }
        var stack=RenderSystem.getModelViewStack();
        stack.pushMatrix().mul(event.getModelViewMatrix());
        RenderSystem.applyModelViewMatrix();
        try { batch.endBatch(); } finally { stack.popMatrix(); RenderSystem.applyModelViewMatrix(); }
    }
    private static void cone(VertexConsumer out,PoseStack.Pose pose,Vec3 from,double turn,double power,double wide) {
        double dx=-Math.sin(turn),dz=Math.cos(turn),dip=-.045;
        for(int i=0;i<RINGS;i++) {
            double u=i/(double)RINGS,v=(i+1)/(double)RINGS,a=u*u*LENGTH+.35,b=v*v*LENGTH+.35;
            int in=shade(u,power),far=shade(v,power);
            for(int s=0;s<SIDES;s++) {
                double p=s*Math.PI*2/SIDES,q=(s+1)*Math.PI*2/SIDES;
                point(out,pose,from,dx,dz,dip,a,p,wide,in);
                point(out,pose,from,dx,dz,dip,a,q,wide,in);
                point(out,pose,from,dx,dz,dip,b,q,wide,far);
                point(out,pose,from,dx,dz,dip,b,p,wide,far);
            }
        }
    }
    private static int shade(double u,double power) { return (int)Mth.clamp(74*power*Math.pow(1-u,1.6),0,255); }
    private static void point(VertexConsumer out,PoseStack.Pose pose,Vec3 from,double dx,double dz,double dip,double along,double round,double wide,int alpha) {
        double r=(.22+along*.075)*wide,side=Math.cos(round)*r,up=Math.sin(round)*r*.8;
        out.addVertex(pose,(float)(from.x+dx*along+dz*side),(float)(from.y+dip*along+up),(float)(from.z+dz*along-dx*side)).setColor(255,232,176,alpha);
    }
    /** The glare of the lamp itself, strongest when an arm points at whoever looks. */
    private static void flare(VertexConsumer out,PoseStack.Pose pose,Vec3 from,double turn) {
        double far=from.length();
        if(far<1.5) return;
        double facing=Math.abs((-Math.sin(turn)*from.x+Math.cos(turn)*from.z)/far),shine=.35+.65*Math.pow(facing,40);
        var look=from.scale(1/far);
        var right=new Vec3(-look.z,0,look.x).normalize();
        var up=right.cross(look);
        var at=from.subtract(look.scale(.7));
        double size=(.5+far*.018)*shine;
        for(int s=0;s<SIDES;s++) {
            double p=s*Math.PI*2/SIDES,q=(s+1)*Math.PI*2/SIDES;
            spot(out,pose,at,(int)(190*shine));
            spot(out,pose,at,(int)(190*shine));
            spot(out,pose,at.add(right.scale(Math.cos(p)*size)).add(up.scale(Math.sin(p)*size)),0);
            spot(out,pose,at.add(right.scale(Math.cos(q)*size)).add(up.scale(Math.sin(q)*size)),0);
        }
    }
    private static void spot(VertexConsumer out,PoseStack.Pose pose,Vec3 at,int alpha) { out.addVertex(pose,(float)at.x,(float)at.y,(float)at.z).setColor(255,238,196,alpha); }
}
