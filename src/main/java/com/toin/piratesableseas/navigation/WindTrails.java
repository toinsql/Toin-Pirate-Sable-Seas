package com.toin.piratesableseas.navigation;

import com.mojang.blaze3d.vertex.*;
import com.toin.piratesableseas.client.Quality;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.core.BlockPos;

import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3d;

/** Analytic ribbons. No particle entities, simulation history or network traffic. */
public final class WindTrails {
    private static final WindPhase ambient=new WindPhase();
    // Keep camera-relative vertices until Iris has composited the sky and the world.
    static final RenderType INK=RibbonType.createRibbon();
    private static final MultiBufferSource.BufferSource gusts=
            MultiBufferSource.immediate(new ByteBufferBuilder(32768));
    private static boolean collecting;
    private static final class RibbonType extends RenderType {
        private RibbonType() {
            super("unused",DefaultVertexFormat.POSITION_COLOR,VertexFormat.Mode.QUADS,256,false,true,()->{},()->{});
        }
        static RenderType createRibbon() {
            return RenderType.create("sableseas_wind",DefaultVertexFormat.POSITION_COLOR,VertexFormat.Mode.QUADS,
                    32768,false,true,CompositeState.builder().setShaderState(POSITION_COLOR_SHADER)
                    .setCullState(NO_CULL).setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
        }
    }

    static void draw(RenderLevelStageEvent event,MultiBufferSource.BufferSource batch) {
        var stack=RenderSystem.getModelViewStack();
        stack.pushMatrix().mul(event.getModelViewMatrix());
        RenderSystem.applyModelViewMatrix();
        try {
            batch.endBatch();
        } finally {
            stack.popMatrix();
            RenderSystem.applyModelViewMatrix();
        }
    }
    private static boolean hidden(Minecraft mc) {
        return mc.player==null || mc.player.isUnderWater() ||
                mc.options.particles().get()==net.minecraft.client.ParticleStatus.MINIMAL;
    }
    public static void render(RenderLevelStageEvent e) {
        if(e.getStage()==RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS) collecting=true;
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        collecting=false;
        ambient(e);
        draw(e,gusts);
    }
    private static void ambient(RenderLevelStageEvent e) {
        var mc=Minecraft.getInstance();
        if(hidden(mc) || !mc.level.canSeeSky(mc.player.blockPosition().above(2))) return;
        var wind=Navigation.wind(mc.level,mc.player.blockPosition());
        double speed=Math.hypot(wind.x(),wind.z());
        if(speed<1) return;
        double time=(mc.level.getGameTime()+e.getPartialTick().getGameTimeDeltaPartialTick(false))/20.;
        var camera=e.getCamera().getPosition();
        var eye=mc.player.getEyePosition(e.getPartialTick().getGameTimeDeltaPartialTick(false)).subtract(camera);
        double dx=wind.x()/speed,dz=wind.z()/speed;
        var velocity=mc.player.getDeltaMovement();
        double bend=.16+Math.clamp(-(velocity.x*dx+velocity.z*dz)*1.8,0,.65);

        var vc=gusts.getBuffer(INK);
        double cycle=ambient.advance(time,Math.clamp(speed/20,.25,.85));
        int count=Quality.now().drops()<.25?4:9;
        for(int i=0;i<count;i++) {
            double phase=cycle+i*.618;
            double side=(i%2==0?1:-1)*(2+i*.95+Math.sin(i+Math.floor(phase)));
            double y=eye.y-.9+(i*7%11)*.45;
            double x=eye.x-dz*side,z=eye.z+dx*side;
            var start=BlockPos.containing(camera.x+x,camera.y+y,camera.z+z);
            if(!mc.level.isEmptyBlock(start) || !mc.level.canSeeSky(start)) continue;
            ribbon(vc,e.getPoseStack().last(),x,y,z,dx,dz,phase,17,bend,0);
        }

    }
    static void sail(RigEntity r,double time,PoseStack.Pose pose,RigMotion m) {
        var mc=Minecraft.getInstance();
        if(!collecting || hidden(mc) || r.opening<10 || r.getLevel().getBlockEntity(r.getBlockPos())!=r) return;
        var world=com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.localToWorld(r.getLevel(),r.getBlockPos().getCenter());
        var eye=mc.player.position();
        if((world==null?eye.distanceToSqr(r.getBlockPos().getCenter()):eye.distanceToSqr(world.x,world.y,world.z))>1024) return;
        var flow=new Vector3d(m.wind).rotateY(Math.toRadians(r.facing().toYRot()+m.angle));
        double speed=Math.hypot(flow.x,flow.z);
        if(speed<1) return;
        var vc=gusts.getBuffer(INK);
        double cycle=m.ribbons.advance(time,Math.clamp(speed/10,.38,1.4));
        for(int sign=-1;sign<=1;sign+=2) {
            double v=sign<0?.37:.68;
            double edge=r.width*(SailingMath.offset(r.cut,v,r.profile)+sign*.5*SailingMath.span(r.cut,v,r.profile));
            ribbon(vc,pose,edge,-v*r.height*r.opening/60.,.45,flow.x/speed,flow.z/speed,
                    cycle+sign*.21+r.getBlockPos().getY()*.17,6,flow.z<0?.68:.29,sign);
        }
    }
    static void ribbon(VertexConsumer vc,PoseStack.Pose p,double x,double y,double z,
                               double dx,double dz,double phase,double length,double bend,int edge) {
        double t=phase-Math.floor(phase);
        if(t>.84) return;
        double alpha=Math.sin(Math.PI*t/.84);
        double px=0,py=0,pz=0,pw=0;
        int pa=0;
        for(int i=0;i<=16;i++) {
            double u=i/16., d=(t/.84-.5)*length+(u-.5)*length*.36;
            double curl=Math.exp(-d*d*.55);
            double xx=x+dx*d+edge*curl*.85,zz=z+dz*d;
            double yy=y+bend*(Math.sin(d*1.45+phase)*.38+curl);
            // Fade close passes so a ribbon crossing the camera cannot fill the screen.
            double near=edge==0?Math.clamp((xx*xx+yy*yy+zz*zz-.64)/6,0,1):1;
            double w=(edge==0?.022:.032)*Math.sin(u*Math.PI);
            int a=(int)(near*alpha*(edge==0?104:135)*Math.sin(u*Math.PI));
            if(i>0) {
                vertex(vc,p,px,py-pw,pz,pa); vertex(vc,p,xx,yy-w,zz,a);
                vertex(vc,p,xx,yy+w,zz,a); vertex(vc,p,px,py+pw,pz,pa);
            }
            px=xx;py=yy;pz=zz;pw=w;pa=a;
        }
    }
    private static void vertex(VertexConsumer vc,PoseStack.Pose pose,double x,double y,double z,int a) {
        vc.addVertex(pose,(float)x,(float)y,(float)z).setColor(255,255,255,a);
    }
}
