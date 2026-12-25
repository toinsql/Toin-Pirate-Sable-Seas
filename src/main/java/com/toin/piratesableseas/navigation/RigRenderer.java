package com.toin.piratesableseas.navigation;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import com.toin.piratesableseas.client.Quality;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import java.util.WeakHashMap;
import org.joml.Vector3d;
import static com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.*;

public final class RigRenderer implements BlockEntityRenderer<RigEntity> {
    static final RenderType FABRIC = RenderType.entityCutoutNoCull(
            ResourceLocation.withDefaultNamespace("textures/block/white_wool.png"));
    private final WeakHashMap<RigEntity,RigLoom.Rope[]> clewlines=new WeakHashMap<>();
    private final WeakHashMap<RigEntity,ForeSail> alongship=new WeakHashMap<>();
    private final WeakHashMap<RigEntity,RigLoom.Sail> meshes = new WeakHashMap<>();
    private final WeakHashMap<RigEntity,RigMotion> motions=new WeakHashMap<>();
    private final WeakHashMap<RigEntity,RigLoom.Rope[]> lines=new WeakHashMap<>();

    public RigRenderer(BlockEntityRendererProvider.Context context) {}
    public static void reload() { CanvasTexture.clear(); }

    @Override public AABB getRenderBoundingBox(RigEntity r) {
        AABB box=new AABB(r.getBlockPos());
        if (r.offset!=null) {
            for(var guide:r.rigging.guides) box=box.minmax(new AABB(r.getBlockPos().offset(guide)));
            return box.minmax(new AABB(r.getBlockPos().offset(r.offset))).inflate(8);
        }
        if (r.kind.fitting() && !r.hasSail) return box.inflate(r.moor!=null ? Moorings.LONGEST+Moorings.BREAKING : r.kind==Rig.DAVIT ? 3 : 1);
        return r.hasSail || r.kind==Rig.PULLEY ? box.inflate(17) : box.inflate(r.kind==Rig.SWEEP?7:1);
    }
    @Override public int getViewDistance() { return 192; }

    private RigMotion motion(RigEntity r,double now) {
        var m=motions.computeIfAbsent(r,k->new RigMotion());
        m.update(r,now);
        return m;
    }

