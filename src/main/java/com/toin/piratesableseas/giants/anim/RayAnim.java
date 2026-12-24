package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;

/** Arraia-Véu. Wings that bend from the shoulder to the tip, one joint after the other. */
public final class RayAnim extends Anim {
    public static final int SWIM=0,LEAP=1,GLIDE=2,LOOP=3,DEATH=9;
    private final int[][] wing={bone("w","_l",4),bone("w","_r",4)},veil={bone("v","_l",5),bone("v","_r",5)};
    private final int[] horn={body.bone("horn_l"),body.bone("horn_r")},tail=bones("t",0,5);
    public RayAnim() { super("arraia"); }
    private int[] bone(String a,String b,int n) { var o=new int[n]; for(int i=0;i<n;i++) o[i]=body.bone(a+i+b); return o; }
    @Override public void pose(Rig r,Motion m) {
        float alive=1-m.dead,s=m.stroke,glide=m.in(GLIDE,14),leap=m.in(LEAP,10);
        r.root(m.yaw,m.pitch,m.roll-m.bend*13*alive);
        float beat=(1-glide*.82f)*(.55f+Math.min(1,m.speed*1.8f)*.6f+leap*.5f)*alive;
        for(int q=0;q<2;q++) {
            float side=q==0?1:-1;
            for(int i=0;i<4;i++) {
                float w=sin(s-i*.62f)*(9+i*4.5f)*beat+glide*(i<2?-5:7)-m.dead*(4+i*5);
                r.turn(wing[q][i],-cos(s-i*.62f)*5*beat,side*m.bend*2,side*w);
            }
            r.turn(horn[q],6*sin(m.age*.05+q)*alive,side*(8*sin(m.age*.041+q)*alive-10*Math.min(1,m.speed*2)),0);
            for(int i=0;i<5;i++) {
                float late=s*.8f-1.6f-i*.75f+q*.5f;
                r.turn(veil[q][i],sin(late)*(5+i*2.2f)*(alive*.8f+.2f)-m.dive*3,side*(3*sin(late*.7f+1)+1.5f)+m.bend*4,sin(late*.6f)*9*alive);
            }
        }
        for(int i=0;i<tail.length;i++) r.turn(tail[i],sin(s*.7f-i*.6f)*2.6f*alive-m.dive*2,m.bend*4+sin(m.age*.03-i*.5)*2*alive,0);
    }
}
