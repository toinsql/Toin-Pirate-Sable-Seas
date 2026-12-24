package com.toin.piratesableseas.navigation;

public final class SailingMath {
    private static final double MAX_SAIL_ACCELERATION = 5.6;
    private static final double THRUST_PER_AREA = 42.0;

    private SailingMath() {}
    public record Wind(double x, double z) {}

    /** Cut of the studding sails, which go outside a square sail instead of on a mount of their own. */
    static final int STUD=14;
    static final float OUTPUT_LOCK=45, RATIO=12, OUTPUT_STEP=.75f;
    // Integrate across tick boundaries while awaiting a server echo. Never run more than
    // three ticks ahead, and return to the actual shaft angle when input stops.
    static final class WheelPreview {
        private double time=Double.NaN;
        private float angle;
        void reset() { time=Double.NaN; }
        float sample(double now,float shaft,int key) {
            float dt=(float)(now-time);
            time=now;
            if (!(dt>=0 && dt<=3)) return angle=shaft;
            float step=OUTPUT_STEP*RATIO;
            float limit=OUTPUT_LOCK*RATIO;
            if (key==0) angle+=Math.clamp(shaft-angle,-dt*step,dt*step);
            else angle=Math.clamp(angle+key*dt*step,shaft-3*step,shaft+3*step);
            return angle=Math.clamp(angle,-limit,limit);
        }
    }

    static int wheelCue(float before,float after) {
        if(before==after) return 0;
        if(before<0 && after>=0 || before>0 && after<=0) return 2;
        float turn=360f/RATIO;
        if(before<turn && after>=turn || before>turn && after<=turn
                || before < -turn && after >= -turn || before > -turn && after <= -turn) return 1;
        return 0;
    }
    static float wheel(float angle,int direction) {
        if(direction==0 && Math.abs(angle)*RATIO<=14) return 0;
        return Math.clamp(angle+OUTPUT_STEP*Integer.signum(direction),-OUTPUT_LOCK,OUTPUT_LOCK);
    }

    public static Wind wind(double degrees, double speed, double seconds, double x, double z, double storm) {
        double phase = seconds * .23 + x * .006 + z * .004;
        double front=seconds*.064+x*.002-z*.003;
        double angle = Math.toRadians(degrees+(3+9*storm)*Math.sin(front)*Math.cos(phase*.36));
        double gust = Math.max(0,speed)*(1+.38*storm+.65*storm*storm)
                *(1+.13*Math.sin(phase)+(.07+.12*storm)*Math.sin(phase*2.2)+.04*Math.sin(front));
        return new Wind(Math.cos(angle) * gust, Math.sin(angle) * gust);
    }

    // Dynamic pressure is quadratic in apparent speed. Retain the minimum
    // headwind drive and let the existing hull acceleration limit bound gusts.
    static double windLoad(double apparent) {
        double forward=Math.max(0,apparent);
        return .78+Math.min(.95,.0035*forward*forward);
    }

    public static double width(int cut, double v) {
        return switch (cut) {
            case 1 -> 1 - v;
            case 2 -> v;
            case 3 -> .5 + .5 * v;
            default -> 1;
        };
    }
    public static double areaFactor(int cut) { return (width(cut,0) + width(cut,1)) / 2; }

    // Three signed components in the canvas frame (positive Y down), quantized to 1/32.
    static int lead(double x,double y,double z,double angle) {
        double c=Math.cos(angle),s=Math.sin(angle);
        return ((int)Math.round(32*(x*c+z*s))&255) | (((int)Math.round(-32*y)&255)<<8)
                | (((int)Math.round(32*(z*c-x*s))&255)<<16);
    }

    static double component(int packed,int shift) {
        return (byte)(packed>>shift)/32.;
    }

    static double exposure(double along, double across, double vertical, double width, double height) {
        if (along<=0 || width<=0 || height<=0) return 1;
        return 1 - .65*Math.max(0,1-along/(3*width))*Math.max(0,1-Math.abs(across)/width)
                * Math.max(0,1-Math.abs(vertical)/height);
    }

    static byte[] fullProfile() {
        byte[] p = new byte[17];
        java.util.Arrays.fill(p,(byte)16);
        return p;
    }
    static boolean validProfile(byte[] p) {
        if (p.length != 4 && p.length != 17 && p.length != 34) return false;
        for (byte b : p) if (b < 1 || b > 16) return false;
        return true;
    }
    static double span(int cut,double v,byte[] p) {
        if (cut != 4) return width(cut,v);
        if ((p.length==34 || p.length==4)) return (edge(v,p,0)+edge(v,p,17))*.5;
        return edge(v,p,0);
    }
    static double offset(int cut,double v,byte[] p) {
        if (cut==1 || cut==2) return (width(cut,v)-1)*.5;
        if (cut==4 && (p.length==34 || p.length==4)) return (edge(v,p,17)-edge(v,p,0))*.25;
        return 0;
    }
    private static double edge(double v,byte[] p,int base) {
        if(p.length==4) {
            int side=base==0?0:2;
            return (p[side]+(p[side+1]-p[side])*Math.clamp(v,0,1))/16.;
        }
        double row=Math.clamp(v,0,1)*16;
        int index=Math.min(15,(int)row);
        return (p[base+index]+(p[base+index+1]-p[base+index])*(row-index))/16.;
    }
    static double area(int cut,byte[] p) {
        if (ForeAft.is(cut)) return ForeAft.of(cut).fill;
        if (cut==STUD) return 2;
        if (cut != 4) return areaFactor(cut);
        double sum=0;
        for (int i=0;i<16;i++) sum+=span(cut,i/16.,p)+span(cut,(i+1)/16.,p);
        return sum/32.;
    }
    static int cost(int width,int height,int cut,byte[] p,int fabric) {
        return (int)Math.ceil(width*height*area(cut,p)/8)+fabric;
    }

