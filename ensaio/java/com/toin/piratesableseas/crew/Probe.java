package com.toin.piratesableseas.crew;

import com.toin.calmaria.Meter;
import com.toin.calmaria.water.*;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import org.joml.Vector3d;

/** Everything in the trials that touches Calmaria's own classes. Only loaded when the mod is there. */
final class Probe {
    static void clear() { Meter.clear(); }
    static List<String> phases(int ticks) {
        var out=new ArrayList<String>();
        for(var p:Meter.Phase.values()) { var r=Meter.read(p,ticks); if(r[2]>0) out.add(String.format(Locale.ROOT,"%s;%.3f;%.3f;%.3f",p,r[0],r[1],r[2])); }
        return out;
    }
    private static PhysicsPipeline pipeline(ServerLevel l) { return SubLevelContainer.getContainer(l).physicsSystem().getPipeline(); }
    static WaterMirror water(ServerLevel l) { return ((SeaPipeline)pipeline(l)).calmaria$water(); }

    /** The push on a ship, block by block and with nothing left out, against the one that Calmaria made. Worst gap relative to the push. */
    static double[] gap(ServerLevel l,ServerSubLevel ship) {
        var pipe=pipeline(l);
        // Once more for this very moment. The next tick starts its own sum.
        water(l).measure(pipe,List.of(ship),l.getGameTime(),s->false,s->0);
        var push=water(l).pushOn(ship);
        if(push==null) return null;
        var v=pipe.getLinearVelocity(ship,new Vector3d()); var w=pipe.getAngularVelocity(ship,new Vector3d());
        var pose=ship.logicalPose();
        var com=ship.getMassTracker().getCenterOfMass();
        var b=ship.getPlot().getBoundingBox();
        double[] want=new double[6];
        var r=new Vector3d();
        boolean small=b.maxX()-b.minX()+b.maxY()-b.minY()+b.maxZ()-b.minZ()<10;
        for(var p:BlockPos.betweenClosed(b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ())) {
            var s=l.getBlockState(p);
            if(s.isAir() || s.getCollisionShape(l,p).isEmpty()) continue;
            if(s.isCollisionShapeFullBlock(l,p)) { boolean inside=true; for(var d:Direction.values()) { var q=p.relative(d); if(!l.getBlockState(q).isCollisionShapeFullBlock(l,q)) { inside=false; break; } } if(inside) continue; }
            for(int k=0;k<(small?8:1);k++) {
                r.set(p.getX()+.5-com.x(),p.getY()+.5-com.y(),p.getZ()+.5-com.z());
                if(small) r.add((k&1)*.5-.25,(k>>1&1)*.5-.25,(k>>2)*.5-.25);
                pose.orientation().transform(r);
                double h=small?.25:.5,x=r.x+pose.position().x,y=r.y+pose.position().y,z=r.z+pose.position().z,wet=0;
                for(var q:BlockPos.betweenClosed((int)Math.floor(x-h),(int)Math.floor(y-h),(int)Math.floor(z-h),(int)Math.floor(x+h),(int)Math.floor(y+h),(int)Math.floor(z+h))) {
                    if(!l.getBlockState(q).liquid()) continue;
                    wet+=over(x-h,x+h,q.getX())*over(y-h,y+h,q.getY())*over(z-h,z+h,q.getZ());
                }
                if(wet<=0) continue;
                var speed=new Vector3d(w).cross(r).add(v).mul(-1.7*wet);
                var turn=new Vector3d(r).cross(speed);
                want[0]+=speed.x; want[1]+=speed.y; want[2]+=speed.z; want[3]+=turn.x; want[4]+=turn.y; want[5]+=turn.z;
            }
        }
        double f=0,m=0,df=0,dm=0;
        for(int i=0;i<3;i++) { f+=want[i]*want[i]; m+=want[i+3]*want[i+3]; df+=sq(want[i]-push[i]); dm+=sq(want[i+3]-push[i+3]); }
        return new double[]{Math.sqrt(df)/Math.max(1,Math.sqrt(f)),Math.sqrt(dm)/Math.max(1,Math.sqrt(m)),Math.sqrt(f),Math.sqrt(m)};
    }
    private static double sq(double x) { return x*x; }
    private static double over(double a,double b,int cell) { return Math.max(0,Math.min(b,cell+1)-Math.max(a,cell)); }

    /** Reads pieces of the world both ways. */
    static String scan(ServerLevel l,int from,int to) {
        var scan=((SeaPipeline)pipeline(l)).calmaria$scan();
        int read=0,bad=0; long fast=0,slow=0; String first="";
        for(int cx=from;cx<to;cx++) for(int cz=1;cz<9;cz++) for(int i=0;i<l.getSectionsCount();i++) {
            var section=l.getChunk(cx,cz).getSection(i);
            int y=l.getSectionYFromSectionIndex(i);
            if(section.hasOnlyAir()) continue;
            long t=System.nanoTime(); var a=scan.whole(section,cx,y,cz); fast+=System.nanoTime()-t;
            t=System.nanoTime(); var b=scan.slowly(cx,y,cz); slow+=System.nanoTime()-t;
            read++;
            for(int k=0;k<4096;k++) if(a[k]!=b[k]) { bad++; if(first.isEmpty()) first=cx+","+y+","+cz+" "+k+": "+Integer.toHexString(a[k])+" "+Integer.toHexString(b[k]); }
        }
        return String.format(Locale.ROOT,"%d pedacos, %d blocos diferentes %s, %.3f ms contra %.3f ms cada",read,bad,first,fast/1e6/Math.max(1,read),slow/1e6/Math.max(1,read));
    }
    static String rest(ServerSubLevel ship) { return com.toin.calmaria.api.Calmaria.rest(ship).name(); }
    static String why(ServerSubLevel ship) { return com.toin.calmaria.rest.RestKeeper.why(ship); }
    static List<String> report(ServerLevel l) { return com.toin.calmaria.rest.RestKeeper.of(l).report(); }
    static String counters(ServerLevel l) { var w=water(l); return w==null?"agua no motor":"pedacos poupados "+w.kept+", mandados "+w.sent+", contas "+w.passes+", reaproveitadas "+w.reused; }
}
