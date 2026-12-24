package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;

/** Come-Lua. With the moon inside it is slow, round and sure of itself. Without it, it is all hunger. */
public final class MoonAnim extends EelAnim {
    public static final int SWIM=0,RISE=1,BEAM=2,GULP=3,SPIT=4,BITE=5,SLAM=6,SOAR=7,DEATH=9;
    public static final int BITE_HIT=26;
    /** Flag 0: the moon is out. */
    public static final int OUT=0;
    private final int pouch=body.bone("pouch"),moon=body.bone("moon");
    private final int[] gill={body.bone("gill_l"),body.bone("gill_r")};
    private final int[][] wing={{body.bone("wing_l"),body.bone("wing2_l"),body.bone("wing3_l")},{body.bone("wing_r"),body.bone("wing2_r"),body.bone("wing3_r")}},barb=new int[2][4];
    public MoonAnim() {
        super("comelua",32,4.6,8);
        wave=3;
        for(int i=0;i<4;i++) { barb[0][i]=body.bone("barb"+i+"_l"); barb[1][i]=body.bone("barb"+i+"_r"); }
    }
    @Override protected boolean loose(Motion m) { return m.act==SOAR || m.dead>0; }
    @Override public void step(Motion m) {
        super.step(m);
        if(m.mem==null) m.mem=new float[]{m.flag(OUT)?0:1};
        m.mem[0]+=((m.flag(OUT)?0:1)-m.mem[0])*.09f;
    }
    @Override public void pose(Rig r,Motion m) {
        float alive=1-m.dead,rise=Math.max(Math.max(m.in(RISE,26),m.in(BEAM,20)),Math.max(Math.max(m.in(GULP,20),m.in(BITE,14)),m.in(SPIT,16)));
        lay(r,m);
        float bite=m.in(BITE,8),t=m.time(BITE),beam=m.in(BEAM,10)*Rig.hill(m.time(BEAM),10,34,130,150),gulp=m.in(GULP,12)*Rig.hill(m.time(GULP),6,30,110,130),spit=m.in(SPIT,8),st=m.time(SPIT);
        stand(m,rise,Math.max(bite*Rig.hill(t,2,16,20,24),spit*Rig.hill(st,4,24,28,34)),Math.max(bite*Rig.hill(t,20,BITE_HIT,34,54),spit*.5f*Rig.hill(st,28,34,50,70)),24,19);
        // The moon on its way up is a lump in the throat.
        place(r,m,rise,-20*spit*Rig.hill(st,4,24,28,34)-8*gulp,spit*6*sin(m.age*.9));
        float open=4+3*sin(m.age*.045)*alive+beam*30+gulp*(58+3*sin(m.age*1.1))+bite*42*Rig.hill(t,12,20,BITE_HIT,30)+spit*50*Rig.hill(st,22,32,56,72)+16*m.dead;
        r.turn(jaw,open,0,0);
        r.turn(pouch,gulp*24+2*sin(m.age*.07)*alive,0,0);
        r.size(pouch,1+.55f*gulp+.2f*beam);
        r.size(moon,Math.max(.02f,(m.mem==null?1:m.mem[0])*(1+.03f*sin(m.age*.06))));
        for(int q=0;q<2;q++) {
            float side=q==0?1:-1,beat=m.act==SOAR?.16f:.05f,w=sin(m.age*beat),big=(m.act==SOAR?26:9)*alive;
            r.turn(gill[q],-m.speed*10,side*(8*sin(m.age*.05+q)*alive+18*beam),side*(6*sin(m.age*.06)*alive+22*(beam+gulp)));
            r.turn(wing[q][0],0,side*(16-34*Math.min(1,m.speed*1.6f)),side*(big*w+18*rise-20*m.dead));
            r.turn(wing[q][1],0,-side*14*Math.min(1,m.speed*1.6f),side*(big*.9f*sin(m.age*beat-.9)-8));
            r.turn(wing[q][2],0,-side*10*Math.min(1,m.speed*1.6f),side*(big*sin(m.age*beat-1.7)));
            for(int i=0;i<4;i++) r.turn(barb[q][i],7*sin(m.age*.06-i*.8+q)*alive+4*m.speed,side*(6*sin(m.age*.047-i*.7)*alive+3),0);
        }
    }
}
