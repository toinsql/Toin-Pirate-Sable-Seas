package com.toin.piratesableseas.giants.body;

/** How a body moves. The same code runs on the server, on every client and on the art bench. */
public abstract class Anim {
    public final Body body;
    protected Anim(String name) { body=Body.of(name); }
    /** Once per tick, before {@link #pose}. */
    public void step(Motion m) {}
    public abstract void pose(Rig r,Motion m);

    protected int[] bones(String prefix,int from,int to) {
        var out=new int[to-from+1];
        for(int i=0;i<out.length;i++) out[i]=body.bone(prefix+(from+i));
        return out;
    }
    protected static float sin(double t) { return (float)Math.sin(t); }
    protected static float cos(double t) { return (float)Math.cos(t); }

    /** Drags a line of joints behind its head, each one a fixed length after the one before. Positions are in the world. */
    protected static void drag(double[] p,int n,double length,double stiff) {
        for(int i=1;i<n;i++) {
            double dx=p[i*3]-p[i*3-3],dy=p[i*3+1]-p[i*3-2],dz=p[i*3+2]-p[i*3-1];
            if(i>1 && stiff>0) {
                // Leans towards going straight on from the joint before.
                double ux=p[i*3-3]-p[i*3-6],uy=p[i*3-2]-p[i*3-5],uz=p[i*3-1]-p[i*3-4];
                dx+=(ux-dx)*stiff; dy+=(uy-dy)*stiff; dz+=(uz-dz)*stiff;
            }
            double d=Math.sqrt(dx*dx+dy*dy+dz*dz);
            if(d<1e-6) { dx=0; dy=0; dz=-1; d=1; }
            double k=length/d;
            p[i*3]=p[i*3-3]+dx*k;
            p[i*3+1]=p[i*3-2]+dy*k;
            p[i*3+2]=p[i*3-1]+dz*k;
        }
    }
}
