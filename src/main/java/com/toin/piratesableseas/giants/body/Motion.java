package com.toin.piratesableseas.giants.body;

import org.joml.Vector3f;

/** Everything a pose depends on. The entity fills it in once per tick, on each side. */
public final class Motion {
    /** Ticks alive, never reset. Offset per individual, so that a herd isn't in step. */
    public float age;
    /** What the giant is doing and for how many ticks, and what it did before. */
    public int act,last;
    public float t,lastT;
    public float yaw,pitch,roll;
    /** Degrees per tick, smoothed. Bodies bend into their turns. */
    public float bend,dive;
    /** Blocks per tick, smoothed. */
    public float speed;
    /** Phase of the stroke, which runs faster with speed. */
    public float stroke;
    /** From the entity to what it attacks. */
    public final Vector3f aim=new Vector3f(0,0,20);
    /** A second point, used by some acts. */
    public final Vector3f mark=new Vector3f();
    public int flags;
    /** Height of the sea over the entity's origin. */
    public float sea;
    /** Where the entity is, for bodies that remember their way. */
    public double x,y,z;
    /** Memory of the animation: joints of a chain, springs. */
    public float[] mem;
    public double[] track;
    /** 0 alive, 1 dead and afloat. */
    public float dead;

    public boolean flag(int bit) { return (flags&1<<bit)!=0; }
    /** How much an act shapes the body now. It takes "in" ticks to take over and as long to let go. */
    public float in(int a,float in) {
        if(act==a) return Rig.smooth(t/in);
        return last==a && t<in?1-Rig.smooth(t/in):0;
    }
    public float in(int a) { return in(a,8); }
    /** Ticks into the act, also while it fades out. */
    public float time(int a) { return act==a?t:last==a?lastT+t:0; }
}
