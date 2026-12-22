package com.toin.piratesableseas.navigation;

import org.joml.Vector3d;
import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;

/** Apparent acceleration at the spar, including roll and pitch of the parent ship. */
final class RigMotion {
    final Vector3d gravity=new Vector3d();
    final Vector3d wind=new Vector3d();
    private final Vector3d velocity=new Vector3d(), acceleration=new Vector3d(), previous=new Vector3d();
    private double last=Double.NaN;
    final WindPhase ribbons=new WindPhase();
    double angle;
    boolean aboard;

    void update(RigEntity r,double now) {
        var pos=r.getBlockPos();
        var level=r.getLevel();
        var world=SableSubLevelHandler.localToWorld(level,pos.getCenter());
        var rotation=SableSubLevelHandler.getOrientationFor(level,pos);
        var weather=Navigation.wind(level,pos);
        aboard=world!=null && rotation!=null;
        double dt=now-last;
        if (!(dt>=0 && dt<.4)) {
            velocity.zero();
            acceleration.zero();
            angle=r.angle;
            if (aboard) previous.set(world);
            last=now;
        } else if (dt>=.045) {
            if (aboard) {
                var next=new Vector3d(world).sub(previous).div(dt);
                if (next.lengthSquared()<900) {
                    var delta=new Vector3d(next).sub(velocity).div(dt);
                    if (delta.lengthSquared()>64) delta.normalize(8);
                    acceleration.lerp(delta,.18);
                    velocity.lerp(next,.42);
                }
                previous.set(world);
            }
            angle+=(r.angle-angle)*(1-Math.exp(-dt*10));
            last=now;
        }
        gravity.set(0,-9.81,0).sub(acceleration);
        wind.set(weather.x(),0,weather.z()).sub(velocity);
        if (aboard) {
            rotation.transformInverse(gravity);
            rotation.transformInverse(wind);
        }
    }
}
