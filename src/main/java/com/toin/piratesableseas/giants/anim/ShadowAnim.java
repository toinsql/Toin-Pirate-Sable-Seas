package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;

/** Something that takes a whole minute to go by. */
public final class ShadowAnim extends Anim {
    public static final int PASS=0,RISE=1,LEAVE=2;
    /** Flag 0: it is looking. */
    public static final int AWAKE=0;
    private final int[] spine=bones("s",0,8);
    private final int jaw=body.bone("jaw");
    private final int[][] eye=new int[2][6],fin=new int[2][3];
    public ShadowAnim() {
        super("sombra");
        for(int q=0;q<2;q++) {
            var s=q==0?"_l":"_r";
            for(int i=0;i<6;i++) eye[q][i]=body.bone("eye"+i+s);
            for(int i=0;i<3;i++) fin[q][i]=body.bone("fin"+i+s);
        }
    }
    @Override public void step(Motion m) {
        if(m.mem==null) m.mem=new float[1];
        m.mem[0]+=((m.flag(AWAKE)?1:0)-m.mem[0])*.05f;
    }
    @Override public void pose(Rig r,Motion m) {
        float open=m.mem==null?0:m.mem[0],up=m.in(RISE,40);
        r.root(m.yaw,m.pitch-14*up,m.roll);
        for(int i=0;i<spine.length;i++) r.turn(spine[i],sin(m.stroke-i*.5)*(1.4f+i*.7f)-m.dive*2+3*up,m.bend*3+1.2f*sin(m.stroke*.6-i*.4),0);
        r.turn(jaw,3+2*sin(m.age*.03)+26*up,0,0);
        for(int q=0;q<2;q++) {
            float side=q==0?1:-1;
            for(int i=0;i<6;i++) {
                // One eye after the other.
                float k=Rig.clamp(open*2.2f-i*.2f,.02f,1),blink=sin(m.age*.021+i*2.3)>.995f?.1f:1;
                r.size(eye[q][i],k*blink);
                r.turn(eye[q][i],5*sin(m.age*.05+i),6*sin(m.age*.037+i*2),0);
            }
            for(int i=0;i<3;i++) r.turn(fin[q][i],0,side*(4-i),side*(11*sin(m.stroke*.8-i*.9)-3));
        }
    }
}
