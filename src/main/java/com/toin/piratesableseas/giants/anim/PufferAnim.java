package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;

/** Baiacu-Balão. mem[0] is how full of air it is, with a spring behind it. */
public final class PufferAnim extends Anim {
    public static final int SWIM=0,PUFF=1,FLOAT=2,BLOW=3,DEATH=9;
    private static final float BIG=1.55f;
    private final int ball=body.bone("ball"),face=body.bone("face"),lip=body.bone("lip"),tail=body.bone("tail"),fan=body.bone("fan"),dors=body.bone("dors");
    private final int[] fin={body.bone("fin_l"),body.bone("fin_r")},eye={body.bone("eye_l"),body.bone("eye_r")};
    public PufferAnim() { super("baiacu"); }
    @Override public void step(Motion m) {
        if(m.mem==null) m.mem=new float[2];
        float want=m.act==PUFF || m.act==FLOAT?1:0;
        m.mem[1]=(m.mem[1]+(want-m.mem[0])*(want>0?.05f:.09f))*.86f;
        m.mem[0]+=m.mem[1];
    }
    public static float air(Motion m) { return m.mem==null?0:m.mem[0]; }
    @Override public void pose(Rig r,Motion m) {
        float alive=1-m.dead,s=m.stroke,air=air(m),wob=sin(m.age*.13)*.02f*air;
        r.root(m.yaw,m.pitch*(1-air*.7f)+m.in(FLOAT,30)*5*sin(m.age*.04),m.roll+m.in(FLOAT,30)*6*sin(m.age*.05)+m.dead*150);
        r.root().scale(BIG);
        r.size(ball,1+.92f*air+wob+.012f*sin(m.age*.08)*alive);
        r.move(face,0,.4f*air,6.7f*air+m.in(BLOW,3)*1.2f);
        r.size(face,1+.34f*air);
        r.move(tail,0,0,-5.4f*air);
        r.move(dors,0,4.6f*air,0);
        float power=(.5f+Math.min(1,m.speed*3))*alive;
        r.turn(tail,0,sin(s*1.6f)*16*power,0);
        r.turn(fan,0,sin(s*1.6f-1)*24*power,0);
        for(int q=0;q<2;q++) {
            float side=q==0?1:-1;
            r.move(fin[q],side*5.6f*air,0,0);
            r.turn(fin[q],0,side*20*sin(m.age*.5+q)*alive,side*(26*sin(m.age*(.34f+.4f*air)+q*.6f)*alive+10*air));
            // Panic: the eyes go everywhere.
            r.turn(eye[q],sin(m.age*(.05f+.3f*air)+q*2)*10*alive,side*sin(m.age*(.04f+.21f*air)+q)*14*alive,0);
        }
        r.turn(lip,8*sin(m.age*.12)*alive+m.in(BLOW,3)*26-10*air,0,0);
    }
}
