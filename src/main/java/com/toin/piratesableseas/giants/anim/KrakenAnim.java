package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;
import org.joml.*;
import org.joml.Math;

/** Krakhul. The body hides under the sea; the eight arms come up in a ring and each one does its own thing. */
public final class KrakenAnim extends Anim {
    public static final int LURK=0,RISE=1,SLAM=2,GRAB=3,EMBRACE=4,INK=5,DANCE=6,RECOIL=7,DEATH=9;
    public static final int ARMS=8,JOINTS=13,SLAM_HIT=30;
    /** Flags 0..7: that arm is out of the fight. Bits 8..10: the arm that acts. */
    public static int chosen(int flags) { return flags>>8&7; }
    private final int[][] arm=new int[ARMS][];
    private final int m1=body.bone("m1"),m2=body.bone("m2"),m3=body.bone("m3"),up=body.bone("beak_u"),low=body.bone("beak_d");
    private final int[] lid={body.bone("lid_l"),body.bone("lid_r")},eye={body.bone("eye_l"),body.bone("eye_r")},ear={body.bone("ear_l"),body.bone("ear_r")};
    private final float[] points=new float[JOINTS*3],fine=new float[33*3],run=new float[33];
    private final Vector3f a=new Vector3f(),b=new Vector3f(),c=new Vector3f(),d=new Vector3f(),e=new Vector3f(),aim=new Vector3f();
    public KrakenAnim() {
        super("krakhul");
        for(int i=0;i<ARMS;i++) arm[i]=bones("k"+i+"_",0,JOINTS-1);
    }
    public static float angle(int i) { return (i+.5f)*(float)(Math.PI*2/ARMS); }

