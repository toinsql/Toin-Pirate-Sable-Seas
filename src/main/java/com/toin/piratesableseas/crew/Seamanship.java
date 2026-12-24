package com.toin.piratesableseas.crew;

/** Steering geometry in degrees. Headings follow Minecraft: 0 looks to +Z and grows towards -X. */
public final class Seamanship {
    public static final int RAYS=24;
    private Seamanship() {}

    public static double wrap(double degrees) { return Math.IEEEremainder(degrees,360); }
    public static double heading(double dx,double dz) { return Math.toDegrees(Math.atan2(-dx,dz)); }
    public static double x(double heading) { return -Math.sin(Math.toRadians(heading)); }
    public static double z(double heading) { return Math.cos(Math.toRadians(heading)); }

    /** Relative time until a chaser at constant speed meets the mark, or infinity when it cannot. */
    public static double intercept(double dx,double dz,double vx,double vz,double speed) {
        double a=vx*vx+vz*vz-speed*speed,b=2*(dx*vx+dz*vz),c=dx*dx+dz*dz;
        if(Math.abs(a)<1e-6) return b<-1e-6?-c/b:Double.POSITIVE_INFINITY;
        double d=b*b-4*a*c;
        if(d<0) return Double.POSITIVE_INFINITY;
        double root=Math.sqrt(d),p=(-b-root)/(2*a),q=(-b+root)/(2*a);
        double lo=Math.min(p,q),hi=Math.max(p,q);
        return lo>0?lo:hi>0?hi:Double.POSITIVE_INFINITY;
    }

    /**
     * Heading that keeps the mark on the chosen beam while closing or opening the range.
     * side is +1 to show starboard and -1 to show port.
     */
    public static double broadside(double bearing,double range,double wanted,int side) {
        double error=Math.clamp((range-wanted)/Math.max(12,wanted*.6),-1,1);
        // At the right range the mark lies exactly abeam. Too far, the bow falls towards it.
        return wrap(bearing-side*(90-58*error));
    }

    /**
     * Where to lie around an enemy ship. Zero is dead ahead of it. Their broadside covers the beam,
     * so the bow and stern quarters hurt less while our own guns still bear.
     */
    public static double exposure(double relativeToEnemyBow) {
        double beam=Math.abs(Math.sin(Math.toRadians(relativeToEnemyBow)));
        return beam*beam*beam;
    }

    /** Point of sail: 1 with the wind on the quarter, lowest head to wind. */
    public static double sail(double headingToWind) {
        double a=Math.abs(wrap(headingToWind));
        if(a<=135) return 1-.08*Math.abs(a-45)/90;
        return .92-.42*(a-135)/45;
    }

    /**
     * Context steering: each ray carries danger between 0 (clear) and 1 (blocked). Returns the heading
     * nearest to the wish whose own ray and neighbours stay clear, or the least bad one.
     */
    public static double avoid(double wish,double current,double[] danger) {
        int n=danger.length;
        double best=wish,score=Double.NEGATIVE_INFINITY;
        for(int i=0;i<n;i++) {
            double heading=i*360./n;
            double near=.5*Math.max(danger[(i+1)%n],danger[(i+n-1)%n]);
            double risk=Math.max(danger[i],near);
            double value=Math.cos(Math.toRadians(wrap(heading-wish)))
                    +.22*Math.cos(Math.toRadians(wrap(heading-current)))-3.2*risk;
            if(value>score) { score=value; best=heading; }
        }
        // Keep the exact wish while its sector is open, so the course does not snap to the rays.
        double at=Math.floorMod(Math.round(wish*n/360),n);
        double open=danger[(int)at];
        return open<.05 && Math.abs(wrap(best-wish))<=360./n ? wish : best;
    }

    /** Closest approach of two moving circles: {seconds, distance}. */
    public static double[] approach(double dx,double dz,double vx,double vz) {
        double speed=vx*vx+vz*vz;
        double t=speed<1e-6?0:Math.max(0,-(dx*vx+dz*vz)/speed);
        return new double[]{t,Math.hypot(dx+vx*t,dz+vz*t)};
    }
}
