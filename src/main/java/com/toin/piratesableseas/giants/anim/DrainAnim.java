package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;
import org.joml.Vector3f;

/** Sorvedouro. Eight jaws around a hole, three rings of teeth that never agree on a direction, three tongues. */
public final class DrainAnim extends Anim {
    public static final int WAIT=0,SPIN=1,TONGUE=2,SPIT=3,CHEW=4,CHOKE=5,SHUT=6,DEATH=9;
    private final int throat=body.bone("throat"),gut=body.bone("gut"),foot=body.bone("foot");
    private final int[] p=bones("p",0,7),q=bones("q",0,7),e=bones("r",0,7),ring=bones("ring",1,3);
    private final int[][] tongue=new int[3][];
    private final float[] line=new float[8*3];
    public DrainAnim() { super("sorvedouro"); for(int i=0;i<3;i++) tongue[i]=bones("g"+i+"_",0,6); }
    @Override public void pose(Rig r,Motion m) {
        float alive=1-m.dead,spin=m.in(SPIN,40),spit=m.in(SPIT,8),st=m.time(SPIT),chew=m.in(CHEW,8),choke=m.in(CHOKE,8),shut=m.in(SHUT,18),reach=m.in(TONGUE,10)*Rig.hill(m.time(TONGUE),6,24,60,80);
        r.root(m.yaw,m.pitch*0+3*sin(m.age*.021)*alive,3*sin(m.age*.017)*alive);
        float gulp=sin(m.age*.12);
        r.size(throat,1+.03f*gulp*alive+.12f*spit*Rig.hill(st,6,22,26,34)+choke*.10f*sin(m.age*.9));
        r.turn(gut,3*sin(m.age*.03)*alive,0,3*sin(m.age*.026)*alive+choke*8*sin(m.age*.7));
        r.turn(foot,-3*sin(m.age*.03-.6)*alive,0,-3*sin(m.age*.026-.6)*alive);
        for(int i=0;i<3;i++) r.turn(ring[i],0,(i%2==0?1:-1)*(m.age*(.5f+2.6f*spin+3*chew)%360)*(alive>0?1:0),0);
        for(int i=0;i<8;i++) {
            double a=(i+.5)*2*Math.PI/8;
            // Positive leans outward
            float w=sin(m.age*.045+i*1.1)*4*alive,open=6+w+spin*(22+3*sin(m.age*.1+i))-chew*(26+20*sin(m.age*.35+(i%2)*Math.PI))-shut*46-spit*Rig.hill(st,4,20,24,28)*30+spit*Rig.hill(st,24,30,44,60)*20+choke*(16*sin(m.age*.8+i))+26*m.dead;
            float x=cos(a),z=-sin(a);
            r.turn(p[i],open*x,0,open*z);
            r.turn(q[i],open*.8f*x,0,open*.8f*z);
            r.turn(e[i],(open*.7f-6*sin(m.age*.06+i)*alive)*x,0,(open*.7f-6*sin(m.age*.06+i)*alive)*z);
        }
        var base=new org.joml.Matrix4f(r.settle(throat));
        for(int i=0;i<3;i++) {
            float w=i*2.094f+m.age*.004f,sx=sin(w),sz=cos(w),v=sin(m.age*.07+i*2);
            for(int j=0;j<8;j++) {
                float t=j/7f;
                // At rest they lick the rim; hunting, they go for the mark.
                var at=new Vector3f(sx*(2+7*t+3*v*t),-9+20*t+4*sin(t*3+m.age*.06+i)*t,sz*(2+7*t+3*v*t)).mulPosition(base);
                float k=reach*t;
                float gx=m.mark.x+sx*1.4f,gy=m.mark.y,gz=m.mark.z+sz*1.4f;
                at.lerp(new Vector3f(Rig.lerp(at.x,gx,t),Rig.lerp(at.y,gy,t)+7*sin(t*Math.PI),Rig.lerp(at.z,gz,t)),Math.min(1,reach*(.4f+t)));
                if(m.dead>0) at.y-=6*t*m.dead;
                line[j*3]=at.x; line[j*3+1]=at.y; line[j*3+2]=at.z;
            }
            r.string(tongue[i],line,0);
        }
    }
}
