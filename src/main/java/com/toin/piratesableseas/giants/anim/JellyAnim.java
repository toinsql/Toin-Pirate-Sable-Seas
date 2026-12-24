package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;
import org.joml.Vector3f;

/** Medusa-Lanterna. track holds the threads, which only ever follow. mem[0] is the dent somebody's jump left. */
public final class JellyAnim extends Anim {
    public static final int DRIFT=0,STING=1,DEATH=9;
    private static final int LACES=4,THREADS=12;
    private final int bell=body.bone("bell"),heart=body.bone("heart");
    private final int[] hem=bones("hem",0,11);
    private final int[][] lace=new int[LACES][],thread=new int[THREADS][];
    private final float[] line=new float[7*3],fine=new float[5*3];
    public JellyAnim() {
        super("medusa");
        for(int i=0;i<LACES;i++) lace[i]=bones("a"+i+"_",0,5);
        for(int i=0;i<THREADS;i++) thread[i]=bones("f"+i+"_",0,3);
    }
    /** -1 open to 1 squeezed, with a quick close and a slow opening. */
    public static float beat(Motion m) { double p=m.stroke%(2*Math.PI); return (float)(p<1.6?-Math.cos(p/1.6*Math.PI):Math.cos((p-1.6)/(2*Math.PI-1.6)*Math.PI)); }
    @Override public void step(Motion m) {
        if(m.mem==null) m.mem=new float[2];
        // A trampoline: pressed by whoever lands, and it swings back.
        m.mem[1]=(m.mem[1]-m.mem[0]*.22f)*.86f;
        m.mem[0]+=m.mem[1];
        int n=LACES*7+THREADS*5;
        if(m.track==null) { m.track=new double[n*3]; for(int i=0;i<n;i++) { m.track[i*3]=m.x; m.track[i*3+1]=m.y-i%7*3; m.track[i*3+2]=m.z; } }
        double jx=m.x-m.track[0],jy=m.y-m.track[1],jz=m.z-m.track[2];
        boolean far=jx*jx+jy*jy+jz*jz>900;
        float sting=m.act==STING?1:0;
        for(int c=0;c<LACES+THREADS;c++) {
            boolean l=c<LACES;
            int k=l?7:5,o=l?c*7:LACES*7+(c-LACES)*5;
            double a=l?c*Math.PI/2+.4:(c-LACES)*Math.PI/6+.2,r=l?1.1:8.6*(1-.12*beat(m)),len=l?4.2:8;
            var p=m.track;
            double hx=m.x+Math.sin(a)*r,hy=m.y+(l?-2.5:-.6),hz=m.z+Math.cos(a)*r;
            if(far) for(int i=0;i<k;i++) { p[(o+i)*3]=hx; p[(o+i)*3+1]=hy-i*len; p[(o+i)*3+2]=hz; }
            p[o*3]=hx; p[o*3+1]=hy; p[o*3+2]=hz;
            for(int i=1;i<k;i++) {
                int q=(o+i)*3;
                double sway=Math.sin(m.age*.03+i*.8+c*1.7)*.05;
                p[q]+=sway+Math.sin(a)*sting*.12; p[q+1]-=.05*(1-sting*.7)*(1-m.dead); p[q+2]+=sway*.7+Math.cos(a)*sting*.12;
                double dx=p[q]-p[q-3],dy=p[q+1]-p[q-2],dz=p[q+2]-p[q-1],d=Math.sqrt(dx*dx+dy*dy+dz*dz)+1e-6;
                p[q]=p[q-3]+dx/d*len; p[q+1]=p[q-2]+dy/d*len; p[q+2]=p[q-1]+dz/d*len;
            }
        }
    }
    @Override public void pose(Rig r,Motion m) {
        float b=beat(m)*(1-m.dead),dent=m.mem==null?0:m.mem[0];
        r.root(m.yaw,m.pitch*.5f+3*sin(m.age*.02),m.roll+3*sin(m.age*.017));
        var bellFrame=r.place(bell);
        // The bell narrows and grows as it pushes; a landing flattens it.
        bellFrame.set(r.root()).translate(0,3-1.4f*dent,0).scale(1-.10f*b+.10f*dent,1+.13f*b-.30f*dent,1-.10f*b+.10f*dent);
        for(int i=0;i<12;i++) r.turn(hem[i],0,0,0).turn(hem[i],(float)Math.cos(i*Math.PI/6)*(24*b+6*sin(m.age*.07+i)+8),0,-(float)Math.sin(i*Math.PI/6)*(24*b+6*sin(m.age*.07+i)+8));
        r.size(heart,1+.05f*sin(m.age*.21)+.05f*b);
        r.move(heart,0,-1.0f*dent+.4f*b,0);
        if(m.track==null) return;
        for(int c=0;c<LACES+THREADS;c++) {
            boolean l=c<LACES;
            int k=l?7:5,o=l?c*7:LACES*7+(c-LACES)*5;
            var out=l?line:fine;
            for(int i=0;i<k;i++) for(int x=0;x<3;x++) out[i*3+x]=(float)(m.track[(o+i)*3+x]-(x==0?m.x:x==1?m.y:m.z));
            r.string(l?lace[c]:thread[c-LACES],out,0);
        }
    }
}
