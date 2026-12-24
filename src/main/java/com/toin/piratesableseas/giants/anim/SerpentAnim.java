package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;

/** Boiúna: a hundred and thirty blocks that follow wherever the head went. */
public final class SerpentAnim extends Anim {
    public static final int SWIM=0,RISE=1,STRIKE=2,GAZE=3,COIL=4,SWEEP=5,DIVE=6,DAZED=7,DEATH=9;
    public static final int N=38,STRIKE_HIT=30;
    public static final double SEG=3.2;
    /** Flags: each lantern once it is out, and the hood shut for the disguise. */
    public static final int EYE_L=0,EYE_R=1,SHIP=2;
    private final int[] spine=bones("s",0,N-1);
    private final int head=body.bone("head"),jaw=body.bone("jaw"),tongue=body.bone("tongue");
    private final int[] hood={body.bone("hood_l"),body.bone("hood_r")},hood2={body.bone("hood2_l"),body.bone("hood2_r")};
    private final float[] points=new float[(N+1)*3];
    public SerpentAnim() { super("boiuna"); }

    /** The neck stands out of the sea in this many joints. */
    private static final int NECK=9;

    @Override public void step(Motion m) {
        if(m.track==null) {
            m.track=new double[(N+1)*3];
            double a=Math.toRadians(m.yaw);
            for(int i=0;i<=N;i++) {
                m.track[i*3]=m.x+Math.sin(a)*i*SEG;
                m.track[i*3+1]=m.y;
                m.track[i*3+2]=m.z-Math.cos(a)*i*SEG;
            }
        }
        var p=m.track;
        // A jump further than any stroke is a teleport: bring the whole body along.
        double jx=m.x-p[0],jy=m.y-p[1],jz=m.z-p[2];
        if(jx*jx+jy*jy+jz*jz>400) for(int i=0;i<=N;i++) { p[i*3]+=jx; p[i*3+1]+=jy; p[i*3+2]+=jz; }
        p[0]=m.x; p[1]=m.y; p[2]=m.z;
        drag(p,N+1,SEG,.10);
        // Behind the neck it lies in the water, not under it and not over it.
        double floor=m.y+m.sea-2.2;
        for(int i=NECK;i<=N;i++) {
            double want=m.act==DIVE || m.dead>0?p[i*3+1]:Math.min(floor,p[i*3+1]+.5);
            p[i*3+1]+=(want-p[i*3+1])*.08;
        }
    }

    @Override public void pose(Rig r,Motion m) {
        float alive=1-m.dead,yaw=m.yaw*(float)(Math.PI/180);
        r.root(m.yaw,m.pitch,m.roll);
        float fx=-sin(yaw),fz=cos(yaw),sx=fz,sz=-fx;
        float rise=Math.max(Math.max(m.in(RISE,24),m.in(GAZE,20)),Math.max(m.in(STRIKE,16),m.in(DAZED,20)));
        float strike=m.in(STRIKE,10),st=m.time(STRIKE);
        float back=strike*Rig.hill(st,2,20,24,28),lunge=strike*Rig.hill(st,24,STRIKE_HIT,38,62);
        for(int i=0;i<=N;i++) {
            float x=(float)(m.track[i*3]-m.x),y=(float)(m.track[i*3+1]-m.y),z=(float)(m.track[i*3+2]-m.z);
            // Swimming wave, wider towards the tail.
            float w=sin(m.stroke*.8-i*.42)*Math.min(1,i/10f)*(1.1f+2.2f*Math.min(1,m.speed*1.6f))*alive;
            x+=sx*w; z+=sz*w;
            y+=sin(m.stroke*.37-i*.31)*.5f*Math.min(1,i/8f)*alive;
            points[i*3]=x; points[i*3+1]=y; points[i*3+2]=z;
        }
        // An S that lifts the head: the body leaves the water at the last joint of the neck.
        if(rise>0) {
            float hx=points[0],hy=points[1],hz=points[2],bx=points[NECK*3],by=points[NECK*3+1],bz=points[NECK*3+2];
            float dx=m.aim.x-hx,dy=m.aim.y-hy,dz=m.aim.z-hz,d=(float)Math.sqrt(dx*dx+dy*dy+dz*dz)+1e-3f;
            float reach=Math.min(d-2,15);
            for(int i=0;i<=NECK;i++) {
                float k=1-i/(float)NECK,s2=sin(k*Math.PI);
                float px=bx+fx*(k*9-s2*6.5f*(1+back*.5f)),py=by+17*Rig.smooth(k*1.15f)+2.2f*s2,pz=bz+fz*(k*9-s2*6.5f*(1+back*.5f));
                float q=k*k;
                px-=fx*back*6*q; pz-=fz*back*6*q; py+=back*3*q;
                px+=dx/d*lunge*reach*q*1.5f; py+=(dy/d*reach-5)*lunge*q*1.2f; pz+=dz/d*lunge*reach*q*1.5f;
                float sway=sin(m.age*.045+k*2)*1.3f*k*alive;
                px+=sx*sway; pz+=sz*sway;
                float o=rise;
                points[i*3]+=(px-points[i*3])*o; points[i*3+1]+=(py-points[i*3+1])*o; points[i*3+2]+=(pz-points[i*3+2])*o;
            }
        }
        r.string(spine,points,0);
        // The head looks at its prey when it stands, and ahead when it swims.
        var neck=r.joint[spine[0]];
        float hx=points[0],hy=points[1],hz=points[2];
        float ax=m.aim.x-hx,ay=m.aim.y-hy,az=m.aim.z-hz,al=(float)Math.sqrt(ax*ax+az*az);
        float look=(float)Math.toDegrees(Math.atan2(-ax,az)),down=(float)-Math.toDegrees(Math.atan2(ay,al));
        float dz0=m.in(DAZED,14);
        float lookYaw=m.yaw+Rig.clamp(Rig.wrap(look-m.yaw),-70,70)*rise,lookPitch=Rig.lerp(m.pitch,Rig.clamp(down,-35,60),rise);
        r.place(head).translation(neck.m30(),neck.m31(),neck.m32())
                .rotateYXZ(Rig.rad(-(lookYaw+dz0*24*sin(m.age*.12))),Rig.rad(lookPitch-22*back+dz0*(18+6*sin(m.age*.17))),Rig.rad(m.roll+dz0*14*sin(m.age*.1)-m.bend*3));
        float gaze=m.in(GAZE,18);
        float open=6+4*sin(m.age*.05)*alive+strike*(46*Rig.hill(st,18,25,STRIKE_HIT,34))+m.in(DAZED)*18+14*gaze+m.in(DEATH,30)*20+m.in(COIL)*12;
        r.turn(jaw,open,0,0);
        r.turn(tongue,10*sin(m.age*.33),14*sin(m.age*.21),0);
        // Hood: shut while swimming, a sail while standing, a wall while gazing.
        float wide=Rig.clamp(rise*.75f+gaze*.35f+back*.25f,0,1),still=1-m.in(DEATH,30);
        for(int q=0;q<2;q++) {
            float side=q==0?1:-1,flap=sin(m.age*.06+q)*3*wide;
            r.turn(hood[q],0,0,side*(-62+64*wide+flap)*still);
            r.turn(hood2[q],0,0,side*(-46+58*wide+flap*1.6f)*still);
        }
    }
    /** World position of a joint of the body, for whoever has to stay clear of it. */
    public static double[] joint(Motion m,int i) { return m.track==null?null:new double[]{m.track[i*3],m.track[i*3+1],m.track[i*3+2]}; }
}
