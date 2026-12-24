package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;

/** The stomach of the whale: it breathes, it flinches where it is poked, and now and then its juices rise. */
public final class BellyAnim extends Anim {
    public static final int REST=0,POKE=1,SNEEZE=4;
    public static final int NERVES=12,TIDE=12;
    /** Ticks into the sneeze when everybody is out. */
    public static final int OUT=40;
    private static final float[] SPOT={-36,-32,-24,-19,-14,-9,-4,1,6,11,16,21,27,33,39};
    private final int[] ring=bones("z",0,SPOT.length-1),nerve=bones("n",0,NERVES-1),juice=bones("a",0,5);
    private final int uvula=body.bone("uvula"),uvula2=body.bone("uvula2"),rag=body.bone("rag");
    private final float[] way=new float[NERVES*3];
    public BellyAnim() {
        super("barriga");
        for(int i=0;i<NERVES;i++) {
            // Out of the wall, away from the middle of the nave.
            float x=body.pivot[nerve[i]*3],y=body.pivot[nerve[i]*3+1]-8,l=(float)Math.sqrt(x*x+y*y);
            way[i*3]=x/l; way[i*3+1]=y/l;
        }
    }
    /** Height of the juices over the floor of the nave. */
    public static float level(Motion m) { return m.mem==null?-3.4f:-3.4f+6.1f*m.mem[NERVES]; }
    @Override public void step(Motion m) {
        if(m.mem==null) m.mem=new float[NERVES+1];
        for(int i=0;i<NERVES;i++) m.mem[i]+=((m.flag(i)?1:0)-m.mem[i])*(m.flag(i)?.10f:.34f);
        m.mem[NERVES]+=Rig.clamp((m.flag(TIDE)?1:0)-m.mem[NERVES],-.014f,.011f);
    }
    @Override public void pose(Rig r,Motion m) {
        r.root(m.yaw,0,0);
        float poke=m.in(POKE,3),pt=m.time(POKE),sneeze=m.in(SNEEZE,5),s=m.time(SNEEZE);
        float in=Rig.hill(s,0,12,14,20)+Rig.hill(s,20,32,35,39);
        for(int i=0;i<ring.length;i++) {
            float z=SPOT[i],size=1+.014f*sin(m.age*.045-z*.09)+.006f*sin(m.age*.11+z*.2);
            // The place that was tickled shrinks back, and the shiver runs to both ends.
            float d=Math.abs(z-m.mark.z),wave=pt*2.1f-d;
            size-=poke*.075f*(float)Math.exp(-wave*wave*.02)*Math.max(0,1-pt/26);
            size+=sneeze*.07f*in;
            float push=(s-37)*4.4f-36-z;
            size-=sneeze*(s>34?.34f:0)*(float)Math.exp(-push*push*.006);
            r.size(ring[i],size);
        }
        for(int i=0;i<NERVES;i++) {
            float out=m.mem==null?0:m.mem[i],back=(1-out)*4.4f;
            r.move(nerve[i],way[i*3]*back,way[i*3+1]*back,0);
            float k=1+.09f*sin(m.age*.21+i*1.7)*out;
            r.size(nerve[i],k*(.55f+.45f*out));
            r.turn(nerve[i],5*sin(m.age*.09+i),0,5*sin(m.age*.07+i*2));
        }
        float swing=5*sin(m.age*.05)+poke*22*sin(pt*.55)*Math.max(0,1-pt/30)+sneeze*(-34*in+46*Rig.hill(s,38,44,60,80));
        r.turn(uvula,-swing,0,3*sin(m.age*.041));
        r.turn(uvula2,-swing*.7f,0,3*sin(m.age*.041-1));
        r.turn(rag,4*sin(m.age*.06)+sneeze*30*Rig.hill(s,36,46,60,80),0,0);
        float high=level(m);
        for(int i=0;i<juice.length;i++) r.move(juice[i],0,high+.16f*sin(m.age*.09-i*1.3)+.07f*sin(m.age*.21+i*2.1),0);
    }
}