    @Override public void pose(Rig r,Motion m) {
        float alive=1-m.dead,rise=Math.max(Math.max(m.in(RISE,34),m.in(SLAM,12)),Math.max(Math.max(m.in(GRAB,12),m.in(EMBRACE,24)),Math.max(m.in(DANCE,20),m.in(RECOIL,10))));
        float dance=m.in(DANCE,20),beat=sin(m.age*.42),hug=m.in(EMBRACE,24),ink=m.in(INK,8),dead=m.in(DEATH,60);
        r.root(m.yaw,m.pitch*(1-rise)+m.speed*34*(1-rise),m.roll);
        float breath=sin(m.age*.05);
        r.size(m1,1+.03f*breath*alive+.05f*ink*sin(m.time(INK)*.5));
        r.turn(m1,4*breath*alive+dance*9*beat,0,dance*12*sin(m.age*.21));
        r.turn(m2,3*sin(m.age*.05-.7)*alive-10*hug,0,dance*10*sin(m.age*.21-.6)+dead*18);
        r.turn(m3,4*sin(m.age*.05-1.4)*alive,0,dance*12*sin(m.age*.21-1.2)+dead*24);
        for(int q=0;q<2;q++) {
            float side=q==0?1:-1;
            r.turn(ear[q],0,side*(12*sin(m.age*.07-q*.4)*alive),side*(14*sin(m.age*.07)*alive+m.speed*20));
            // The eyelid drops when it squeezes less, and shuts for good at the end.
            float shut=.18f+.2f*(1-rise)+(sin(m.age*.021)>.985f?.8f:0)-hug*.3f+m.in(RECOIL,6)*.9f;
            r.turn(lid[q],Math.max(shut*(1-dead),dead)*46,0,0);
            r.turn(eye[q],8*sin(m.age*.03+q),side*10*sin(m.age*.023+q*2),0);
        }
        float bite=8+6*sin(m.age*.09)*alive+hug*(14+14*sin(m.age*.4));
        r.turn(up,-bite*.6f,0,0);
        r.turn(low,bite,0,0);
        int one=chosen(m.flags);
        var root=r.root();
        for(int i=0;i<ARMS;i++) {
            float w=angle(i),sx=sin(w),sz=cos(w),lag=i*1.7f;
            boolean off=m.flag(i);
            // Where it leaves the body, and out from there.
            a.set(sx*4.6f,-7.6f,sz*4.6f).mulPosition(root);
            e.set(sx,0,sz).mulDirection(root);
            float ex=e.x,ez=e.z,l=(float)Math.sqrt(ex*ex+ez*ez)+1e-4f;
            ex/=l; ez/=l;
            float wave=sin(m.age*.045+lag),wave2=sin(m.age*.061+lag*1.3);
            // Lurking: streaming behind, half open.
            b.set(a).add(ex*9,-7,ez*9);
            c.set(a).add(ex*(15+3*wave),-17-m.speed*14,ez*(15+3*wave));
            d.set(a).add(ex*(11+7*wave2)-ez*5*wave,-33-m.speed*14,ez*(11+7*wave2)+ex*5*wave);
            float sea=m.sea,k=off?0:rise*alive;
            if(k>0) {
                // Up out of the sea in a ring, swaying, a little towards the prey.
                float lean=(ex*m.aim.x+ez*m.aim.z)/((float)Math.sqrt(m.aim.x*m.aim.x+m.aim.z*m.aim.z)+1);
                float out=17+3*sin(i*2.3),tall=27+6*sin(i*1.9)+4*lean+dance*5*sin(m.age*.42+i*Math.PI);
                float bx=ex*(out-2),bz=ez*(out-2);
                aim.set(ex*(out-4+7*wave*(1-dance)+lean*9)-ez*(6*wave2+dance*9*beat),sea+tall,ez*(out-4+7*wave*(1-dance)+lean*9)+ex*(6*wave2+dance*9*beat));
                b.lerp(new Vector3f(bx*.9f,sea-13,bz*.9f),k);
                c.lerp(new Vector3f(bx*1.55f-ez*5*wave,sea+15,bz*1.55f+ex*5*wave),k);
                d.lerp(aim,k);
                if(i==one) act(m,ex,ez,sea,k);
                if(hug>0) {
                    // All of them over the rail at once.
                    float gx=m.mark.x+ex*-5,gy=m.mark.y+3+2*sin(m.age*.2+i),gz=m.mark.z+ez*-5;
                    c.lerp(new Vector3f(m.mark.x+ex*13,m.mark.y+17,m.mark.z+ez*13),hug*k);
                    d.lerp(new Vector3f(gx,gy,gz),hug*k);
                    b.lerp(new Vector3f(m.mark.x+ex*17,sea-6,m.mark.z+ez*17),hug*k);
                }
            } else if(off && alive>0) {
                // Hurt: it hangs and trails.
                c.set(a).add(ex*17,-6+1.5f*wave,ez*17);
                d.set(a).add(ex*30-ez*4*wave2,sea-3-a.y*0,ez*30+ex*4*wave2);
            }
            if(m.dead>0) {
                c.lerp(new Vector3f(a.x+ex*20,sea-3,a.z+ez*20),m.dead);
                d.lerp(new Vector3f(a.x+ex*38-ez*9,sea-1.4f+.5f*sin(m.age*.04+i),a.z+ez*38+ex*9),m.dead);
            }
            curve();
            r.string(arm[i],points,0);
        }
    }
    /** The arm that acts. */
    private void act(Motion m,float ex,float ez,float sea,float k) {
        float s=m.in(SLAM,8)*k,t=m.time(SLAM);
        if(s>0) {
            float back=s*Rig.hill(t,2,20,24,29),hit=s*Rig.hill(t,24,SLAM_HIT,44,66);
            d.lerp(new Vector3f(ex*8,sea+40,ez*8),back);
            c.lerp(new Vector3f(ex*20,sea+24,ez*20),back);
            float dx=m.aim.x-a.x,dz=m.aim.z-a.z,l=(float)Math.sqrt(dx*dx+dz*dz)+1e-3f;
            c.lerp(new Vector3f(a.x+dx*.62f,Math.max(sea,m.aim.y)+4.5f,a.z+dz*.62f),hit);
            d.lerp(new Vector3f(m.aim.x+dx/l*9,m.aim.y-.6f,m.aim.z+dz/l*9),hit);
        }
        float g=m.in(GRAB,8)*k,u=m.time(GRAB);
        if(g>0) {
            float reach=g*Rig.smooth(8,26,u),lift=g*Rig.smooth(30,48,u);
            c.lerp(new Vector3f(a.x+(m.mark.x-a.x)*.6f,Math.max(sea,m.mark.y)+12+8*lift,a.z+(m.mark.z-a.z)*.6f),reach);
            d.lerp(new Vector3f(m.mark.x,m.mark.y+1.5f+17*lift+2*sin(m.age*.5)*lift,m.mark.z),reach);
        }
    }
    /** Even joints along the curve a, b, c, d. The arm stretches a little to reach, like a real one. */
    private void curve() {
        int n=32;
        for(int i=0;i<=n;i++) {
            float t=i/(float)n,u=1-t,w0=u*u*u,w1=3*u*u*t,w2=3*u*t*t,w3=t*t*t;
            fine[i*3]=a.x*w0+b.x*w1+c.x*w2+d.x*w3;
            fine[i*3+1]=a.y*w0+b.y*w1+c.y*w2+d.y*w3;
            fine[i*3+2]=a.z*w0+b.z*w1+c.z*w2+d.z*w3;
            run[i]=i==0?0:run[i-1]+(float)Math.sqrt(sq(fine[i*3]-fine[i*3-3])+sq(fine[i*3+1]-fine[i*3-2])+sq(fine[i*3+2]-fine[i*3-1]));
        }
        for(int j=0,i=0;j<JOINTS;j++) {
            float want=run[n]*j/(JOINTS-1);
            while(i<n-1 && run[i+1]<want) i++;
            float f=(want-run[i])/Math.max(1e-5f,run[i+1]-run[i]);
            for(int k=0;k<3;k++) points[j*3+k]=fine[i*3+k]+(fine[i*3+3+k]-fine[i*3+k])*f;
        }
    }
    private static float sq(float v) { return v*v; }
}
