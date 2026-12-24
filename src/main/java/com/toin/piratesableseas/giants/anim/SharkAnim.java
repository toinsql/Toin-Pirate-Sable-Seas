package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;

/** Tubarão-Constelação. The whole body is a slow pendulum. */
public final class SharkAnim extends Anim {
    public static final int SWIM=0,FEED=1,ROLL=2,POINT=3,DEATH=9;
    private final int head=body.bone("head"),jaw=body.bone("jaw"),fluke=body.bone("fluke"),dorsal=body.bone("dorsal");
    private final int[] tail=bones("t",0,3),fin={body.bone("fin_l"),body.bone("fin_r")},fin2={body.bone("fin2_l"),body.bone("fin2_r")},hip={body.bone("hip_l"),body.bone("hip_r")};
    public SharkAnim() { super("tubarao"); }
    @Override public void pose(Rig r,Motion m) {
        float alive=1-m.dead,s=m.stroke,feed=m.in(FEED,30),roll=m.in(ROLL,10)*Rig.smooth(0,70,m.time(ROLL))*360;
        r.root(m.yaw+sin(s)*2.4f*alive,m.pitch,m.roll-m.bend*7*alive+(m.act==ROLL?roll:0));
        float power=(.5f+Math.min(1,m.speed*2.4f)*.7f)*alive;
        r.turn(head,-m.dive*2-6*feed,-sin(s+.7)*3*power-m.bend*4,0);
        r.turn(jaw,2+2*sin(m.age*.04)*alive+feed*(22+4*sin(m.age*.09))+12*m.dead,0,0);
        for(int i=0;i<tail.length;i++) r.turn(tail[i],-m.dive*2.4f,sin(s-.6f-i*.62f)*(4+i*2.6f)*power+m.bend*4.2f,0);
        r.turn(fluke,0,sin(s-3.2)*15*power+m.bend*3,0);
        r.turn(dorsal,0,0,sin(s-1.2)*3*alive);
        for(int q=0;q<2;q++) {
            float side=q==0?1:-1,w=sin(m.age*.031+q*.8)*5*alive;
            r.turn(fin[q],-m.dive*8-4*side*m.bend,side*(6+w*.5f),side*(w-m.bend*side*6-8*m.dead));
            r.turn(fin2[q],0,0,side*(w*1.4f-4));
            r.turn(hip[q],0,0,side*w);
        }
    }
}