    @Override public void render(RigEntity r,float partial,PoseStack pose,MultiBufferSource source,int light,int overlay) {
        if (r.kind.fitting() && !r.kind.carrier()) {
            if (eye(r,pose,.5,.5,.5)>Quality.now().small() && r.kind!=Rig.BOLLARD) return;
            FittingRenderer.draw(this,r,partial,pose,source,light,overlay);
            return;
        }
        if (!r.hasSail && r.offset==null && r.kind!=Rig.WIND_CHICKEN && r.kind!=Rig.HELM
                && r.kind!=Rig.PULLEY && r.kind!=Rig.YARD && r.kind!=Rig.RUDDER && r.kind!=Rig.SWEEP) return;
        var vc=source.getBuffer(FABRIC);
        double now=(r.getLevel().getGameTime()+partial)/20.;
        pose.pushPose();
        pose.translate(.5,.5,.5);
        if (r.offset!=null) {
            rope(r,now,pose,vc,light);
            if(r.kind==Rig.SAIL_WINCH && SheetTool.endpoint(r) !=null) {
                var sail=SheetTool.endpoint(r);
                double a=(sail.foreAft()?sail.opening/60.:surface(sail,now,motion(sail,now)).opening)*6*Math.PI;
                pose.pushPose();
                pose.mulPose(Axis.YP.rotationDegrees(-r.facing().toYRot()));
                double x=.22*Math.cos(a),y=.22*Math.sin(a);
                segment(pose,vc,light,0,0,.34,x,y,.34,.05,0xd09c46);
                segment(pose,vc,light,x,y,.34,x,y,.49,.0625,0x5b321e);
                pose.popPose();
            }
        } else if (r.kind == Rig.PULLEY) {
            var pivot=r.guidePivot();
            if (pivot!=null) {
                double angle=motion(pivot,now).angle;
                var delta=RunningRigging.swing(r.getBlockPos().subtract(pivot.getBlockPos()),angle);
                pose.translate(delta.x,0,delta.z);
                pose.mulPose(Axis.YP.rotationDegrees((float)-angle));
            }
            for (var d:net.minecraft.core.Direction.Plane.HORIZONTAL) {
                var q=r.getBlockPos().relative(d);
                if (!r.getLevel().hasChunkAt(q)) continue;
                var state=r.getLevel().getBlockState(q);
                if (!state.is(Rig.YARD.block.get()) && !state.is(Rig.MAST_BAND.block.get())) continue;
                segment(pose,vc,light,0,.38,0,d.getStepX()*.85,0,d.getStepZ()*.85,.075,0x603d25);
                break;
            }
            pose.translate(-.5,-.5,-.5);
            var blocks=Minecraft.getInstance().getBlockRenderer();
            blocks.getModelRenderer().renderModel(pose.last(),source.getBuffer(RenderType.solid()),
                    r.getBlockState(),blocks.getBlockModel(r.getBlockState()),1,1,1,light,overlay);
        } else if (r.kind == Rig.WIND_CHICKEN) {
            var w = Navigation.wind(r.getLevel(),r.getBlockPos());
            var wind = new Vector3d(w.x(),0,w.z());
            var q = getOrientationFor(r.getLevel(),r.getBlockPos());
            if (q != null) q.transformInverse(wind);
            pose.mulPose(Axis.YP.rotation((float)Math.atan2(-wind.z,wind.x)));
            box(vc,pose.last(),light,0,.21,0,.45,.23,.12,0xc88932);
            box(vc,pose.last(),light,.18,.38,0,.2,.22,.15,0xffd472);
            box(vc,pose.last(),light,.32,.38,0,.10,.07,.08,0xe89226);
            box(vc,pose.last(),light,.16,.52,0,.13,.07,.08,0xb33920);
            box(vc,pose.last(),light,.22,.41,0,.04,.04,.16,0x34251d);
            box(vc,pose.last(),light,-.29,.31,0,.15,.25,.08,0x3e7770);
        } else {
            pose.mulPose(Axis.YP.rotationDegrees(-r.facing().toYRot()));
            if (r.kind==Rig.YARD) {
                for (int sign=-1; sign<=1; sign+=2) {
                    if(RigLayout.column(r.getLevel(),r.getBlockPos().above(sign)))
                        box(vc,pose.last(),light,0,sign*.26,0,.32,.52,.32,0x704326);
                    var mast=r.getBlockPos().relative(r.facing(),sign);
                    if (!RigLayout.column(r.getLevel(),mast)) continue;
                    box(vc,pose.last(),light,0,0,sign*.42,.23,.22,.84,0x704326);
                    box(vc,pose.last(),light,0,0,sign,.57,.25,.57,0x473731);
                    box(vc,pose.last(),light,0,0,sign*.22,.28,.26,.08,0xd29c52);
                }
            }
            if (r.kind == Rig.SWEEP) sweep(r,now,pose,vc,light);
            else if (r.kind == Rig.HELM) {
                pose.translate(0,.18,-.25);
                pose.mulPose(Axis.ZP.rotationDegrees(-r.angle*3));
                for (int i=0;i<12;i++) {
                    pose.mulPose(Axis.ZP.rotationDegrees(30));
                    box(vc,pose.last(),light,0,.4,0,.23,.064,.07,0x935529);
                    if (i%2==0) box(vc,pose.last(),light,0,.26,0,.05,.54,.05,0xd69347);
                }
                box(vc,pose.last(),light,0,0,0,.15,.15,.12,0xe9b552);
            } else if (r.kind==Rig.RUDDER) {
                blade(vc,pose.last(),light);
            } else if (r.foreAft()) {
                alongship.computeIfAbsent(r,k->new ForeSail()).draw(this,r,motion(r,now),now,pose,source,vc,light);
            } else if (r.hasSail) {
                var m=motion(r,now);
                pose.mulPose(Axis.YP.rotationDegrees((float)-m.angle));
                int span=r.measured ? r.visualLayout().span() : r.width;
                spar(vc,pose.last(),light,span);
                cloth(r,now,pose,source,light,m);
                if (r.stud>0) StudSail.draw(this,r,now,m.aboard ? r.pressure : 5,pose,source,light);
                WindTrails.sail(r,now,pose.last(),m);
            } else if (r.kind==Rig.YARD && !r.visualLayout().occupied()) {
                spar(vc,pose.last(),light,1);
            }
        }
        pose.popPose();
    }

