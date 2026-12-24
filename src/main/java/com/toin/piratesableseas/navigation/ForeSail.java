package com.toin.piratesableseas.navigation;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Vector3d;
import static com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.*;

/**
 * Canvas, spars and hoops of one fore-and-aft sail. The shape comes from ForeAft and one spring gives the belly, so a
 * fleet of small boats costs a few hundred vertices each and no cloth solver.
 */
final class ForeSail {
    private static final int MAX=17*17;
    private final double[] x=new double[MAX],y=new double[MAX],z=new double[MAX],nx=new double[MAX],ny=new double[MAX],nz=new double[MAX];
    private final Vector3d p=new Vector3d(),q=new Vector3d(),side=new Vector3d(),wind=new Vector3d();
    private int n;
    private double last=Double.NaN,belly,speed,shake,opening;
    private long looked=Long.MIN_VALUE;
    private RigFit.Stay stay;

    private void solve(RigEntity r,RigMotion m,double now,int cells) {
        var sail=r.kindOfSail();
        n=cells;
        double dt=now-last;
        boolean fresh=!(dt>=0 && dt<.5);
        if(fresh) { dt=0; opening=r.opening/60.; }
        last=now;
        opening+=(r.opening/60.-opening)*(1-Math.exp(-dt*9));
        if(Math.abs(opening-r.opening/60.)<.002) opening=r.opening/60.;
        ForeAft.normal(m.angle,side);
        wind.set(m.wind).rotateY(Math.toRadians(r.facing().toYRot()));
        double flow=wind.dot(side),breeze=wind.length();
        double full=sail.camber*r.width*Math.signum(flow)*(.3+.7*Math.min(1,Math.abs(flow)/7));
        double slack=Math.clamp((1.7-Math.abs(flow))/1.7,0,1);
        full*=1-slack;
        shake+=((slack*Math.min(1,breeze/5))-shake)*(1-Math.exp(-dt*5));
        // A gust snaps the canvas full and it rings once or twice before it settles.
        for(double left=dt;left>1e-6;left-=.02) {
            double h=Math.min(.02,left);
            speed+=h*((full-belly)*70-speed*7.5);
            belly+=h*speed;
        }
        if(fresh) { belly=full; speed=0; shake=slack; }
        double seed=(r.getBlockPos().asLong()&255)*.21;
        double loose=.35+.65*opening;
        for(int j=0;j<=n;j++) {
            double v=j/(double)n;
            sail.point(r.width,r.height,r.rake,m.angle,opening,0,v,p);
            sail.point(r.width,r.height,r.rake,m.angle,opening,1,v,q);
            double chord=Math.min(1.1,p.distance(q)/r.width);
            for(int i=0;i<=n;i++) {
                double u=i/(double)n;
                int k=j*(n+1)+i;
                sail.point(r.width,r.height,r.rake,m.angle,opening,u,v,p);
                double deep=Math.sin(Math.PI*Math.pow(u,.76))*Math.sin(Math.PI*(.02+.84*v))*chord;
                double push=belly*loose*(deep+.55*u*(1-v)*Math.min(1,chord+.3));
                double flap=r.width*u*(.35+.65*v)*(shake*.13*Math.sin(now*12.5-u*7+v*4+seed)+.006*Math.min(1,breeze/7)*Math.sin(now*7-u*9+v*6+seed));
                push+=flap*opening;
                x[k]=p.x+side.x*push; y[k]=p.y-.05*shake*opening*Math.abs(Math.sin(now*9+u*5+seed))*u; z[k]=p.z+side.z*push;
            }
        }
        for(int j=0;j<=n;j++) for(int i=0;i<=n;i++) {
            int k=j*(n+1)+i,l=i==0?k:k-1,o=i==n?k:k+1,t=j==0?k:k-n-1,b=j==n?k:k+n+1;
            double ax=x[o]-x[l],ay=y[o]-y[l],az=z[o]-z[l],bx=x[b]-x[t],by=y[b]-y[t],bz=z[b]-z[t];
            double a=ay*bz-az*by,d=az*bx-ax*bz,c=ax*by-ay*bx,len=Math.sqrt(a*a+d*d+c*c);
            // Where the head comes to a point the row has no width and borrows the plane of the boom.
            if(len<1e-7) { nx[k]=side.x; ny[k]=0; nz[k]=side.z; }
            else { nx[k]=a/len; ny[k]=d/len; nz[k]=c/len; }
        }
    }

