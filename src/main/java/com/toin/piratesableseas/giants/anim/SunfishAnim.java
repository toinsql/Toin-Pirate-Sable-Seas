package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;

/** Peixe-Lua-Jangada. Two tall fins sculling together. BASK lies it on its side. */
public final class SunfishAnim extends Anim {
    public static final int SWIM=0,BASK=1,FLIP=2,JUMP=3,DEATH=9;
    private final int jaw=body.bone("jaw"),up=body.bone("up"),up2=body.bone("up2"),dn=body.bone("dn"),dn2=body.bone("dn2"),rud=body.bone("rud");
    private final int[] fin={body.bone("fin_l"),body.bone("fin_r")};
    public SunfishAnim() { super("peixelua"); }
    @Override public void pose(Rig r,Motion m) {
        float alive=1-m.dead,s=m.stroke,flat=Math.max(m.in(BASK,46),m.dead),flip=m.in(FLIP,6)*Rig.smooth(0,26,m.time(FLIP));
        r.root(m.yaw,m.pitch*(1-flat),m.roll+88*flat+(m.act==FLIP?88+360*flip:0)+sin(m.age*.05)*2.5f*flat*alive);
        float power=(.4f+Math.min(1,m.speed*4)*.8f)*alive*(1-.75f*flat);
        // Seen from the side the blades sweep left and right at once.
        r.turn(up,0,-sin(s+.9)*12*power,sin(s)*26*power);
        r.turn(up2,0,0,sin(s-.7)*17*power+flat*4*sin(m.age*.07)*alive);
        r.turn(dn,0,sin(s+.9)*12*power,-sin(s)*26*power);
        r.turn(dn2,0,0,-sin(s-.7)*17*power-flat*4*sin(m.age*.07+1)*alive);
        r.turn(rud,0,sin(s-1)*7*power+m.bend*16,0);
        r.turn(jaw,3+3*sin(m.age*.09)*alive+8*m.dead,0,0);
        for(int q=0;q<2;q++) r.turn(fin[q],0,(q==0?1:-1)*(26+22*sin(m.age*.21+q*2))*alive,0);
    }
}
