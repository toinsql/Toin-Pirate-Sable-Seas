package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;
import org.joml.Vector3f;

/** Náutilo-Torre. Swims backwards by squirting, and rocks like a bell. */
public final class NautilusAnim extends Anim {
    public static final int SWIM=0,HIDE=1,TRADE=2,DEATH=9;
    private final int hood=body.bone("hood"),inner=body.bone("body"),funnel=body.bone("funnel");
    private final int[] eye={body.bone("eye_l"),body.bone("eye_r")};
    private final int[][] arm=new int[10][];
    private final float[] line=new float[6*3];
    public NautilusAnim() { super("nautilo"); for(int i=0;i<10;i++) arm[i]=bones("k"+i+"_",0,4); }
    @Override public void pose(Rig r,Motion m) {
        float alive=1-m.dead,hide=Math.max(m.in(HIDE,10),0),trade=m.in(TRADE,16),rock=sin(m.stroke*.5f)*5*alive;
        r.root(m.yaw,m.pitch*.4f+rock+m.dead*70,m.roll+3*sin(m.age*.023)*alive);
        r.move(inner,0,0,-5.4f*hide);
        r.turn(hood,76*hide-6*trade-3*sin(m.age*.04)*alive+20*m.dead,0,0);
        r.turn(funnel,8*sin(m.stroke),12*sin(m.age*.03),0);
        for(int q=0;q<2;q++) { r.move(eye[q],(q==0?-1:1)*1.7f*hide,0,0); r.turn(eye[q],8*sin(m.age*.041+q),(q==0?1:-1)*12*sin(m.age*.029+q),0); }
        var base=r.settle(inner);
        for(int i=0;i<10;i++) {
            float w=(i+.5f)*(float)(Math.PI*2/10),cx=sin(w),cy=cos(w),v=sin(m.age*.05+i*1.3),reach=1-.82f*hide;
            float ox=cx*2.2f,oy=-.4f+cy*1.6f,oz=4.0f;
            for(int j=0;j<6;j++) {
                float t=j/5f;
                var p=new Vector3f(ox+cx*(2.2f*t+1.1f*v*t*t)*reach,oy+(cy*1.8f*t-3.4f*t*t+1.2f*sin(m.age*.06-j*.6+i)*t-trade*-4.2f*t*t)*reach,oz+(7.6f*t+trade*3.4f*t)*reach-3*m.dead*t).mulPosition(base);
                line[j*3]=p.x; line[j*3+1]=p.y; line[j*3+2]=p.z;
            }
            r.string(arm[i],line,0);
        }
    }
}
