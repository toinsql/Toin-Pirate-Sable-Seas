package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;

/** The long ones. Joint after joint follows wherever the head went, on both sides, so a leap or a coil bends the whole body. */
abstract class EelAnim extends Anim {
    protected final int n,neck;
    protected final double seg;
    protected final int[] spine;
    protected final int head=body.bone("head"),jaw=body.bone("jaw");
    protected final float[] points;
    /** Width of the swimming wave, and how much of it stands up instead of going sideways. */
    protected float wave=2,upright;
    protected EelAnim(String name,int n,double seg,int neck) {
        super(name);
        this.n=n; this.seg=seg; this.neck=neck;
        spine=bones("s",0,n-1);
        points=new float[(n+1)*3];
    }
    /** Whether the body is in the air or on its way down, and shouldn't be pulled to the surface. */
    protected boolean loose(Motion m) { return false; }
    @Override public void step(Motion m) {
        if(m.track==null) {
            m.track=new double[(n+1)*3];
            double a=Math.toRadians(m.yaw);
            for(int i=0;i<=n;i++) { m.track[i*3]=m.x+Math.sin(a)*i*seg; m.track[i*3+1]=m.y; m.track[i*3+2]=m.z-Math.cos(a)*i*seg; }
        }
        var p=m.track;
        double jx=m.x-p[0],jy=m.y-p[1],jz=m.z-p[2];
        if(jx*jx+jy*jy+jz*jz>400) for(int i=0;i<=n;i++) { p[i*3]+=jx; p[i*3+1]+=jy; p[i*3+2]+=jz; }
        p[0]=m.x; p[1]=m.y; p[2]=m.z;
        drag(p,n+1,seg,.10);
        if(m.dead>0) {
            // Dead, it lies along the surface with a little sag, whatever it was doing when it died.
            for(int i=1;i<=n;i++) p[i*3+1]+=(m.y+.8*Math.sin(i*.5)-Math.min(2.5,i*.12)-p[i*3+1])*.05;
            return;
        }
        if(loose(m)) return;
        double floor=m.y+m.sea-2.6;
        for(int i=neck;i<=n;i++) p[i*3+1]+=(Math.min(floor,p[i*3+1]+.5)-p[i*3+1])*.07;
    }
    /** The line of the body in the water. */
    protected void lay(Rig r,Motion m) {
        float alive=1-m.dead,yaw=m.yaw*(float)(Math.PI/180),sx=cos(yaw),sz=sin(yaw);
        r.root(m.yaw,m.pitch,m.roll);
        for(int i=0;i<=n;i++) {
            float w=sin(m.stroke*.8-i*.42)*Math.min(1,i/8f)*wave*(.5f+Math.min(1,m.speed*1.6f))*alive;
            points[i*3]=(float)(m.track[i*3]-m.x)+sx*w*(1-upright);
            points[i*3+1]=(float)(m.track[i*3+1]-m.y)+w*upright+sin(m.stroke*.37-i*.31)*.4f*Math.min(1,i/8f)*alive;
            points[i*3+2]=(float)(m.track[i*3+2]-m.z)+sz*w*(1-upright);
        }
    }
    /** The front of the body leaves the water and may lunge. back and lunge go from 0 to 1. */
    protected void stand(Motion m,float rise,float back,float lunge,float high,float reachMost) {
        if(rise<=0) return;
        float alive=1-m.dead,yaw=m.yaw*(float)(Math.PI/180),fx=-sin(yaw),fz=cos(yaw),sx=fz,sz=-fx;
        float hx=points[0],hy=points[1],hz=points[2],bx=points[neck*3],by=points[neck*3+1],bz=points[neck*3+2],k9=high*.55f;
        float dx=m.aim.x-hx,dy=m.aim.y-hy,dz=m.aim.z-hz,d=(float)Math.sqrt(dx*dx+dy*dy+dz*dz)+1e-3f,reach=Math.min(d-2,reachMost);
        for(int i=0;i<=neck;i++) {
            float k=1-i/(float)neck,s2=sin(k*Math.PI),q=k*k,out=k*k9-s2*high*.38f*(1+back*.5f);
            float px=bx+fx*out,py=by+high*Rig.smooth(k*1.15f)+high*.13f*s2,pz=bz+fz*out;
            px-=fx*back*high*.35f*q; pz-=fz*back*high*.35f*q; py+=back*high*.18f*q;
            px+=dx/d*lunge*reach*q*1.4f; py+=(dy/d*reach-high*.3f)*lunge*q*1.2f; pz+=dz/d*lunge*reach*q*1.4f;
            float sway=sin(m.age*.045+k*2)*high*.075f*k*alive;
            px+=sx*sway; pz+=sz*sway;
            points[i*3]+=(px-points[i*3])*rise; points[i*3+1]+=(py-points[i*3+1])*rise; points[i*3+2]+=(pz-points[i*3+2])*rise;
        }
    }
    /** Bones along the line, and a head that looks at its prey as much as "look" says. */
    protected void place(Rig r,Motion m,float look,float nod,float tilt) {
        r.string(spine,points,m.act==9 || look>0?0:m.roll);
        var at=r.joint[spine[0]];
        float hx=points[0],hy=points[1],hz=points[2],ax=m.aim.x-hx,ay=m.aim.y-hy,az=m.aim.z-hz;
        float to=(float)Math.toDegrees(Math.atan2(-ax,az)),down=(float)-Math.toDegrees(Math.atan2(ay,Math.sqrt(ax*ax+az*az)));
        r.place(head).translation(at.m30(),at.m31(),at.m32())
                .rotateYXZ(Rig.rad(-(m.yaw+Rig.clamp(Rig.wrap(to-m.yaw),-70,70)*look)),Rig.rad(Rig.lerp(m.pitch,Rig.clamp(down,-40,60),look)+nod),Rig.rad(m.roll-m.bend*3+tilt));
    }
}