    /** Drawn with the block's own origin in the middle and z pointing out over the water. */
    private void sweep(RigEntity r,double now,PoseStack pose,VertexConsumer vc,int light) {
        var world=localToWorld(r.getLevel(),r.getBlockPos().getCenter());
        double drop=Math.clamp((world==null?r.getBlockPos().getY()+.5:world.y)-r.getLevel().getSeaLevel()+.35,.4,4.8);
        // x points to the left of somebody who looks out over the oar. A blade in the water travels away from the bow.
        int way=r.stroke*(r.supportFacing().getCounterClockWise()==net.minecraft.core.Direction.from2DDataValue(r.angle)?1:-1);
        double a=2*Math.PI*((now*20)%Oars.STROKE)/Oars.STROKE;
        double reach=r.stroke==0?0:.62*Math.cos(a)*way,lift=r.stroke==0?.9:Math.max(-.1,-.55*Math.sin(a));
        double length=4.6,x=Math.sin(reach)*length,z=Math.cos(reach)*length,y=-drop+lift*1.3;
        // At rest the oar is tossed, out of the way of piers and of other ships.
        if(r.stroke==0) { z=1.5; y=4.3; }
        double in=-.34;
        segment(pose,vc,light,x*in,.12+Math.max(-.7,y*in*.6),z*in,x,y,z,.13,0x8f6338);
        segment(pose,vc,light,x*.8,y*.8+.02,z*.8,x,y,z,.24,0x9b6c3e);
        box(vc,pose.last(),light,x*.93,y*.93,z*.93,.09,.44,.6,0xa87848);
        box(vc,pose.last(),light,0,.06,0,.2,.3,.2,0x453833);
    }

    private void spar(VertexConsumer vc,PoseStack.Pose pose,int light,double span) {
        box(vc,pose,light,0,0,0,span,.19,.19,0x875231);
        box(vc,pose,light,0,.04,0,span,.09,.2,0xb07342);
        for(int k=-1;k<=1;k+=2) {
            box(vc,pose,light,k*(span*.5-.09),0,0,.11,.23,.23,0x453833);
            box(vc,pose,light,k*(span*.5-.025),0,0,.05,.21,.21,0xd29c52);
        }
        box(vc,pose,light,0,0,0,.33,.27,.27,0x473731);
    }

    private net.minecraft.world.phys.Vec3 guide(RigEntity r,net.minecraft.core.BlockPos offset,double now) {
        var base=net.minecraft.world.phys.Vec3.atLowerCornerOf(offset);
        var pos=r.getBlockPos().offset(offset);
        if (!(r.getLevel().getBlockEntity(pos) instanceof RigEntity pulley)) return base;
        var pivot=pulley.guidePivot();
        return pivot==null ? base : base.add(RunningRigging.swing(pos.subtract(pivot.getBlockPos()),motion(pivot,now).angle));
    }

    private void rope(RigEntity r,double now,PoseStack pose,VertexConsumer vc,int light) {
        var end=SheetTool.endpoint(r);
        if (end==null) return;
        var m=motion(r,now);
        var guides=r.rigging.guides;
        var spans=lines.computeIfAbsent(r,k->new RigLoom.Rope[RunningRigging.MAX_GUIDES+1]);
        var start=RunningRigging.start(r);
        var tip=RunningRigging.attachment(r,end,motion(end,now).angle);
        if (r.rigging.sheet && end.hasSail && !end.foreAft()) {
            var mesh=surface(end,now,motion(end,now));
            int k=mesh.corner(r.rigging.arm);
            tip=RunningRigging.tip(r,mesh.x[k],-mesh.y[k]-.07,.41+mesh.z[k],
                    Math.toRadians(end.facing().toYRot()+motion(end,now).angle));
        }
        double paid=r.rigging.line.paid;
        double run=r.rigging.distance(r,end);
        double slack=Math.clamp((paid-run)/Math.max(.1,run),.001,.09);
        boolean standing=end.kind==Rig.MAST_BAND;
        for(int j=0;j<=guides.length;j++) {
            var stop=j<guides.length ? guide(r,guides[j],now) : tip;
            if (spans[j]==null) spans[j]=new RigLoom.Rope();
            double far=eye(r,pose,(start.x+stop.x)*.5,(start.y+stop.y)*.5,(start.z+stop.z)*.5)-.5*start.distanceTo(stop);
            spans[j].hang(now,start.x,start.y,start.z,stop.x,stop.y,stop.z,standing?.002:slack,
                    m.gravity.x+.18*m.wind.x,m.gravity.y,m.gravity.z+.18*m.wind.z,
                    far<Quality.now().ropeMotion(),far,r.getLevel(),r.getBlockPos());
            line(pose,vc,light,spans[j],far,standing?.072:.052,standing?0x493933:0xab7948,standing?0x493933:0x865633);
            start=stop;
        }
    }

