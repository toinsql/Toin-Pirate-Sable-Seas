package com.toin.calmaria.rest;

import com.toin.calmaria.sea.Sea;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;
import org.joml.*;
import java.lang.Math;

/**
 * What stands in for the physics of a resting ship: three springs, for heave, pitch and roll, tuned to how she answered
 * the waves while she was awake. It starts from her own place and speed and hands them back, so neither end of a rest shows.
 */
final class Raft {
    private static final double DT=.05;
    /** Places under the hull where the sea is felt, as a share of her half length and half beam. */
    private static final double[][] FEET={{0,0},{.7,0},{-.7,0},{0,.7},{0,-.7},{.6,.6},{-.6,-.6},{.6,-.6},{-.6,.6}};
    final ServerSubLevel ship;
    private final double halfX,halfZ,midX,midZ;
    /** Way that she still had on when she went to rest. It runs out within a few seconds. */
    private double x,z,wayX,wayZ,wayTurn;
    /** Heading alone. Everything else is the tilt. */
    private final Quaterniond heading=new Quaterniond();
    private double y,rise,tiltX,tiltZ,turnX,turnZ;
    /** Where she settles in flat water, and how much of the swell she takes on. */
    private double level,mean,lift,listX,listZ,meanX,meanZ,lean;
    private double heaveRate=2.4,turnRate=2.2;
    private boolean moving;
    final Pose3d pose=new Pose3d();
    final Vector3d speed=new Vector3d(),spin=new Vector3d();
    private final Quaterniond tilt=new Quaterniond();
    private final double[] sea=new double[3];
    private final double[] last={Double.NaN,0,0};

    Raft(ServerSubLevel ship,Watch watch,Vector3dc v,Vector3dc w) {
        this.ship=ship;
        var p=ship.logicalPose();
        x=p.position().x; y=p.position().y; z=p.position().z;
        var up=p.orientation().transform(new Vector3d(0,1,0));
        tilt(up,tilt);
        tiltX=angle(up)*axisX(up); tiltZ=angle(up)*axisZ(up);
        heading.set(tilt).conjugate().mul(p.orientation());
        rise=v.y(); turnX=w.x(); turnZ=w.z();
        wayX=v.x(); wayZ=v.z(); wayTurn=w.y();
        var b=ship.getPlot().getBoundingBox();
        var com=ship.getMassTracker().getCenterOfMass();
        halfX=(b.maxX()-b.minX()+1)/2.; halfZ=(b.maxZ()-b.minZ()+1)/2.;
        midX=(b.minX()+b.maxX()+1)/2.-com.x(); midZ=(b.minZ()+b.maxZ()+1)/2.-com.z();
        double small=Math.min(1,8/Math.max(4,Math.max(halfX,halfZ)));
        heaveRate=1.8+1.2*small; turnRate=1.6+1.4*small;
        if(watch!=null) { level=watch.y; mean=watch.h; lift=watch.lift; listX=watch.upZ; listZ=-watch.upX; meanX=watch.slopeX; meanZ=watch.slopeZ; lean=watch.lean; }
        else { level=y; listX=tiltX; listZ=tiltZ; }
        pose.set(p);
    }
    private static double angle(Vector3d up) { return Math.acos(Math.clamp(up.y,-1,1)); }
    private static double axisX(Vector3d up) { double n=Math.hypot(up.x,up.z); return n<1e-9?0:up.z/n; }
    private static double axisZ(Vector3d up) { double n=Math.hypot(up.x,up.z); return n<1e-9?0:-up.x/n; }
    /** The shortest turn that takes straight up to this direction. */
    private static void tilt(Vector3d up,Quaterniond out) { out.identity().rotationTo(0,1,0,up.x,up.y,up.z); }

