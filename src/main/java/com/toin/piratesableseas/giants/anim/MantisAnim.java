package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;

/** Tamarutaca-Trovão. Everything about it is quick except the wait before the blow. */
public final class MantisAnim extends Anim {
    public static final int SWIM=0,REAR=1,JAB=2,THUNDER=3,FLURRY=4,DASH=5,STUCK=6,TAIL=7,DEATH=9;
    /** Tick at which each act lands its blow. */
    public static final int JAB_HIT=16,THUNDER_HIT=52,TAIL_HIT=26;
    /** Flags: a cracked hammer hangs. */
    public static final int CRACK_L=0,CRACK_R=1;
    private final int[] tail=bones("a",1,6);
    private final int front=body.bone("front"),head=body.bone("head"),fan=body.bone("fan");
    private final int[][] arm=new int[2][],leg=new int[2][],shin=new int[2][],oar=new int[2][];
    private final int[] eye=new int[2],gem=new int[2],scale=new int[2],whip=new int[2],whip2=new int[2],wing=new int[2];
    public MantisAnim() {
        super("tamarutaca");
        for(int q=0;q<2;q++) {
            var s=q==0?"_l":"_r";
            arm[q]=new int[]{body.bone("arm"+s),body.bone("fore"+s),body.bone("club"+s)};
            leg[q]=new int[]{body.bone("leg0"+s),body.bone("leg1"+s),body.bone("leg2"+s)};
            shin[q]=new int[]{body.bone("shin0"+s),body.bone("shin1"+s),body.bone("shin2"+s)};
            oar[q]=new int[5];
            for(int i=0;i<5;i++) oar[q][i]=body.bone("oar"+i+s);
            eye[q]=body.bone("eye"+s); gem[q]=body.bone("eyeb"+s); scale[q]=body.bone("scale"+s);
            whip[q]=body.bone("whip"+s); whip2[q]=body.bone("whip2"+s); wing[q]=body.bone("wing"+s);
        }
    }
    /** How far an arm has shot out, 0 folded to 1. The strike takes two ticks. */
    private static float shoot(float t,float hit) { return Rig.hill(t,hit-2.2f,hit,hit+5,hit+22); }

    @Override public void pose(Rig r,Motion m) {
        float alive=1-m.dead,s=m.stroke;
        float up=Math.max(Math.max(m.in(REAR,12),m.in(JAB,10)),Math.max(Math.max(m.in(THUNDER,14),m.in(FLURRY,10)),m.in(STUCK,10)));
        float dash=m.in(DASH,8),fling=m.in(TAIL,8),dead=m.in(DEATH,50);
        r.root(m.yaw,m.pitch,m.roll);
        // Out of the water the front half stands up like a cobra while the tail keeps it afloat.
        float sway=sin(m.age*.05)*2*alive;
        float jab=m.in(JAB,6)*shoot(m.time(JAB),JAB_HIT),thunder=m.in(THUNDER,8)*shoot(m.time(THUNDER),THUNDER_HIT);
        float charge=m.in(THUNDER,10)*Rig.hill(m.time(THUNDER),10,46,THUNDER_HIT-2,THUNDER_HIT);
        float ft=m.time(FLURRY),flurry=m.in(FLURRY,8);
        r.turn(front,-44*up+sway*up+12*thunder+7*jab-9*charge,m.bend*-2,sway*.6f*up);
        r.turn(head,34*up-6*thunder+3*charge,m.bend*-3+sway,0);
        for(int i=0;i<tail.length;i++) {
            float late=s-i*.5f;
            r.turn(tail[i],sin(late)*2.6f*alive*(1-up*.5f)+up*(i<3?-3:2.5f)-m.dive*3,m.bend*4.2f,0);
            float tt=m.time(TAIL);
            r.turn(tail[i],0,fling*(22*Rig.hill(tt,4,20,22,30)-30*Rig.hill(tt,21,TAIL_HIT,34,52)),0);
            r.turn(tail[i],dash*(-16*Rig.hill(m.time(DASH),0,6,10,14)+5*Rig.hill(m.time(DASH),11,15,26,34)),0,0);
            r.turn(tail[i],dead*(12+i*3),0,0);
        }
        r.turn(fan,sin(s-3)*8*alive,0,0);
        for(int q=0;q<2;q++) {
            float side=q==0?1:-1;
            boolean hurt=m.flag(q);
            r.turn(wing[q],0,-side*(8+6*sin(s-3)*alive+20*fling),0);
            float shot=q==0?jab:0;
            // The flurry alternates hands, one blow every six ticks.
            float beat=(ft-14-(q==0?0:6))%12;
            if(flurry>0 && ft>14 && ft<74 && beat>=0) shot=Math.max(shot,flurry*Rig.hill(beat,0,2,3,9));
            shot=Math.max(shot,thunder);
            if(hurt) shot=0;
            float idle=sin(m.age*.08+q*2)*2*alive;
            r.turn(arm[q][0],14*shot+18*charge+idle-6*up,side*(-7*shot),0);
            r.turn(arm[q][1],-150*shot-10*charge*(1-shot)+(hurt?52:0),0,0);
            r.turn(arm[q][2],150*shot+(hurt?30+4*sin(m.age*.11):0)+m.in(STUCK,6)*(q==0?8*sin(m.age*1.1):0),0,0);
            // Eyes look on their own, and both lock before a blow.
            float lock=Math.max(charge,up*.5f);
            r.turn(eye[q],(1-lock)*(12*sin(m.age*.043+q*1.9)),(1-lock)*(18*sin(m.age*.031+q*2.6)),side*(1-lock)*8*sin(m.age*.05+q));
            r.turn(gem[q],0,0,(1-lock)*side*22*sin(m.age*.037+q*1.1));
            r.turn(scale[q],8*sin(m.age*.06+q),side*(6*sin(m.age*.045+q)),0);
            r.turn(whip[q],10*sin(m.age*.07+q*1.4)*alive-16*up,side*8*sin(m.age*.05+q),0);
            r.turn(whip2[q],14*sin(m.age*.07-1+q*1.4)*alive,side*12*sin(m.age*.05-1+q),0);
            for(int i=0;i<3;i++) {
                float w=m.age*(.12f+m.speed*.5f)+i*2.1f+q*3.1f;
                r.turn(leg[q][i],0,side*sin(w)*14*alive,side*(-8*cos(w)*alive-dead*38+up*(i<2?20:0)));
                r.turn(shin[q][i],0,0,side*(8*cos(w-.8)*alive+dead*70));
            }
            for(int i=0;i<5;i++) r.turn(oar[q][i],30*sin(m.age*(.25f+m.speed*.6f)-i*.8f)*alive+dash*30,0,0);
        }
    }
}
