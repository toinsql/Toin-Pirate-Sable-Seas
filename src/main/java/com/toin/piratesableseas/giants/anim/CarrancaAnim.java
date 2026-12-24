package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;

/** Carranca-Rei. Everything it does goes through that jaw. */
public final class CarrancaAnim extends EelAnim {
    public static final int SWIM=0,RISE=1,BITE=2,CHEW=3,ROAR=4,CHARGE=5,CRACKED=6,BOW=7,DEATH=9;
    public static final int BITE_HIT=30;
    private final int mask=body.bone("mask"),chin=body.bone("chin");
    private final int[] mane=bones("mane",0,8),fin={body.bone("fin_l"),body.bone("fin_r")},fin2={body.bone("fin2_l"),body.bone("fin2_r")},ear={body.bone("ear_l"),body.bone("ear_r")};
    public CarrancaAnim() { super("carranca",24,5,7); wave=2.6f; }
    @Override protected boolean loose(Motion m) { return m.dead>0; }
    @Override public void pose(Rig r,Motion m) {
        float alive=1-m.dead,rise=Math.max(Math.max(m.in(RISE,26),m.in(ROAR,20)),Math.max(Math.max(m.in(BITE,18),m.in(CHEW,14)),Math.max(m.in(CRACKED,20),m.in(BOW,24))));
        lay(r,m);
        float bite=m.in(BITE,8),t=m.time(BITE),chew=m.in(CHEW,8),roar=m.in(ROAR,8)*Rig.hill(m.time(ROAR),8,22,64,80),bow=m.in(BOW,20)*Rig.hill(m.time(BOW),10,40,90,120);
        stand(m,rise,Math.max(bite*Rig.hill(t,2,20,24,28),roar*.5f),Math.max(bite*Rig.hill(t,24,BITE_HIT,40,64),chew),25,20);
        float dz=m.in(CRACKED,14),shake=chew*18*sin(m.age*.55);
        place(r,m,rise,-16*roar-10*bite*Rig.hill(t,2,20,24,30)+42*bow+dz*(14+6*sin(m.age*.17)),shake+dz*12*sin(m.age*.11));
        r.turn(head,0,shake*.6f,0);
        float open=5+4*sin(m.age*.05)*alive+roar*(34+5*sin(m.age*1.9))+bite*44*Rig.hill(t,14,24,BITE_HIT,33)+chew*(7+7*sin(m.age*.7))+dz*20+14*m.dead+m.in(CHARGE,10)*16;
        r.turn(jaw,open,0,0);
        r.turn(mask,-open*.10f+(m.flag(0)?9:0),0,m.flag(0)?7:0);
        r.turn(chin,open*.12f,0,0);
        for(int i=0;i<9;i++) r.turn(mane[i],0,0,0).turn(mane[i],(float)Math.cos(Math.toRadians(-100+i*25))*(-7*sin(m.age*.09-i*.6)*alive-24*roar+m.speed*14),0,(float)Math.sin(Math.toRadians(-100+i*25))*(5*sin(m.age*.08-i*.6)*alive));
        for(int q=0;q<2;q++) {
            float side=q==0?1:-1,w=sin(m.stroke*.7+q*.4);
            r.turn(fin[q],-m.dive*6,side*(8+18*w*alive),side*(12*w*alive+14*rise));
            r.turn(fin2[q],0,side*10*sin(m.stroke*.7-1)*alive,side*14*sin(m.stroke*.7-.9)*alive);
            r.turn(ear[q],0,0,side*(8*sin(m.age*.1+q)*alive-18*roar+10*bow));
        }
    }
}