    /** How far the eye is from a point of this pose. Scenes that are not the world around the player count as close. */
    private static double eye(RigEntity r,PoseStack pose,double x,double y,double z) {
        return r.getLevel()==Minecraft.getInstance().level ? RigBrush.distance(pose.last(),x,y,z) : 0;
    }
    /** The sun looks from elsewhere, and so do the scenes of a book: they need every side. */
    static boolean whole(RigEntity r) {
        return r.getLevel()!=Minecraft.getInstance().level || com.toin.piratesableseas.client.IrisCompat.isShadowPass();
    }
    /** Thirds of a rope alternate between two colors until they are too small to tell apart. */
    private static void line(PoseStack pose,VertexConsumer vc,int light,RigLoom.Rope rope,double far,double thick,int rgb,int dark) {
        boolean shadow=com.toin.piratesableseas.client.IrisCompat.isShadowPass(),round=far<Quality.now().ropeRound() || shadow;
        int stride=shadow?3:far<Quality.now().ropeRound()*2?1:2;
        if(stride>1) rgb=dark=mix(rgb,dark);
        RigBrush.rope(vc,pose.last(),light,rope.x,rope.y,rope.z,rope.count,stride,thick,round,rgb,dark);
    }
    private static int mix(int rgb,int dark) {
        int c=0;
        for(int s=0;s<24;s+=8) c|=(2*(rgb>>s&255)+(dark>>s&255))/3<<s;
        return c;
    }

    void segment(PoseStack pose,VertexConsumer vc,int light,double x,double y,double z,
                         double bx,double by,double bz,double diameter,int color) {
        RigBrush.stick(vc,pose.last(),light,x,y,z,bx,by,bz,diameter,color);
    }

    private static int cells(double d2) {
        int most=Quality.now().cloth();
        if(most>=24) return d2<1024?24:d2<4096?16:d2<16384?8:4;
        return d2<(most>8?784:400)?most:d2<4096?8:4;
    }

    private RigLoom.Sail surface(RigEntity r,double now,RigMotion m) {
        var mesh=meshes.computeIfAbsent(r,k->new RigLoom.Sail());
        if (mesh.asked==now || !mesh.free()) return mesh;
        boolean first=mesh.asked!=mesh.asked;
        mesh.asked=now;
        mesh.rig(r.measured && RigLayout.column(r.getLevel(),r.getBlockPos().relative(r.facing())),
                Math.toRadians(m.angle),r.aback/(double)RigEntity.ABACK,r.portLead,r.starboardLead,r.portSheet,r.starboardSheet);
        var world=localToWorld(r.getLevel(),r.getBlockPos().getCenter());
        var camera=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double d=world==null ? camera.distanceToSqr(r.getBlockPos().getCenter()) : camera.distanceToSqr(world.x,world.y,world.z);
        double theta=Math.toRadians(r.facing().toYRot()+m.angle);
        var wind=new Vector3d(m.wind).rotateY(theta);
        var g=new Vector3d(m.gravity).rotateY(theta);
        double pressure=m.aboard ? r.pressure : wind.z;
        mesh.blow(now,cells(d),r.opening/60.,pressure,wind.x,r.width,r.height,1+.25*r.material,r.cut,r.profile,
                g.x,-g.y,g.z,r.getLevel().getRainLevel(0),(r.getBlockPos().asLong()&255)*.13);
        if(first) mesh.begin(); else mesh.ask();
        return mesh;
    }

