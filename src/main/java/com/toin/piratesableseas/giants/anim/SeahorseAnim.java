package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;

/** Cavalo-Marinho-Rei. Stands upright, bows to who bows, and leans forward to gallop. */
public final class SeahorseAnim extends Anim {
    public static final int SWIM=0,BOW=1,GALLOP=2,WHIP=3,DEATH=9;
    private final int u1=body.bone("u1"),u2=body.bone("u2"),head=body.bone("head"),fin=body.bone("fin");
    private final int[] down=bones("d",1,11),ear={body.bone("ear_l"),body.bone("ear_r")};
    public SeahorseAnim() { super("cavalo"); }
    @Override public void pose(Rig r,Motion m) {
        float alive=1-m.dead,bow=m.in(BOW,22)*Rig.hill(m.time(BOW),0,30,70,96),run=m.in(GALLOP,26),whip=m.in(WHIP,6),w=m.time(WHIP),s=m.stroke;
        float beat=sin(m.age*.21)*run;
        r.root(m.yaw,m.pitch*.4f+34*run+4*beat+72*m.dead,m.roll-m.bend*6);
        float nod=sin(m.age*.05)*2.4f*alive;
        r.turn(u1,14*bow+nod*.5f-8*run,-m.bend*4,0);
        r.turn(u2,20*bow+nod*.6f-10*run,-m.bend*4,0);
        r.turn(head,22*bow+nod-15*run+8*sin(m.age*.21-1)*run,-m.bend*8+sin(m.age*.017)*16*alive*(1-run),0);
        r.turn(fin,0,sin(m.age*(.9f+.6f*run))*20*alive,0);
        for(int q=0;q<2;q++) r.turn(ear[q],0,(q==0?1:-1)*(12*sin(m.age*.13+q)*alive-20*run),0);
        // The tail uncurls to run and to strike.
        float strike=whip*Rig.hill(w,8,16,20,40),back=whip*Rig.hill(w,0,7,9,14);
        for(int i=0;i<down.length;i++) {
            float curl=2.2f*sin(m.age*.045-i*.4f)*alive+run*(i>3?17:3)*.8f+sin(s*1.4f-i*.6f)*5*run;
            r.turn(down[i],curl+strike*(i>3?26:7)-back*9,strike*0+sin(m.age*.033-i*.5f)*1.6f*alive+m.bend*2,0);
        }
    }
}
