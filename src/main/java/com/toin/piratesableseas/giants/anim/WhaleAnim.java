package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;

/** The Cathedral Whale. Slow, and every part of her a little later than the one before. */
public final class WhaleAnim extends Anim {
    public static final int SWIM=0,GULP=1,BREACH=2,SONG=3,SNEEZE=4,SLAP=5,DEATH=9;
    private final int[] tail=bones("t",1,5);
    private final int head=body.bone("head"),jaw=body.bone("jaw"),fluke=body.bone("fluke");
    private final int[][] fin={{body.bone("fin_l"),body.bone("fin2_l"),body.bone("fl_l")},{body.bone("fin_r"),body.bone("fin2_r"),body.bone("fl_r")}};
    public WhaleAnim() { super("baleia"); }

    @Override public void pose(Rig r,Motion m) {
        float alive=1-m.dead,s=m.stroke;
        float breath=sin(m.age*.035)*alive;
        float gulp=m.in(GULP,14),g=m.time(GULP),sing=m.in(SONG,20),sneeze=m.in(SNEEZE,6),n=m.time(SNEEZE),slap=m.in(SLAP,10),p=m.time(SLAP),dead=m.in(DEATH,60);
        r.root(m.yaw,m.pitch,m.roll);
        float power=(.35f+Math.min(1,m.speed*2.2f))*alive;
        for(int i=0;i<tail.length;i++) {
            float late=s-i*.55f;
            r.turn(tail[i],sin(late)*(2.2f+i*1.25f)*power-m.dive*3.2f,m.bend*3.0f,0);
            // Tail held high and brought down flat.
            r.turn(tail[i],slap*(13f*Rig.hill(p,0,24,30,37)-6f*Rig.hill(p,33,40,46,64)),0,0);
        }
        r.turn(fluke,sin(s-3.1f)*13*power,0,0);
        for(int q=0;q<2;q++) {
            float side=q==0?1:-1;
            r.turn(fin[q][2],sin(s-3.6f)*7*power,0,0);
            float row=sin(m.age*.03+q*.7)*5*alive;
            r.turn(fin[q][0],-6*m.bend*side-12*gulp*Rig.hill(g,10,30,60,80),side*(10+row-24*sing),side*(-row-m.bend*side*4+9*dead*side));
            r.turn(fin[q][1],0,side*row*.6f,side*(-row*1.4f-8));
        }
        r.turn(head,breath*.6f-m.dive*2.5f+sing*(-9+2.5f*sin(m.age*.09)),-m.bend*2.6f,0);
        // A lunge: the jaw drops like a drawbridge, water and all come in, and it closes slowly.
        float open=gulp*Rig.hill(g,16,34,58,84);
        r.turn(head,-15*open,0,0);
        r.turn(jaw,34*open+sing*(5+3*sin(m.age*.13))+.8f*breath,0,0);
        // The sneeze: two short breaths in, and out it all goes.
        float in=Rig.hill(n,2,12,14,20)+Rig.hill(n,20,32,36,40),out=Rig.hill(n,39,43,60,76);
        r.turn(head,sneeze*(-10*in+9*out),0,0);
        r.turn(jaw,sneeze*(3*in+40*out),0,0);
        r.turn(jaw,dead*17,0,0);
        r.turn(head,dead*-5,0,0);
    }
}
