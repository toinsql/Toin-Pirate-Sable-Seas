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
    private static final int SIDES=20,RINGS=12;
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
                beam(out,pose,from,turn+arm*Math.PI,.75+rain*.4,1);
                beam(out,pose,from,turn+arm*Math.PI,.5+rain*.3,.4);
            }
            flare(out,pose,from,turn);
        }
        var stack=RenderSystem.getModelViewStack();
        stack.pushMatrix().mul(event.getModelViewMatrix());
        RenderSystem.applyModelViewMatrix();
        try { batch.endBatch(); } finally { stack.popMatrix(); RenderSystem.applyModelViewMatrix(); }
    }
    /** A strip that turns its flat side to the eye, bright along the middle and nothing at the edges. */
    private static void beam(VertexConsumer out,PoseStack.Pose pose,Vec3 from,double turn,double power,double wide) {
        var way=new Vec3(-Math.sin(turn),-.045,Math.cos(turn));
        Vec3 last=null,side=null;
        int glow=0;
        for(int i=0;i<=RINGS;i++) {
            double u=i/(double)RINGS,along=u*u*LENGTH+.35;
            var mid=from.add(way.scale(along));
            var across=way.cross(mid);
            // Looked at end on there is no side to show. The glare does the rest.
            double thin=Math.clamp(across.length()/Math.max(.01,mid.length())*5,0,1);
            var edge=across.lengthSqr()<1e-6?Vec3.ZERO:across.normalize().scale((.24+along*.085)*wide);
            int alpha=(int)Mth.clamp(150*power*thin*Math.pow(1-u,1.5),0,255);
            if(last!=null) for(int s=-1;s<=1;s+=2) {
                spot(out,pose,last,glow);
                spot(out,pose,last.add(side.scale(s)),0);
                spot(out,pose,mid.add(edge.scale(s)),0);
                spot(out,pose,mid,alpha);
            }
            last=mid;
            side=edge;
            glow=alpha;
        }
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