    private void cloth(RigEntity r,double now,PoseStack pose,MultiBufferSource source,int light,RigMotion m) {
        var mesh=surface(r,now,m);
        int n=mesh.n;
        double offset=.41;
        var wood=source.getBuffer(FABRIC);
        double far=eye(r,pose,0,-.5*r.height,offset)-.5*r.width;
        for(int i=0;i<=n;i+=Math.max(1,n/8)) {
            segment(pose,wood,light,mesh.x[i],.045,0,mesh.x[i],-.07,offset,.04,0x8f673c);
        }
        var tackles=clewlines.computeIfAbsent(r,k->new RigLoom.Rope[]{new RigLoom.Rope(),new RigLoom.Rope()});
        int mast=RigLayout.column(r.getLevel(),r.getBlockPos().relative(r.facing()))?1:
                RigLayout.column(r.getLevel(),r.getBlockPos().relative(r.facing().getOpposite()))?-1:0;
        double yaw=Math.toRadians(m.angle);
        double theta=Math.toRadians(r.facing().toYRot()+m.angle);
        var g=new Vector3d(m.gravity).rotateY(theta);
        var wind=new Vector3d(m.wind).rotateY(theta);
        for(int i=0;i<=n;i+=n) {
            int side=i==0?-1:1;
            // Head earrings secure the upper corners to the yardarms.
            segment(pose,wood,light,mesh.x[i],-.07,offset,side*(r.width*.5-.08),0,0,.057,0xb48a54);
            int clew=mesh.corner(side);
            var line=tackles[i/n];
            // Bring each clew back through a block on the mast collar as the yard turns.
            double ax=mast*Math.sin(yaw)+side*.17, az=mast*Math.cos(yaw);
            line.hang(now,ax,-.14,az,mesh.x[clew],-mesh.y[clew]-.07,offset+mesh.z[clew],
                    .003+.032*mesh.opening,g.x+.12*wind.x,g.y,g.z+.12*wind.z,far<Quality.now().ropeMotion(),far,null,null);
            line(pose,wood,light,line,far,.045,0x946638,0x946638);
            int b=n*(n+1)+i;
            box(wood,pose.last(),light,mesh.x[b],-mesh.y[b]-.07,offset+mesh.z[b],.113,.113,.113,0x785133);
        }
        if (mesh.opening<.025) {
            for (int i=1;i<n;i+=Math.max(2,n/5)) {
                double x=mesh.x[i];
                segment(pose,wood,light,x,.08,0,x,-.04,.57,.047,0x694429);
                segment(pose,wood,light,x,-.04,.57,x,-.43,.54,.047,0x694429);
                segment(pose,wood,light,x,-.43,.54,x,-.34,.25,.047,0x694429);
                segment(pose,wood,light,x,-.34,.25,x,.08,0,.047,0x694429);
            }
        }
        // Both sides need outward normals. Preserve the mirrored print when there is no separate reverse.
        boolean all=whole(r);
        RigBrush.spread(pose.last(),n,mesh.x,mesh.y,mesh.z,mesh.nx,mesh.ny,mesh.nz,-1,-.07,offset);
        var front=source.getBuffer(canvas(r,false));
        RigBrush.face(front,light,n,false,1,false,all,i->shade(mesh,i,1));
        boolean shared=r.reverse.length==0;
        RigBrush.face(shared ? front : source.getBuffer(canvas(r,true)),light,n,true,-1,!shared,all,i->shade(mesh,i,-1));
    }
    private static int shade(RigLoom.Sail m,int i,int side) {
        return Math.clamp((int)(232+side*(28*m.nx[i]-36*m.ny[i])),155,255);
    }

    /** Looking a picture up by its content reads all of it, so each sail remembers its own. */
    private static final class Dress { RenderType type; byte[] art; int width,height,tint,fabric,damage,tear,baked; }
    private static final WeakHashMap<RigEntity,Dress[]> dresses=new WeakHashMap<>();
    static RenderType canvas(RigEntity r,boolean back) {
        var both=dresses.computeIfAbsent(r,k->new Dress[]{new Dress(),new Dress()});
        var d=both[back?1:0];
        var art=back?r.reverse:r.art;
        if(d.type==null || d.art!=art || d.width!=r.width || d.height!=r.height || d.tint!=r.color || d.fabric!=r.material
                || d.damage!=r.damage || d.tear!=r.tear || d.baked!=CanvasTexture.dropped) {
            d.type=CanvasTexture.get(r,art);
            d.art=art; d.width=r.width; d.height=r.height; d.tint=r.color; d.fabric=r.material; d.damage=r.damage; d.tear=r.tear;
            d.baked=CanvasTexture.dropped;
        }
        return d.type;
    }
    public static void blade(MultiBufferSource source,PoseStack.Pose pose,int light) { blade(source.getBuffer(FABRIC),pose,light); }
    private static void blade(VertexConsumer vc,PoseStack.Pose pose,int light) {
        box(vc,pose,light,0,0,0,.2,1,1,0x97653c);
        for(int sign:new int[]{-1,1}) box(vc,pose,light,0,sign*.32,0,.25,.1,1.015,0x514743);
    }
    public static void box(VertexConsumer vc,PoseStack.Pose pose,int light,double x,double y,double z,
                            double w,double h,double d,int color) {
        RigBrush.box(vc,pose,light,x,y,z,w*.5,0,0,0,h*.5,0,0,0,d*.5,color);
    }
}
