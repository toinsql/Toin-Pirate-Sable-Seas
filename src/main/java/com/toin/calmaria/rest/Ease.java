package com.toin.calmaria.rest;

import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import org.joml.*;
import java.lang.Math;

/**
 * The first moments of a ship back in the engine. Two hulls that slept side by side may touch, or a rope between them may
 * be taut, and the engine would set that right in a single step. Here it may take a few, so nobody sees her hop.
 */
final class Ease {
    static final int TICKS=20;
    /** The most that her speed may change by, in blocks and in radians per second, within one second. A wave stays well below it. */
    private static final double PULL=14,TWIST=4;
    final ServerSubLevel ship;
    final long until;
    private final Vector3d way,turn;
    private final Pose3d from=new Pose3d(),to=new Pose3d();
    private final Vector3d v=new Vector3d(),w=new Vector3d();
    private final Quaterniond q=new Quaterniond();
    Ease(ServerSubLevel ship,Vector3dc way,Vector3dc turn,long until) { this.ship=ship; this.way=new Vector3d(way); this.turn=new Vector3d(turn); this.until=until; }

    void before(PhysicsPipeline engine) { engine.readPose(ship,from); }
    void after(PhysicsPipeline engine,double step) {
        engine.readPose(ship,to);
        v.set(to.position()).sub(from.position()).div(step);
        to.orientation().mul(q.set(from.orientation()).conjugate(),q);
        if(q.w<0) q.set(-q.x,-q.y,-q.z,-q.w);
        double s=Math.sqrt(q.x*q.x+q.y*q.y+q.z*q.z),angle=2*Math.atan2(s,q.w);
        if(s<1e-12) w.zero(); else w.set(q.x,q.y,q.z).mul(angle/(s*step));
        if(!v.isFinite() || !w.isFinite()) return;
        boolean odd=near(way,v,PULL*step),spun=near(turn,w,TWIST*step);
        if(odd || spun) {
            // As far as she would have come with the little that is allowed.
            to.position().set(from.position()).fma(step,v);
            double a=w.length()*step;
            if(a<1e-12) q.identity(); else q.identity().rotateAxis(a,w.x,w.y,w.z);
            q.mul(from.orientation(),to.orientation());
            engine.teleport(ship,to.position(),to.orientation());
            // Her speed on its own: what pushed two hulls apart moved her but gave her no way.
            var speed=engine.getLinearVelocity(ship,new Vector3d()); var spin=engine.getAngularVelocity(ship,new Vector3d());
            var less=new Vector3d(speed); var slower=new Vector3d(spin);
            if(near(way,less,PULL*step) | near(turn,slower,TWIST*step)) engine.addLinearAndAngularVelocity(ship,less.sub(speed),slower.sub(spin));
        }
        way.set(v); turn.set(w);
    }
    /** Brings a speed back to what may follow from the last one. True when it had gone too far. */
    static boolean near(Vector3dc last,Vector3d now,double most) {
        double d=now.distance(last);
        if(d<=most) return false;
        now.sub(last).mul(most/d).add(last);
        return true;
    }
}
