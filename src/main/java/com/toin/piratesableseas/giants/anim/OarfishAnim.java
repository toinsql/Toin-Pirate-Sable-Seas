package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;

/** Raijura. Swims upright waves, and ties hoops in the air over the ships. */
public final class OarfishAnim extends EelAnim {
    public static final int SWIM=0,RISE=1,ARCH=2,DISCHARGE=3,RING=4,STUNNED=5,LASH=6,DEATH=9;
    /** Flag 0: charged. */
    public static final int CHARGED=0;
    private final int[] plume=bones("plume",0,4);
    private final int[][] oar={{body.bone("oar_l"),body.bone("oar2_l"),body.bone("oar3_l")},{body.bone("oar_r"),body.bone("oar2_r"),body.bone("oar3_r")}};
    public OarfishAnim() { super("raijura",34,2.6,11); wave=1.5f; upright=.65f; }
    @Override protected boolean loose(Motion m) { return m.act==ARCH || m.dead>0; }
    @Override public void pose(Rig r,Motion m) {
        float alive=1-m.dead,rise=Math.max(m.in(RISE,20),Math.max(m.in(DISCHARGE,16),m.in(LASH,14))),st=m.in(STUNNED,16);
        lay(r,m);
        float lash=m.in(LASH,8),t=m.time(LASH),load=m.in(DISCHARGE,10)*Rig.hill(m.time(DISCHARGE),0,34,44,60);
        stand(m,rise,Math.max(lash*Rig.hill(t,2,16,20,24),load*.7f),lash*Rig.hill(t,20,26,32,54),21,17);
        // Shivers while it holds the charge
        if(load>0) for(int i=0;i<=n;i++) { points[i*3]+=sin(m.age*2.7+i*1.9)*.35f*load; points[i*3+2]+=cos(m.age*3.1+i*2.3)*.35f*load; }
        place(r,m,rise*(1-st),-18*load,st*20*sin(m.age*.13));
        r.turn(jaw,4+3*sin(m.age*.06)*alive+load*26+lash*Rig.hill(t,16,24,28,36)*40+14*m.dead+st*12,0,0);
        float flare=m.flag(CHARGED)?1:0;
        for(int i=0;i<5;i++) r.turn(plume[i],-m.speed*26-24*load+4*sin(m.age*.07-i*.5)*alive+30*(1-flare)+20*m.dead,0,(i-2)*(3+8*load)+3*sin(m.age*.05+i)*alive);
        for(int q=0;q<2;q++) {
            float side=q==0?1:-1,back=Math.min(1,m.speed*2)*46;
            r.turn(oar[q][0],back+10*sin(m.stroke*.7+q)*alive,0,side*(16*sin(m.stroke*.7+q*3)*alive+30*rise));
            r.turn(oar[q][1],back*.4f+12*sin(m.stroke*.7-.8+q)*alive,0,side*10*sin(m.stroke*.7-1+q*3)*alive);
            r.turn(oar[q][2],14*sin(m.stroke*.7-1.6+q)*alive,0,0);
        }
    }
}