    /** Mean height and slope of the sea under a ship: height, change per block to the east and to the south. */
    static boolean feel(ServerLevel l,double cx,double cz,Quaterniond heading,double halfX,double halfZ,double[] out) {
        var foot=new Vector3d();
        double h=0,hx=0,hz=0,xx=0,zz=0,xz=0;
        for(var f:FEET) {
            heading.transform(foot.set(f[0]*halfX,0,f[1]*halfZ));
            double s=Sea.get().height(l,cx+foot.x,cz+foot.z);
            if(Double.isNaN(s)) return false;
            h+=s; hx+=s*foot.x; hz+=s*foot.z; xx+=foot.x*foot.x; zz+=foot.z*foot.z; xz+=foot.x*foot.z;
        }
        double det=xx*zz-xz*xz;
        out[0]=h/FEET.length;
        out[1]=det<1e-6?0:(hx*zz-hz*xz)/det;
        out[2]=det<1e-6?0:(hz*xx-hx*xz)/det;
        return true;
    }
    /** Whether the sea moves her at all. A ship on the beach or on a joint lies still. */
    boolean lifts() { return lift>.05 || lean>.05; }
    void freeze() { lift=lean=0; }
    /** Whether she changed her place in this tick. */
    boolean stirs() { return moving || speed.lengthSquared()+spin.lengthSquared()>0; }
    /** One tick of swell. */
    void swing(ServerLevel l) {
        moving=true;
        double goal=level,goalX=listX,goalZ=listZ,follow=0,followX=0,followZ=0;
        var mid=heading.transform(new Vector3d(midX,0,midZ));
        if((lift>0 || lean>0) && feel(l,x+mid.x,z+mid.z,heading,halfX,halfZ,sea)) {
            goal+=lift*(sea[0]-mean);
            // A sea that rises to the south turns the ship about the axis to the west, and so on.
            goalX-=lean*Math.atan(sea[2]-meanZ);
            goalZ+=lean*Math.atan(sea[1]-meanX);
            if(!Double.isNaN(last[0])) { follow=lift*(sea[0]-last[0])/DT; followX=-lean*(sea[2]-last[2])/DT; followZ=lean*(sea[1]-last[1])/DT; }
            last[0]=sea[0]; last[1]=sea[1]; last[2]=sea[2];
        }
        rise+=DT*(heaveRate*heaveRate*(goal-y)+2*.75*heaveRate*(follow-rise));
        turnX+=DT*(turnRate*turnRate*(goalX-tiltX)+2*.6*turnRate*(followX-turnX));
        turnZ+=DT*(turnRate*turnRate*(goalZ-tiltZ)+2*.6*turnRate*(followZ-turnZ));
        y+=DT*rise; tiltX+=DT*turnX; tiltZ+=DT*turnZ;
        glide(.94);
        place();
    }
    /** Stays as she lies. */
    void hold() {
        moving=false; last[0]=Double.NaN;
        y+=DT*rise; tiltX+=DT*turnX; tiltZ+=DT*turnZ;
        rise*=.85; turnX*=.85; turnZ*=.85;
        glide(.85);
        place();
    }
    private void glide(double left) {
        x+=DT*wayX; z+=DT*wayZ;
        if(wayTurn!=0) heading.rotateLocalY(DT*wayTurn);
        wayX*=left; wayZ*=left; wayTurn*=left;
        if(Math.abs(wayX)+Math.abs(wayZ)+Math.abs(wayTurn)<1e-3) wayX=wayZ=wayTurn=0;
        if(Math.abs(rise)+Math.abs(turnX)+Math.abs(turnZ)<1e-4) rise=turnX=turnZ=0;
    }
    private void place() {
        double a=Math.hypot(tiltX,tiltZ);
        if(a<1e-9) tilt.identity(); else tilt.identity().rotateAxis(a,tiltX/a,0,tiltZ/a);
        pose.position().set(x,y,z);
        tilt.mul(heading,pose.orientation());
        speed.set(wayX,rise,wayZ);
        spin.set(turnX,wayTurn,turnZ);
    }
    /** Something the springs were not made for: she would lie on her side or shoot out of the water. */
    boolean strained() { return Math.abs(rise)>5 || Math.hypot(tiltX-listX,tiltZ-listZ)>.6 || !Double.isFinite(y+tiltX+tiltZ); }
}
