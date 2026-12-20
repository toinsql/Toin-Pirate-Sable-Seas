package com.toin.piratesableseas.navigation;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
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
    private static final RenderType FABRIC = RenderType.entityCutoutNoCull(
            ResourceLocation.withDefaultNamespace("textures/block/white_wool.png"));
    private final WeakHashMap<RigEntity,CanvasMesh> meshes = new WeakHashMap<>();
    public RigRenderer(BlockEntityRendererProvider.Context context) {}

    @Override public AABB getRenderBoundingBox(RigEntity r) {
        AABB box = new AABB(r.getBlockPos());
        if (r.offset != null) return box.minmax(box.move(r.offset)).inflate(2);
        return r.hasSail ? box.inflate(13) : box.inflate(1);
    }
    @Override public int getViewDistance() { return 192; }

    @Override public void render(RigEntity r,float partial,PoseStack pose,MultiBufferSource source,int light,int overlay) {
        if (!r.hasSail && r.offset == null && r.kind != Rig.WIND_CHICKEN && r.kind != Rig.HELM) return;
        var vc = source.getBuffer(FABRIC);
        pose.pushPose();
        pose.translate(.5,.5,.5);
        if (r.offset != null) {
            var end = SheetTool.endpoint(r);
            if (end == null) { pose.popPose(); return; }
            double sag = 2.0/(1+Math.abs(end.pressure)*end.opening/300.);
            double arm = r.kind==Rig.CLEAT ? end.width*.5 : 0;
            double angle = Math.toRadians(end.facing().toYRot()+end.angle);
            double x = r.offset.getX()+arm*Math.cos(angle);
            double z = r.offset.getZ()+arm*Math.sin(angle);
            double y = r.offset.getY();
            for (int i=0;i<20;i++) {
                double t=(i+.5)/20.;
                double dy=y-sag*(1-2*t);
                double length=Math.sqrt(x*x+dy*dy+z*z);
                if (length < 1e-4) continue;
                pose.pushPose();
                pose.translate(t*x,t*y-sag*t*(1-t),t*z);
                pose.mulPose(new org.joml.Quaternionf().rotationTo(0,1,0,(float)x,(float)dy,(float)z));
                box(vc,pose.last(),light,0,0,0,.052,length/20+.01,.052,0x986335);
                pose.popPose();
            }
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
            if (r.kind == Rig.HELM) {
                pose.translate(0,.18,-.25);
                pose.mulPose(Axis.ZP.rotationDegrees(-r.angle*3));
                for (int i=0;i<12;i++) {
                    pose.mulPose(Axis.ZP.rotationDegrees(30));
                    box(vc,pose.last(),light,0,.4,0,.23,.064,.07,0x935529);
                    if (i%2==0) box(vc,pose.last(),light,0,.26,0,.05,.54,.05,0xd69347);
                }
                box(vc,pose.last(),light,0,0,0,.15,.15,.12,0xe9b552);
            } else {
                pose.mulPose(Axis.YP.rotationDegrees(-r.angle));
                box(vc,pose.last(),light,0,0,0,r.width+.3,.13,.13,0x704426);
                cloth(r,partial,pose.last(),vc,light);
            }
        }
        pose.popPose();
    }

    private void cloth(RigEntity r,float partial,PoseStack.Pose pose,VertexConsumer vc,int light) {
        var world = localToWorld(r.getLevel(),r.getBlockPos().getCenter());
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double d = world == null ? camera.distanceToSqr(r.getBlockPos().getCenter()) : camera.distanceToSqr(world.x,world.y,world.z);
        int n = d < 1024 ? 24 : d < 4096 ? 16 : d < 16384 ? 8 : 4;
        var mesh = meshes.computeIfAbsent(r,k -> new CanvasMesh());
        var wind = Navigation.wind(r.getLevel(),r.getBlockPos());
        double theta = Math.toRadians(r.facing().toYRot()+r.angle);
        double pressure = getOrientationFor(r.getLevel(),r.getBlockPos()) == null
                ? wind.z()*Math.cos(theta)-wind.x()*Math.sin(theta) : r.pressure;
        mesh.update((r.getLevel().getGameTime()+partial)/20.,n,r.opening/60.,pressure,r.height,1+.2*r.material);
        for (int y=0;y<n;y++) for (int x=0;x<n;x++) {
            if (mesh.opening>.2 && (x*73+y*17+x*y*5)%101 < r.damage*6) continue;
            int color = r.color;
            if (r.art.length==3072) {
                int i=3*((y*32/n)*32+x*32/n);
                color = (r.art[i]&255)<<16 | (r.art[i+1]&255)<<8 | (r.art[i+2]&255);
            }
            boolean trim = x==0 || x==n-1 || y==0 || y==n-1;
            double dx = (mesh.z(x+1,y)-mesh.z(x,y))*n/r.width;
            double dy = (mesh.z(x,y+1)-mesh.z(x,y))*n/r.height;
            double shade = .95 + .22*dx - .32*dy + .045*Math.sin(x*12*Math.PI/n);
            color = shade(trim ? 0xb6844d : color,shade);
            corner(vc,pose,light,r,mesh,n,x,y,color);
            corner(vc,pose,light,r,mesh,n,x,y+1,color);
            corner(vc,pose,light,r,mesh,n,x+1,y+1,color);
            corner(vc,pose,light,r,mesh,n,x+1,y,color);
        }
    }
    private static int shade(int c,double factor) {
        factor = Math.clamp(factor,.55,1.2);
        return Math.min(255,(int)((c>>16&255)*factor))<<16
                | Math.min(255,(int)((c>>8&255)*factor))<<8
                | Math.min(255,(int)((c&255)*factor));
    }
    private static void corner(VertexConsumer vc,PoseStack.Pose p,int light,RigEntity r,CanvasMesh mesh,int n,int x,int y,int color) {
        double v=(double)y/n, u=(double)x/n;
        double width = SailingMath.span(r.cut,v*mesh.opening,r.profile);
        double offset = r.cut==1 || r.cut==2 ? (width-1)/2 : 0;
        double fold = (1-mesh.opening)*.07*Math.sin(v*21);
        double seam = .026*Math.sin(12*Math.PI*u) * mesh.opening * Math.sin(v*Math.PI);
        vertex(vc,p,light,((u-.5)*width+offset)*r.width,-v*(.26+mesh.opening*(r.height-.26)),
                .14+mesh.z(x,y)+fold+seam,color,(x%4)*.125f,(y%4)*.125f);
    }
    private static void vertex(VertexConsumer vc,PoseStack.Pose p,int light,double x,double y,double z,int rgb,float u,float v) {
        vc.addVertex(p,(float)x,(float)y,(float)z).setColor(0xff000000|rgb).setUv(u,v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p,0,0,1);
    }
    private static final int[] FACES = {0,2,3,1,4,5,7,6,0,4,6,2,1,3,7,5,0,1,5,4,2,6,7,3};
    private static void box(VertexConsumer vc,PoseStack.Pose pose,int light,double x,double y,double z,
                            double w,double h,double d,int color) {
        for (int i=0;i<FACES.length;i++) {
            int b=FACES[i];
            vertex(vc,pose,light,x+((b&1)-.5)*w,y+(((b>>1)&1)-.5)*h,z+((b>>2)-.5)*d,
                    color,(i>>1)&1,(i^(i>>1))&1);
        }
    }
}
