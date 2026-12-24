package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;

/** Bernardo. Paddles with six legs under a ship that was never made for it. */
public final class HermitAnim extends Anim {
    public static final int SWIM=0,BROADSIDE=1,CRUSH=2,HIDE=3,SPIN=4,NAKED=5,SNIP=6,WAVE=7,DEATH=9;
    public static final int CRUSH_HIT=28,SNIP_HIT=16;
    /** Flag 0: the galleon is gone. */
    public static final int BARE=0;
    private final int ship=body.bone("ship"),head=body.bone("head"),abd=body.bone("abd"),abd2=body.bone("abd2"),mast=body.bone("mast"),mast2=body.bone("mast2"),flag=body.bone("flag");
    private final int[] stalk={body.bone("stalk_l"),body.bone("stalk_r")},ant={body.bone("ant_l"),body.bone("ant_r")},ant2={body.bone("ant2_l"),body.bone("ant2_r")},arm={body.bone("arm_l"),body.bone("arm_r")},elbow={body.bone("elbow_l"),body.bone("elbow_r")},claw={body.bone("claw_l"),body.bone("claw_r")},nip={body.bone("nip_l"),body.bone("nip_r")};
    private final int[][] leg=new int[6][3];
    public HermitAnim() {
        super("bernardo");
        for(int i=0;i<3;i++) for(int q=0;q<2;q++) { String s=i+(q==0?"_l":"_r"); leg[i*2+q][0]=body.bone("leg"+s); leg[i*2+q][1]=body.bone("shin"+s); leg[i*2+q][2]=body.bone("foot"+s); }
    }
    @Override public void pose(Rig r,Motion m) {
        float alive=1-m.dead,crush=m.in(CRUSH,8),c=m.time(CRUSH),hide=Math.max(m.in(HIDE,14),m.in(SPIN,14)),snip=m.in(SNIP,6),s=m.time(SNIP),wave=m.in(WAVE,14),side0=m.in(BROADSIDE,20),naked=m.in(NAKED,10);
        boolean bare=m.flag(BARE);
        r.root(m.yaw,m.pitch*.6f-3*crush+8*naked*sin(m.age*.6),m.roll+4*sin(m.age*.03)*alive);
        // Guns kick the whole ship.
        float kick=side0*sin(m.time(BROADSIDE)*.9)*Rig.hill(m.time(BROADSIDE),28,34,70,80);
        r.turn(ship,2*sin(m.age*.037)*alive,0,3*sin(m.age*.031)*alive+kick*2.4f+hide*4*sin(m.age*.2));
        r.move(ship,0,-3.6f*hide,2*hide);
        r.turn(mast,2*sin(m.age*.041)*alive,0,2.5f*sin(m.age*.036)*alive+kick*2);
        r.turn(mast2,2*sin(m.age*.044+1)*alive,0,2.5f*sin(m.age*.033+1)*alive);
        r.turn(flag,0,24*sin(m.age*.18),0);
        r.move(head,0,0,-7*hide);
        r.turn(head,3*sin(m.age*.05)*alive,-m.bend*4+8*sin(m.age*.018)*alive,0);
        r.turn(abd,bare?14*sin(m.age*.3):0,bare?18*sin(m.age*.24):0,0);
        r.turn(abd2,bare?-30+16*sin(m.age*.3-1):0,bare?20*sin(m.age*.24-1):0,0);
        for(int q=0;q<2;q++) {
            float side=q==0?1:-1,idle=sin(m.age*.05+q*1.4)*alive;
            r.turn(stalk[q],62*hide+7*sin(m.age*.047+q)*alive-6+34*m.dead,side*8*sin(m.age*.033+q),side*(6+4*sin(m.age*.039+q)));
            r.turn(ant[q],10*sin(m.age*.06+q)*alive-8,side*14*sin(m.age*.05+q)*alive,0);
            r.turn(ant2[q],14*sin(m.age*.06+q-1)*alive,side*16*sin(m.age*.05+q-1)*alive,0);
            float ax=-6+5*idle,ay=side*(4*idle),ex=4*idle,ey=side*(-4*idle),cx=6*idle,open=14+10*idle;
            if(q==0) {
                // The big hammer: up over the head, and down on the deck.
                float lift=crush*Rig.hill(c,2,20,23,26),hit=crush*Rig.hill(c,23,CRUSH_HIT,40,62);
                ax+=-74*lift+24*hit; ex+=-34*lift+6*hit; cx+=-20*lift+12*hit; open+=30*lift-20*hit; ay-=side*(20*hit);
                ax-=wave*66; ex-=wave*30; open+=wave*24*sin(m.age*.5);
            } else {
                float back=snip*Rig.hill(s,0,9,11,14),jab=snip*Rig.hill(s,11,SNIP_HIT,20,32);
                ax+=-20*back-10*jab; ey+=side*(-34*back+30*jab); ay+=side*(24*back-26*jab); open+=36*back-24*jab;
            }
            ax+=hide*16; ay-=side*hide*46; ey-=side*hide*52; ex+=hide*-6; ax+=26*m.dead;
            r.turn(arm[q],ax,ay,0); r.turn(elbow[q],ex,ey,0); r.turn(claw[q],cx,-side*hide*22,0);
            r.turn(nip[q],0,-side*open*(1-hide),0);
        }
        float run=(.5f+Math.min(1,m.speed*3)+naked)*alive*(1-hide);
        for(int i=0;i<6;i++) {
            float side=i%2==0?1:-1,p=m.stroke*(bare?1.5f:1)+i*1.05f+(i%2)*3.14f;
            r.turn(leg[i][0],0,side*16*sin(p)*run,side*(12*cos(p)*run-26*hide-16*m.dead));
            r.turn(leg[i][1],0,0,side*(-14*cos(p-.7)*run+58*hide+30*m.dead));
            r.turn(leg[i][2],0,side*8*sin(p-1)*run,side*(-12*cos(p-1.2)*run+44*hide+24*m.dead));
        }
    }
}
