package com.toin.piratesableseas.navigation;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** The moving pieces of the deck fittings. Everything that stands still is part of the block model. */
final class FittingRenderer {
    private static final Map<RigEntity,Swing> swings=new WeakHashMap<>();
    private static final Map<RigEntity,Boat> boats=new WeakHashMap<>();
    private static final class Swing { double angle,last=-1,phase; int stroke; double struck=-99; }
    private FittingRenderer() {}

    static void draw(RigRenderer on,RigEntity r,float partial,PoseStack pose,MultiBufferSource source,int light,int overlay) {
        double now=(r.getLevel().getGameTime()+partial)/20.;
        var swing=swings.computeIfAbsent(r,k->new Swing());
        double step=swing.last<0?0:Math.clamp(now-swing.last,0,.1);
        swing.last=now;
        switch(r.kind) {
            case BILGE_PUMP -> {
                // The handle rocks as long as somebody, or a shaft, works the pump.
                if(r.stroke!=0) swing.phase+=step*7.4;
                double goal=r.stroke!=0?Math.sin(swing.phase)*26:14;
                swing.angle+=(goal-swing.angle)*Math.min(1,step*14);
                start(r,pose);
                var vc=source.getBuffer(RigRenderer.FABRIC);
                double lift=Math.sin(Math.toRadians(swing.angle));
                pose.pushPose();
                pose.translate(0,.44,0);
                pose.mulPose(Axis.XP.rotationDegrees((float)swing.angle));
                RigRenderer.box(vc,pose.last(),light,0,.02,.3,.09,.09,.98,0x6d4527);
                RigRenderer.box(vc,pose.last(),light,0,.02,.76,.44,.08,.08,0x8a5a34);
                RigRenderer.box(vc,pose.last(),light,0,.02,.04,.14,.14,.12,0x3c3b40);
                pose.popPose();
                RigRenderer.box(vc,pose.last(),light,0,.3+.16*lift,-.14,.05,.42,.05,0xb8b8bd);
                pose.popPose();
            }
            case SHIP_BELL -> {
                if(r.stroke!=swing.stroke) { swing.stroke=r.stroke; swing.struck=now; }
                double since=now-swing.struck;
                double a=since<3?34*Math.exp(-1.5*since)*Math.sin(since*11):0;
                start(r,pose);
                var vc=source.getBuffer(RigRenderer.FABRIC);
                pose.translate(0,.34,0);
                pose.mulPose(Axis.XP.rotationDegrees((float)a));
                RigRenderer.box(vc,pose.last(),light,0,-.05,0,.12,.12,.12,0x9a6a1e);
                RigRenderer.box(vc,pose.last(),light,0,-.2,0,.28,.24,.28,0xe0a93a);
                RigRenderer.box(vc,pose.last(),light,0,-.37,0,.4,.12,.4,0xf0c257);
                pose.mulPose(Axis.XP.rotationDegrees((float)(-1.7*a)));
                RigRenderer.box(vc,pose.last(),light,0,-.36,0,.06,.24,.06,0x4a3a2a);
                RigRenderer.box(vc,pose.last(),light,0,-.56,0,.035,.2,.035,0xe8dcc0);
                pose.popPose();
            }
            case BINNACLE -> {
                // The card stays with the north of the world while the ship turns around it.
                double heading=CourseKeeper.heading(r.getLevel(),r.getBlockPos(),r.supportFacing());
                swing.angle+=net.minecraft.util.Mth.wrapDegrees(heading-swing.angle)*Math.min(1,step*5);
                if(step==0) swing.angle=heading;
                start(r,pose);
                var vc=source.getBuffer(RigRenderer.FABRIC);
                pose.translate(0,.325,0);
                int glow=LightTexture.pack(Math.max(9,LightTexture.block(light)),LightTexture.sky(light));
                pose.pushPose();
                pose.mulPose(Axis.YP.rotationDegrees((float)swing.angle));
                RigRenderer.box(vc,pose.last(),glow,0,0,0,.34,.01,.34,0xf3e7c8);
                RigRenderer.box(vc,pose.last(),glow,0,.008,-.09,.045,.012,.17,0xc23a28);
                RigRenderer.box(vc,pose.last(),glow,0,.008,.09,.045,.012,.17,0x2c2a30);
                pose.popPose();
                if(r.getBlockState().getValue(Fittings.ON)) {
                    pose.mulPose(Axis.YP.rotationDegrees((float)(heading-r.gauge)));
                    RigRenderer.box(vc,pose.last(),LightTexture.FULL_BRIGHT,0,.014,-.15,.03,.014,.07,0xffd25a);
                }
                pose.popPose();
            }
            case BOLLARD -> {
                if(!Moorings.leads(r)) return;
                var lead=Moorings.lead(r);
                if(lead==null) return;
                pose.pushPose();
                pose.translate(.5,.5,.5);
                rope(on,pose,source.getBuffer(RigRenderer.FABRIC),light,lead.x,lead.y,lead.z,r.slack);
                pose.popPose();
            }
            case DAVIT -> {
                if(r.stowed.isEmpty()) { boats.remove(r); return; }
                var boat=boats.get(r);
                if(boat==null || !r.stowed.is(boat.getDropItem())) boats.put(r,boat=Davits.boat(r.getLevel(),r.stowed));
                if(boat==null) return;
                start(r,pose);
                var vc=source.getBuffer(RigRenderer.FABRIC);
                double sway=Math.sin(now*1.1)*1.6;
                pose.translate(0,.62,-1.12);
                pose.mulPose(Axis.XP.rotationDegrees((float)sway));
                for(int side=-1;side<=1;side+=2) on.segment(pose,vc,light,side*.34,0,0,side*.62,-.62,0,.045,0xab7948);
                pose.translate(0,-1.02,0);
                Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(boat).render(boat,90,partial,pose,source,light);
                pose.popPose();
            }
            default -> {}
        }
    }
    /** Turns the pose so that the part faces north, with its centre at the origin. */
    private static void start(RigEntity r,PoseStack pose) {
        pose.pushPose();
        pose.translate(.5,.5,.5);
        pose.mulPose(Axis.YP.rotationDegrees(180-r.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot()));
    }
    /** Hangs between the bollards by as much as there is rope to spare. */
    private static void rope(RigRenderer on,PoseStack pose,VertexConsumer vc,int light,double x,double y,double z,double length) {
        double flat=Math.sqrt(x*x+y*y+z*z);
        double sag=length>flat?Math.min(3.2,Math.sqrt(Math.max(0,.375*flat*(length-flat)))):.02*flat;
        int n=Math.clamp((int)(flat*1.4),6,24);
        double ax=0,ay=0,az=0;
        for(int i=1;i<=n;i++) {
            double t=i/(double)n,bx=x*t,by=y*t-4*sag*t*(1-t),bz=z*t;
            on.segment(pose,vc,light,ax,ay,az,bx,by,bz,.085,i%2==0?0x9a7146:0xb98c58);
            ax=bx;ay=by;az=bz;
        }
        for(int k=0;k<3;k++) {
            RigRenderer.box(vc,pose.last(),light,0,-.16+.085*k,0,.44,.08,.44,k==1?0x9a7146:0xb98c58);
            pose.pushPose();
            pose.translate(x,y,z);
            RigRenderer.box(vc,pose.last(),light,0,-.16+.085*k,0,.44,.08,.44,k==1?0x9a7146:0xb98c58);
            pose.popPose();
        }
    }
}