    static void moveCorner(byte[] profile,int index,double u) {
        profile[index]=(byte)Math.clamp(Math.round((u-.5)*(index<2?-32:32)),1,16);
    }

    static byte[] expandCorners(byte[] profile) {
        byte[] free=new byte[34];
        for(int base=0;base<=17;base+=17)
            for(int i=0;i<=16;i++) free[base+i]=(byte)Math.round(edge(i/16.,profile,base)*16);
        return free;
    }

    public static double targetSpeed(double mass, double along, double across, double trim) {
        double speed = Math.hypot(along, across);
        double alignment = speed < .001 ? 0 : along / speed;
        double capture = speed < .001 ? 0 : Math.abs(along * Math.cos(trim) + across * Math.sin(trim)) / speed;
        // A broad following sea fills the sail without requiring a perfect bearing.
        alignment = Math.min(1,alignment / .8660254037844386);
        capture = Math.min(1,capture / .8660254037844386);
        double bonus = (.05 + .6 * Math.sqrt(Math.max(0, (1 + alignment) / 2))) * (.55 + .45 * capture);
        return 1.35 * (6 - 2 * Math.clamp((mass - 20) / 1980, 0, 1)) * (.45 + Math.min(.85, speed / 10 * bonus));
    }

    /**
     * Speed astern with the sails laid aback. The wind presses the canvas against the mast, best with the bow into it,
     * and the ship gathers way backwards. Real ships did this to leave a dock, to stop, or to turn in a tight spot.
     */
    static double sternway(double mass,double along,double across) {
        double speed=Math.hypot(along,across);
        double ahead=speed<.001 ? .5 : .5-.5*along/speed;
        return 1.35*(6-2*Math.clamp((mass-20)/1980,0,1))*(.17+.21*ahead)*(.6+.4*Math.min(1,speed/8));
    }
    /** Positive is a push toward the stern. A ship still going ahead gets the whole push as a brake. */
    static double backing(double mass,double area,double forward,double target) {
        double push=acceleration(mass,area,-forward,target)*.7;
        return forward>0 ? push*(1+Math.min(.6,forward*.2)) : push;
    }
    /** What a square sail makes of this wind at this brace, against its best brace, from 0 to 1. */
    static double braced(double along,double across,double trim) {
        double speed=Math.hypot(along,across);
        if(speed<.001) return 0;
        double capture=Math.abs(along*Math.cos(trim)+across*Math.sin(trim))/speed;
        return .55+.45*Math.min(1,capture/.8660254037844386);
    }

    static double dryFraction(double freeboard,double drop) {
        return Math.clamp((freeboard-.07)/Math.max(.27,drop),0,1);
    }

    public static double acceleration(double mass, double area, double forward, double target) {
        if (mass <= 0 || area <= 0 || target <= 0) return 0;
        double ratio = Math.max(0, forward) / target;
        return Math.min(MAX_SAIL_ACCELERATION, THRUST_PER_AREA * area / mass) * Math.max(0, 1 - ratio * ratio);
    }

    // Extra canvas sustains thrust against drag at speed, even if launch acceleration is capped.
    static double combinedAcceleration(double mass,double total,double strongest,double forward,double target) {
        if (strongest<=0 || total<=0 || target<=0) return 0;
        double reserve=Math.clamp(total/strongest-1,0,2);
        double ratio=Math.clamp(forward/target,0,1);
        return Math.min(MAX_SAIL_ACCELERATION,acceleration(mass,total,forward,target)*(1+reserve*ratio*ratio));
    }

    // The blade and keel form a couple. The blade sees the velocity at the stern,
    // so its own rotation reduces incidence as the vessel enters the turn.
    static double rudderLoad(double acrossBlade, double depth, double health) {
        return Math.clamp(-acrossBlade * 1.65, -4.5, 4.5)
                * Math.clamp(depth, 0, 1) * Math.clamp(health, 0, 1);
    }

    public static double lateral(double forward, double slip, double angle, double immersion) {
        return Math.clamp((-forward * Math.sin(angle) - slip) * .65, -2, 2) * Math.clamp(immersion, 0, 1);
    }

    // Segment in the coordinate frame of the spar, with positive y pointing down.
    static boolean hit(int cut,byte[] profile,double width,double height,double x,double y,double z,
                       double dx,double dy,double dz) {
        if (height <= 0 || Math.abs(dz)<1e-8) return false;
        double t = -z/dz;
        if (t<=0 || t>1) return false;
        double v = (y+t*dy)/height;
        if (v<0 || v>1) return false;
        double u = (x+t*dx)/width+.5;
        double span = span(cut,v,profile);
        return Math.abs(u-.5-offset(cut,v,profile))<=span/2+1e-9;
    }
}
