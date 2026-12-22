package com.toin.piratesableseas.navigation;

import org.joml.Vector3f;

/** Two independent contact points on the rotating rim. Only one hand can change grips at a time. */
final class WheelGrip {
    static final float RADIUS=.44f, BONE=.423f;
    final Arm left=new Arm(-1),right=new Arm(1);
    private double start=Double.NaN,last=Double.NaN;
    private Arm free;
    private float lastWheel;

    void solve(double tick,float wheel) {
        double elapsed=tick-last;
        float delta=wheel-lastWheel;
        if(!Double.isFinite(last) || elapsed<0 || elapsed>10 || Math.abs(delta)>elapsed*14+14) {
            left.contact=-wheel-11;
            right.contact=-wheel+11;
            free=null;
        } else {
            // Advance contact changes even when several ticks elapsed between frames.
            int steps=(int)Math.ceil(elapsed*3);
            for(int i=1;i<steps;i++) advance(last+elapsed*i/steps,lastWheel+delta*i/steps);
        }
        last=tick;
        lastWheel=wheel;
        advance(tick,wheel);
        left.update(wheel,free==left?(float)(tick-start)/2.75f:0);
        right.update(wheel,free==right?(float)(tick-start)/2.75f:0);
    }

    private void advance(double tick,float wheel) {
        if(free!=null && tick-start>=2.75-1e-6) {
            free.contact=free.next-wheel;
            free=null;
        }
        if(free==null) {
            Arm outer=Math.abs(left.contact+wheel)>Math.abs(right.contact+wheel)?left:right;
            float angle=outer.contact+wheel;
            if(Math.abs(angle)>27) {
                free=outer;
                start=tick;
                // Regrip on the approaching side. The new contact is fixed to the
                // wheel only when the fingers land, even if the pilot reversed mid-reach.
                outer.next=-Math.copySign(22.5f,angle);
            }
        }
    }

    static final class Arm {
        final int side;
        final Vector3f shoulder=new Vector3f(), elbow=new Vector3f(), palm=new Vector3f();
        private final Vector3f axis=new Vector3f(),pole=new Vector3f();
        float contact,next,angle,lift;
        Arm(int side) {this.side=side;}
        void update(float wheel,float t) {
            float s=t*t*(3-2*t);
            lift=.155f*4*s*(1-s);
            angle=(float)Math.toRadians((wheel+contact)*(1-s)+next*s);
            palm.set(side*RADIUS*(float)Math.cos(angle),-side*RADIUS*(float)Math.sin(angle),.075f+lift);
            shoulder.set(side*.315f,.255f,.70f);
            // Slide the shoulder forward slightly at the bottom of the wheel.
            float dx=palm.x-shoulder.x,dy=palm.y-shoulder.y;
            float reach=2*BONE-.006f;
            shoulder.z=Math.min(shoulder.z,palm.z+(float)Math.sqrt(Math.max(0,reach*reach-dx*dx-dy*dy)));
            axis.set(palm).sub(shoulder);
            float distance=axis.length();
            axis.div(distance);
            pole.set(side*.62f,-1,.24f);
            pole.fma(-axis.dot(pole),axis).normalize();
            float bend=(float)Math.sqrt(Math.max(0,BONE*BONE-.25f*distance*distance));
            elbow.set(shoulder).fma(distance*.5f,axis).fma(bend,pole);
        }
    }
}