    void draw(RigRenderer renderer,RigEntity r,RigMotion m,double now,PoseStack pose,MultiBufferSource source,VertexConsumer wood,int light) {
        var world=localToWorld(r.getLevel(),r.getBlockPos().getCenter());
        var camera=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double d=world==null?camera.distanceToSqr(r.getBlockPos().getCenter()):camera.distanceToSqr(world.x,world.y,world.z);
        solve(r,m,now,d<1024?16:d<4096?10:d<16384?6:3);
        boolean near=d<4096;
        spars(renderer,r,m,pose,wood,light,near);
        if(opening<.03) {
            stowed(renderer,r,pose,wood,light);
            return;
        }
        boolean shared=r.reverse.length==0;
        var front=source.getBuffer(CanvasTexture.get(r,r.art));
        face(front,pose.last(),light,false,false);
        face(shared?front:source.getBuffer(CanvasTexture.get(r,r.reverse)),pose.last(),light,true,!shared);
        if(near && r.kindOfSail()==ForeAft.JUNK) {
            var bamboo=source.getBuffer(RigRenderer.FABRIC);
            for(int k=1;k<=5;k++) {
                int j=Math.round(k*n/6f);
                for(int i=0;i<n;i++) rod(renderer,pose,bamboo,light,j*(n+1)+i,j*(n+1)+i+1,.085,0x9a7434);
            }
        }
    }
    private void rod(RigRenderer renderer,PoseStack pose,VertexConsumer vc,int light,int a,int b,double thick,int color) {
        renderer.segment(pose,vc,light,x[a],y[a],z[a],x[b],y[b],z[b],thick,color);
    }
    private void spars(RigRenderer renderer,RigEntity r,RigMotion m,PoseStack pose,VertexConsumer vc,int light,boolean near) {
        var sail=r.kindOfSail();
        for(int k=0;k<2;k++) {
            var s=sail.spar(k,r.width,r.height,r.rake,opening);
            if(s==null) continue;
            sail.swing(s[0],s[1],r.rake,m.angle,p);
            sail.swing(s[2],s[3],r.rake,m.angle,q);
            double thick=k==1?.19:sail==ForeAft.SPRIT?.12:.17;
            renderer.segment(pose,vc,light,p.x,p.y,p.z,q.x,q.y,q.z,thick,k==1?0x875231:0x7a4a2b);
            if(!near) continue;
            // Iron at both ends.
            for(int e=0;e<2;e++) {
                double t=e==0?.012:.988;
                RigRenderer.box(vc,pose.last(),light,p.x+(q.x-p.x)*t,p.y+(q.y-p.y)*t,p.z+(q.z-p.z)*t,thick+.05,thick+.05,thick+.05,0x453833);
            }
            if(k==1 && !sail.stay) renderer.segment(pose,vc,light,0,.25,0,q.x,q.y+.08,q.z,.035,0x8a6a42);
        }
        if(sail==ForeAft.CLAW) for(int edge=0;edge<2;edge++) for(int i=0;i<n;i++)
            rod(renderer,pose,vc,light,edge*n*(n+1)+i,edge*n*(n+1)+i+1,.15,0x7a4a2b);
        if(sail.stay) {
            long tick=r.getLevel().getGameTime();
            if(tick-looked>=40 || tick<looked) { looked=tick; stay=RigFit.stay(r.getLevel(),r.getBlockPos(),r.facing().getOpposite()); }
            double rise=stay==null?r.height+.6:stay.rise();
            renderer.segment(pose,vc,light,0,.1,0,0,rise,-r.rake*rise,.05,0x4a3a2f);
        } else if(near && (sail==ForeAft.GAFF || sail==ForeAft.BERMUDA || sail==ForeAft.SPRIT)) {
            // Hoops slide on the mast and carry the luff.
            int rings=Math.max(2,Math.min(n,r.height));
            for(int i=0;i<=rings;i++) {
                int k=Math.round(i*n/(float)rings)*(n+1);
                RigRenderer.box(vc,pose.last(),light,0,y[k],0,.60,.07,.60,0xa97b45);
            }
        } else if(near) RigRenderer.box(vc,pose.last(),light,0,0,0,.64,.2,.64,0x473731);
    }
    /** Taken in, the canvas is a long roll with gaskets around it. */
    private void stowed(RigRenderer renderer,RigEntity r,PoseStack pose,VertexConsumer vc,int light) {
        int row=r.kindOfSail().brail?0:n,step=Math.max(1,n/4);
        for(int i=0;i<n;i+=step) {
            int a=row*(n+1)+i,b=row*(n+1)+Math.min(n,i+step);
            double lift=r.kindOfSail().brail?-.12:.1;
            renderer.segment(pose,vc,light,x[a],y[a]+lift,z[a],x[b],y[b]+lift,z[b],.31,r.color);
            renderer.segment(pose,vc,light,(x[a]+x[b])/2,y[a]/2+y[b]/2+lift-.19,(z[a]+z[b])/2,(x[a]+x[b])/2,y[a]/2+y[b]/2+lift+.19,(z[a]+z[b])/2,.37,0x694429);
        }
    }
    private void face(VertexConsumer vc,PoseStack.Pose pose,int light,boolean back,boolean flip) {
        int w=n+1;
        for(int j=0;j<n;j++) for(int i=0;i<n;i++) {
            int a=j*w+i,b=a+w,c=b+1,e=a+1;
            int way=back?-1:1;
            put(vc,pose,light,a,way,flip); put(vc,pose,light,back?b:e,way,flip); put(vc,pose,light,c,way,flip); put(vc,pose,light,back?e:b,way,flip);
        }
    }
    private void put(VertexConsumer vc,PoseStack.Pose pose,int light,int k,int way,boolean flip) {
        double u=k%(n+1)/(double)n,v=k/(n+1)/(double)n;
        int shade=Math.clamp((int)(230+way*(24*nx[k]+34*ny[k])),158,255);
        vc.addVertex(pose,(float)x[k],(float)y[k],(float)z[k]).setColor(shade,shade,shade,254).setUv((float)(flip?1-u:u),(float)v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose,(float)nx[k]*way,(float)ny[k]*way,(float)nz[k]*way);
    }
}
