package com.toin.piratesableseas.crew;

/** Create Big Cannons flight, in blocks and ticks. No Minecraft types, so the solver runs in plain tests. */
public final class Ballistics {
    /** Gravity is negative downwards. Drag is per tick, against speed or against its square. */
    public record Shell(double gravity,double drag,boolean quadratic) {
        public static final Shell SHOT=new Shell(-.05,.01,false);
    }
    public record Flight(double ticks,double height) {}
    /** Pitch and yaw in radians, yaw measured from +Z towards -X as Minecraft does. */
    public record Aim(double yaw,double pitch,double ticks,double x,double y,double z) {}
    private static final int LIMIT=400;
    private Ballistics() {}

    /** Height and time when the shot crosses that horizontal range, or null when it falls short. */
    public static Flight fly(double range,double pitch,double speed,Shell shell) {
        double u=speed*Math.cos(pitch),v=speed*Math.sin(pitch),x=0,y=0;
        for(int t=0;t<LIMIT;t++) {
            double velocity=Math.sqrt(u*u+v*v);
            if(velocity<1e-6) return null;
            double force=Math.min(velocity,shell.drag*velocity*(shell.quadratic?velocity:1));
            double au=-u/velocity*force,av=-v/velocity*force+shell.gravity;
            double nx=x+u+.5*au,ny=y+v+.5*av;
            if(nx>=range) {
                double part=(range-x)/Math.max(1e-9,nx-x);
                return new Flight(t+part,y+(ny-y)*part);
            }
            if(nx<=x || ny<-256) return null;
            x=nx; y=ny; u+=au; v+=av;
        }
        return null;
    }

    /** Lowest pitch that reaches a point, or NaN when it is out of reach. */
    public static double pitch(double range,double height,double speed,Shell shell,double lowest,double highest) {
        double previous=lowest,step=Math.toRadians(2.5);
        Flight before=fly(range,previous,speed,shell);
        if(before!=null && before.height>=height) return before.height-height<.35?previous:Double.NaN;
        for(double next=lowest+step;next<=highest+1e-9;next+=step) {
            var now=fly(range,next,speed,shell);
            if(now!=null && now.height>=height) {
                double lo=previous,hi=next;
                for(int i=0;i<18;i++) {
                    double mid=(lo+hi)*.5;
                    var probe=fly(range,mid,speed,shell);
                    if(probe!=null && probe.height>=height) hi=mid; else lo=mid;
                }
                return hi;
            }
            // Past the arc's best angle the height only falls again.
            if(now!=null && before!=null && now.height<before.height) return Double.NaN;
            previous=next;
            before=now;
        }
        return Double.NaN;
    }

    /**
     * Aim at a moving mark from a moving muzzle. Both velocities are in blocks per tick,
     * and the shot keeps the ship's own way on leaving the barrel.
     */
    public static Aim solve(double dx,double dy,double dz,double vx,double vy,double vz,
            double shipX,double shipY,double shipZ,double speed,Shell shell,double lowest,double highest) {
        double rx=vx-shipX,ry=vy-shipY,rz=vz-shipZ;
        double t=Math.sqrt(dx*dx+dy*dy+dz*dz)/speed;
        Aim aim=null;
        for(int i=0;i<6;i++) {
            double x=dx+rx*t,y=dy+ry*t,z=dz+rz*t;
            double range=Math.sqrt(x*x+z*z);
            if(range<.5) return null;
            double pitch=pitch(range,y,speed,shell,lowest,highest);
            if(Double.isNaN(pitch)) return null;
            var flight=fly(range,pitch,speed,shell);
            if(flight==null) return null;
            aim=new Aim(Math.atan2(-x,z),pitch,flight.ticks,dx+vx*flight.ticks,dy+vy*flight.ticks,dz+vz*flight.ticks);
            if(Math.abs(flight.ticks-t)<.02) break;
            t=flight.ticks;
        }
        return aim;
    }

    /** Farthest level range for the given elevation limit. Used once per gun type to know when to open fire. */
    public static double reach(double speed,Shell shell,double highest) {
        double best=0;
        for(double pitch=0;pitch<=highest+1e-9;pitch+=Math.toRadians(2.5)) {
            double u=speed*Math.cos(pitch),v=speed*Math.sin(pitch),x=0,y=0;
            for(int t=0;t<LIMIT && y>=0;t++) {
                double velocity=Math.sqrt(u*u+v*v);
                double force=Math.min(velocity,shell.drag*velocity*(shell.quadratic?velocity:1));
                double au=-u/velocity*force,av=-v/velocity*force+shell.gravity;
                x+=u+.5*au; y+=v+.5*av; u+=au; v+=av;
            }
            best=Math.max(best,x);
        }
        return best;
    }
}
