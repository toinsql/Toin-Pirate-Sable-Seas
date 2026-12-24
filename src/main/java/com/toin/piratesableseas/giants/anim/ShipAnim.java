package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;

/** The ghost ship. It rides swells that aren't there any more. */
public final class ShipAnim extends Anim {
    public static final int HAUNT=0,RISE=1,PASS=2,BANISH=3,PEACE=4;
    private final int ship=body.bone("ship"),wheel=body.bone("wheel");
    private final int[] lamp=bones("lamp",0,2),chain=bones("chain",0,3);
    private final int[][] mast={mast("main"),mast("fore"),mast("miz")};
    public ShipAnim() { super("fantasma"); }
    private int[] mast(String n) { return new int[]{body.bone(n),body.bone(n+"_s"),body.bone(n+"_t")}; }
    @Override public void pose(Rig r,Motion m) {
        float a=m.age,rise=m.act==RISE?Math.max(0,1-m.t/110f):0,sink=m.in(BANISH,60);
        float roll=4.6f*sin(a*.031)+1.8f*sin(a*.071+1),pitch=2.6f*sin(a*.038+2)+1.1f*sin(a*.083);
        r.root(0,.7f*sin(a*.038),0,m.yaw,0,0);
        // Comes up bow first, water pouring from everywhere, and goes down by the stern.
        r.turn(ship,pitch-26*rise*rise-22*sink,0,roll-m.bend*7+8*sink);
        for(int i=0;i<3;i++) {
            float puff=3+4*sin(a*.05+i)+2*sin(a*.13+i*2);
            r.turn(mast[i][0],.6f*sin(a*.06+i),0,.8f*sin(a*.045+i));
            r.turn(mast[i][1],-puff*.6f,0,1.2f*sin(a*.09+i));
            r.turn(mast[i][2],-puff,0,2.2f*sin(a*.11+i*1.3));
        }
        for(int i=0;i<3;i++) r.turn(lamp[i],-pitch*1.4f+5*sin(a*.09+i*2),0,-roll*1.5f+6*sin(a*.077+i));
        for(int i=0;i<4;i++) r.turn(chain[i],-pitch+4*sin(a*.08+i),0,-roll+5*sin(a*.066+i));
        r.turn(wheel,0,0,a*1.7f%360+40*sin(a*.03));
    }
}
