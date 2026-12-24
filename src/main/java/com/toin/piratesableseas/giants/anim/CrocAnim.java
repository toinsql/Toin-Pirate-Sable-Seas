package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;

/** Cipactra. Nine mouths; the big one leads and the others chew on whatever stands on them. */
public final class CrocAnim extends Anim {
    public static final int SWIM=0,SNAP=1,ROLL=2,TAIL=3,LEAP=4,GAPE=5,WRITHE=6,DEATH=9;
    public static final int SNAP_HIT=20,TAIL_HIT=26;
    public static final String[] MOUTHS={"a_l","a_r","b_l","b_r","c","d","e"};
    private final int chest=body.bone("chest"),neck=body.bone("neck"),head=body.bone("head"),jaw=body.bone("jaw");
    private final int[] tail=bones("t",0,8),up=new int[7],dn=new int[7];
    private final int[][] leg=new int[4][3];
    public CrocAnim() {
        super("cipactra");
        for(int i=0;i<7;i++) { up[i]=body.bone("mu_"+MOUTHS[i]); dn[i]=body.bone("md_"+MOUTHS[i]); }
        for(int i=0;i<4;i++) { String s=i%2==0?"_l":"_r",n=i<2?"f":"h"; leg[i][0]=body.bone(n+"leg"+s); leg[i][1]=body.bone(n+"knee"+s); leg[i][2]=body.bone(n+"foot"+s); }
    }
    /** Flags 0..6: that mouth is shut for good. Flags 8..14: it is biting. */
    @Override public void pose(Rig r,Motion m) {
        float alive=1-m.dead,s=m.stroke,snap=m.in(SNAP,6),n=m.time(SNAP),roll=m.in(ROLL,8),o=m.time(ROLL),tl=m.in(TAIL,8),t=m.time(TAIL),gape=m.in(GAPE,16),wr=m.in(WRITHE,10);
        r.root(m.yaw+wr*8*sin(m.age*.4),m.pitch,m.roll+(m.act==ROLL?360*Rig.smooth(10,58,o):0)+wr*22*sin(m.age*.5));
        float power=(.35f+Math.min(1,m.speed*1.8f))*alive;
        float cock=snap*Rig.hill(n,0,13,16,20),lunge=snap*Rig.hill(n,15,SNAP_HIT,26,42);
        r.turn(chest,-m.dive*2-10*cock,-sin(s+1)*3*power,0);
        r.turn(neck,-12*cock+6*lunge-14*gape,-m.bend*4+sin(m.age*.02)*7*alive,0);
        r.turn(head,-14*cock+10*lunge-16*gape-4*m.dive,-m.bend*3+18*tl*Rig.hill(t,4,20,30,48),snap*16*sin(n*.4)*lunge);
        r.turn(jaw,3+3*sin(m.age*.04)*alive+snap*44*Rig.hill(n,4,13,SNAP_HIT,22)+gape*(46+3*sin(m.age*.2))+roll*10+wr*(16+14*sin(m.age*.9))+18*m.dead,0,0);
        float swing=tl*(Rig.hill(t,2,18,22,TAIL_HIT)*-15+Rig.hill(t,20,TAIL_HIT+2,36,56)*17);
        for(int i=0;i<9;i++) r.turn(tail[i],-m.dive*1.6f,sin(s-.4f-i*.5f)*(3+i*1.2f)*power+m.bend*3+swing*(.5f+i*.09f),0);
        for(int i=0;i<4;i++) {
            float side=i%2==0?1:-1,w=sin(m.age*.06+i*1.6),tuck=Math.min(1,m.speed*2.4f)*alive;
            r.turn(leg[i][0],40*tuck+10*w*alive,side*(-24*tuck),side*(-12*tuck+8*w*alive+10*m.dead));
            r.turn(leg[i][1],20*tuck,0,-side*(10*tuck)+side*6*w*alive);
            r.turn(leg[i][2],34*tuck+8*sin(m.age*.06+i*1.6-1)*alive,0,0);
        }
        for(int i=0;i<7;i++) {
            boolean shut=m.flag(i),bite=m.flag(8+i);
            float q=i<4?(i%2==0?1:-1):0,a=shut?-22:bite?26+30*sin(m.age*.95+i):5+7*sin(m.age*.055+i*1.7)*alive+18*wr*sin(m.age*.8+i);
            float ax=q==0?1:.68f,ay=-.73f*q;
            r.turn(up[i],a*ax,a*ay,0);
            r.turn(dn[i],-a*ax,-a*ay,0);
        }
    }
}
