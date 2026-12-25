package com.toin.calmaria.rest;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;
import org.joml.*;
import java.lang.Math;

/** The last few seconds of a ship that may soon rest: where she lay and how she answered the sea. */
final class Watch {
    /** Ticks between two looks, and looks that are kept. */
    static final int STEP=4,KEPT=100;
    private final double[][] seen=new double[KEPT][];
    private int n;
    /** Means of the ship's height and lean and of the sea, and how much of the sea's swing the ship had. */
    double y,h,upX,upZ,slopeX,slopeZ,lift,lean;
    /** How far she got around in that time, and how much she sank or rose for good. */
    double wander,sink,yaw;

    void clear() { n=0; }
    int ticks() { return Math.min(n,KEPT)*STEP; }
    void look(ServerLevel l,ServerSubLevel ship,double[] sea) {
        var p=ship.logicalPose();
        var up=p.orientation().transform(new Vector3d(0,1,0));
        var bow=p.orientation().transform(new Vector3d(1,0,0));
        var b=ship.getPlot().getBoundingBox();
        var com=ship.getMassTracker().getCenterOfMass();
        var heading=new Quaterniond().rotationY(Math.atan2(-bow.z,bow.x));
        var mid=heading.transform(new Vector3d((b.minX()+b.maxX()+1)/2.-com.x(),0,(b.minZ()+b.maxZ()+1)/2.-com.z()));
        if(!Raft.feel(l,p.position().x+mid.x,p.position().z+mid.z,heading,(b.maxX()-b.minX()+1)/2.,(b.maxZ()-b.minZ()+1)/2.,sea)) sea[0]=sea[1]=sea[2]=0;
        seen[n++%KEPT]=new double[]{p.position().x,p.position().y,p.position().z,up.x,up.z,Math.atan2(-bow.z,bow.x),sea[0],sea[1],sea[2]};
    }
    /** Works out the means over the last ticks. */
    void sum(int ticks) {
        int many=Math.min(Math.min(n,KEPT),Math.max(4,ticks/STEP));
        double[] mean=new double[9],low=new double[9],high=new double[9];
        java.util.Arrays.fill(low,1e18); java.util.Arrays.fill(high,-1e18);
        double first=0,second=0,turn=0,left=0,right=0;
        double start=seen[Math.floorMod(n-1,KEPT)][5];
        for(int i=0;i<many;i++) {
            var s=seen[Math.floorMod(n-1-i,KEPT)];
            for(int k=0;k<9;k++) { mean[k]+=s[k]/many; low[k]=Math.min(low[k],s[k]); high[k]=Math.max(high[k],s[k]); }
            if(i<many/2) second+=(s[1]-s[6])/(many/2); else if(i>=many-many/2) first+=(s[1]-s[6])/(many/2);
            turn=Math.IEEEremainder(s[5]-start,2*Math.PI); left=Math.min(left,turn); right=Math.max(right,turn);
        }
        double vy=0,vh=0,vu=0,vs=0;
        for(int i=0;i<many;i++) {
            var s=seen[Math.floorMod(n-1-i,KEPT)];
            vy+=sq(s[1]-mean[1]); vh+=sq(s[6]-mean[6]); vu+=sq(s[3]-mean[3])+sq(s[4]-mean[4]); vs+=sq(s[7]-mean[7])+sq(s[8]-mean[8]);
        }
        y=mean[1]; upX=mean[3]; upZ=mean[4]; h=mean[6]; slopeX=mean[7]; slopeZ=mean[8];
        lift=vh/many<4e-4?0:Math.clamp(Math.sqrt(vy/vh),0,1.15);
        lean=vs/many<1e-6?0:Math.clamp(Math.sqrt(vu/vs),0,1.2);
        wander=Math.hypot(high[0]-low[0],high[2]-low[2]);
        sink=second-first;
        yaw=right-left;
    }
    private static double sq(double v) { return v*v; }
}
