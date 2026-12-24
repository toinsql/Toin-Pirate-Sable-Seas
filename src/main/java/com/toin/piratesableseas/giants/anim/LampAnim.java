package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;

/** Candeeiro do Abismo. The lamp is on a spring; everything behind it is mouth. */
public final class LampAnim extends Anim {
    public static final int SWIM=0,LURE=1,GULP=2,BITE=3,FLASH=4,PANIC=5,SLEEP=6,DEATH=9;
    public static final int BITE_HIT=22,GULP_HIT=26;
    private final int head=body.bone("head"),jaw=body.bone("jaw"),fan=body.bone("fan"),lamp=body.bone("lamp");
    private final int[] tail=bones("t",0,2),rod=bones("rod",0,5),fin={body.bone("fin_l"),body.bone("fin_r")};
    public LampAnim() { super("candeeiro"); }
    @Override public void step(Motion m) {
        if(m.mem==null) m.mem=new float[4];
        // Two springs, one per axis, pushed by turns and dives.
        float px=m.dive*3-m.speed*5,pz=m.bend*4;
        m.mem[1]=(m.mem[1]+(px-m.mem[0])*.05f)*.93f; m.mem[0]+=m.mem[1];
        m.mem[3]=(m.mem[3]+(pz-m.mem[2])*.05f)*.93f; m.mem[2]+=m.mem[3];
    }
    @Override public void pose(Rig r,Motion m) {
        float alive=1-m.dead,s=m.stroke,lure=m.in(LURE,40),gulp=m.in(GULP,6),g=m.time(GULP),bite=m.in(BITE,6),b=m.time(BITE),flash=m.in(FLASH,8),f=m.time(FLASH),panic=m.in(PANIC,10),sleep=m.in(SLEEP,30);
        r.root(m.yaw,m.pitch-62*gulp*Rig.hill(g,0,14,30,54),m.roll+panic*14*sin(m.age*.3));
        float power=(.4f+Math.min(1,m.speed*2.4f)+panic*.6f)*alive*(1-sleep*.8f);
        r.turn(head,-8*bite*Rig.hill(b,2,14,18,24)-14*gulp-m.dive*2,-sin(s+.8)*4*power,0);
        float open=10+4*sin(m.age*.05)*alive+lure*8+bite*(38*Rig.hill(b,4,16,BITE_HIT,25))+gulp*(44*Rig.hill(g,2,14,GULP_HIT,30))+panic*(18+16*sin(m.age*.8))+sleep*30+26*m.dead;
        r.turn(jaw,open,0,0);
        for(int i=0;i<3;i++) r.turn(tail[i],0,sin(s-.5f-i*.6f)*(5+i*3.4f)*power+m.bend*5,0);
        r.turn(fan,0,sin(s-2.4)*20*power,0);
        for(int q=0;q<2;q++) r.turn(fin[q],10*sin(m.age*.08+q)*alive,(q==0?1:-1)*(14*sin(m.age*.1+q*1.4)*alive),(q==0?1:-1)*(16*sin(m.age*.1+q*1.4-.7)*alive+8));
        float bx=m.mem==null?0:m.mem[0],bz=m.mem==null?0:m.mem[2];
        // Held up straight while it plays lighthouse, dangled before the mouth while it hunts.
        for(int i=0;i<6;i++) r.turn(rod[i],bx*.5f+(i==0?-26*lure:-11*lure)+flash*Rig.hill(f,0,18,22,40)*-6+sin(m.age*.05-i*.5)*1.6f*alive+sleep*6+8*m.dead,0,bz*.5f+sin(m.age*.037-i*.5)*1.6f*alive+panic*8*sin(m.age*.5-i));
        // The lamp hangs plumb whatever the rod does.
        r.settleAll(lamp);
        var j=r.joint[body.parent[lamp]];
        float up=(float)Math.toDegrees(Math.atan2(-j.m12(),j.m11())),roll=(float)Math.toDegrees(Math.atan2(j.m10(),j.m11()));
        r.turn(lamp,Rig.clamp(-(float)Math.toDegrees(Math.atan2(j.m12(),j.m11())),-120,120)*0+Rig.clamp(up,-130,130)*.9f+4*sin(m.age*.08)*alive,0,Rig.clamp(-roll,-60,60)*.5f);
    }
}
