package com.toin.piratesableseas.giants;

import com.toin.piratesableseas.crew.CrewFleet;
import com.toin.piratesableseas.giants.body.Shape;
import com.toin.piratesableseas.hull.HullDamageManager;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.*;
import org.joml.Vector3d;

/** Where a body meets a ship. Ships are Sable's own rigid bodies: here they get pushed, rocked and holed. */
public final class Ships {
    private Ships() {}

    public static ServerSubLevel under(Entity e) {
        return Sable.HELPER.getTrackingOrVehicleSubLevel(e) instanceof ServerSubLevel s && !s.isRemoved()?s:null;
    }
    /** Whether a deck carries it this very tick. Sable remembers the last ship somebody stood on until they land on something it knows. */
    static boolean holds(Entity e) {
        var x=(EntityMovementExtension)e;
        var info=x.sable$getCollisionInfo();
        return x.sable$getTrackingSubLevel()!=null && info!=null && info.verticalCollisionBelow;
    }
    /** Within a ship and still counted as hers, feet on the deck or in the air over it. */
    public static boolean inside(Entity e) {
        var ship=((EntityMovementExtension)e).sable$getTrackingSubLevel();
        if(ship==null || ship.isRemoved()) return false;
        var b=ship.boundingBox();
        return e.getX()>b.minX()-1 && e.getX()<b.maxX()+1 && e.getY()>b.minY()-1 && e.getY()<b.maxY()+3 && e.getZ()>b.minZ()-1 && e.getZ()<b.maxZ()+1;
    }
    /** Feet on a body: the ship they came from stops dragging them along. */
    static void release(Entity e) {
        var x=(EntityMovementExtension)e;
        if(x.sable$getTrackingSubLevel()!=null) x.sable$setTrackingSubLevel(null);
        if(e instanceof LivingEntityMovementExtension l) l.sable$getInheritedVelocity().zero();
    }
    public static List<ServerSubLevel> near(ServerLevel level,AABB box) {
        var all=SubLevelContainer.getContainer(level);
        if(all==null) return List.of();
        List<ServerSubLevel> out=null;
        for(var s:all.queryIntersecting(new BoundingBox3d(box))) if(s instanceof ServerSubLevel ship && !ship.isRemoved()) {
            if(out==null) out=new ArrayList<>();
            out.add(ship);
        }
        return out==null?List.of():out;
    }
    /** Whether the sea has hold of it: not an airship passing over, nor an anchor on the bottom. */
    public static boolean afloat(ServerLevel level,ServerSubLevel ship) {
        var b=ship.boundingBox();
        double sea=Waters.surface(level,(b.minX()+b.maxX())*.5,(b.minZ()+b.maxZ())*.5);
        return b.minY()<sea+1.5 && b.maxY()>sea-6;
    }
    public static Vec3 centre(ServerSubLevel ship) { var p=ship.logicalPose().position(); return new Vec3(p.x(),p.y(),p.z()); }
    public static double mass(ServerSubLevel ship) { var t=ship.getMassTracker(); return t==null?0:t.getMass(); }
    /** Blocks over the water from a point to the side of the hull. The box turns with the ship. */
    public static double gap(ServerSubLevel ship,Vec3 from) {
        var plot=ship.getPlot().getBoundingBox();
        if(plot==null) return Math.hypot(from.x-centre(ship).x,from.z-centre(ship).z);
        var q=ship.logicalPose().transformPositionInverse(new Vector3d(from.x,centre(ship).y,from.z));
        return Math.hypot(Math.max(0,Math.max(plot.minX()-q.x,q.x-plot.maxX()-1)),Math.max(0,Math.max(plot.minZ()-q.z,q.z-plot.maxZ()-1)));
    }
    /** Half of the longest side. */
    public static double half(ServerSubLevel ship) {
        var plot=ship.getPlot().getBoundingBox();
        return plot==null?8:(Math.max(plot.maxX()-plot.minX(),plot.maxZ()-plot.minZ())+1)*.5;
    }
    /** Adds speed, in metres per second, as if pushed at a point: a push far from the middle also turns the ship. */
    public static void push(ServerSubLevel ship,Vec3 at,Vec3 speed) {
        var body=RigidBodyHandle.of(ship);
        if(body==null || !body.isValid()) return;
        var c=centre(ship);
        var box=ship.boundingBox();
        double size=Math.max(4,Math.max(box.maxX()-box.minX(),box.maxZ()-box.minZ())*.5);
        var arm=new Vector3d(at.x-c.x,at.y-c.y,at.z-c.z);
        var v=new Vector3d(speed.x,speed.y,speed.z);
        // A solid block of that size: turning is worth what the lever is worth.
        var spin=new Vector3d(arm).cross(v).mul(1.6/(size*size));
        if(spin.length()>.9) spin.normalize(.9);
        if(v.length()>14) v.normalize(14);
        if(v.isFinite() && spin.isFinite()) body.addLinearAndAngularVelocity(v,spin);
    }
    public static Vec3 speed(ServerSubLevel ship) { var v=ship.latestLinearVelocity; return new Vec3(v.x/20,v.y/20,v.z/20); }

    /** Pours water into the hold. how much: share of the whole hold. */
    public static void pour(ServerLevel level,ServerSubLevel ship,double much) {
        var id=ship.getUniqueId().toString();
        var hold=com.toin.piratesableseas.flood.ShipFloodManager.status(level,id);
        if(hold==null || hold.interiorCells()==0 || !GiantsConfig.get(GiantsConfig.hurtShips)) return;
        double now=hold.volume()/hold.interiorCells();
        com.toin.piratesableseas.flood.ShipFloodManager.fill(level,id,(float)Math.min(.92,now+much));
    }
    /** The highest block over a column of the ship picked at random, or null. That is what a storm hits. */
    public static BlockPos crown(ServerLevel level,ServerSubLevel ship,net.minecraft.util.RandomSource dice) {
        var plot=ship.getPlot().getBoundingBox();
        if(plot==null) return null;
        return crown(level,ship,plot.minX()+dice.nextInt(plot.maxX()-plot.minX()+1),plot.minZ()+dice.nextInt(plot.maxZ()-plot.minZ()+1));
    }
    /** The highest block of one column of its plot, or null. */
    public static BlockPos crown(ServerLevel level,ServerSubLevel ship,int x,int z) {
        var plot=ship.getPlot().getBoundingBox();
        if(plot==null || x<plot.minX() || x>plot.maxX() || z<plot.minZ() || z>plot.maxZ()) return null;
        var pos=new BlockPos.MutableBlockPos(x,plot.maxY(),z);
        for(int y=plot.maxY();y>=plot.minY();y--) if(!level.getBlockState(pos.setY(y)).isAir()) return pos.immutable();
        return null;
    }
    /** From a block of the ship to the world. */
    public static Vec3 out(ServerSubLevel ship,BlockPos pos,double up) {
        var w=ship.logicalPose().transformPosition(new Vector3d(pos.getX()+.5,pos.getY()+up,pos.getZ()+.5));
        return new Vec3(w.x,w.y,w.z);
    }
    /** Whether something of the ship is over its head. */
    public static boolean covered(ServerLevel level,ServerSubLevel ship,Entity e) {
        var plot=ship.getPlot().getBoundingBox();
        if(plot==null) return false;
        var p=ship.logicalPose().transformPositionInverse(new Vector3d(e.getX(),e.getEyeY(),e.getZ()));
        var pos=new BlockPos.MutableBlockPos();
        for(int y=(int)Math.floor(p.y)+1;y<=plot.maxY();y++) if(level.getBlockState(pos.set(p.x,y,p.z)).blocksMotion()) return true;
        return false;
    }
    /** Where the bow or the stern points, flat, by the longest side of the hull. */
    public static Vec3 keel(ServerSubLevel ship) {
        var plot=ship.getPlot().getBoundingBox();
        boolean along=plot!=null && plot.maxX()-plot.minX()>plot.maxZ()-plot.minZ();
        var d=ship.logicalPose().transformNormal(new Vector3d(along?1:0,0,along?0:1));
        double l=Math.hypot(d.x,d.z)+1e-9;
        return new Vec3(d.x/l,0,d.z/l);
    }
    /** Looks for a block of the ship near a place of the world. */
    public static Vec3 seek(ServerLevel level,ServerSubLevel ship,Vec3 near,int range,java.util.function.Predicate<net.minecraft.world.level.block.state.BlockState> what) {
        var pose=ship.logicalPose();
        var p=pose.transformPositionInverse(new Vector3d(near.x,near.y,near.z));
        var c=BlockPos.containing(p.x,p.y,p.z);
        for(var q:BlockPos.betweenClosed(c.offset(-range,-range,-range),c.offset(range,range,range))) if(what.test(level.getBlockState(q))) {
            var w=pose.transformPosition(new Vector3d(q.getX()+.5,q.getY()+.5,q.getZ()+.5));
            return new Vec3(w.x,w.y,w.z);
        }
        return null;
    }
    /** Blocks of a ship in a ball of the world take a blow. Returns how many blocks were in reach. */
    public static int smash(ServerLevel level,ServerSubLevel ship,Vec3 at,double radius,double power,Entity by) {
        var pose=ship.logicalPose();
        var p=pose.transformPositionInverse(new Vector3d(at.x,at.y,at.z));
        int r=(int)Math.ceil(radius),found=0;
        var pos=new BlockPos.MutableBlockPos();
        BlockPos first=null;
        boolean hurts=GiantsConfig.get(GiantsConfig.hurtShips);
        double force=power*GiantsConfig.get(GiantsConfig.hull);
        for(int x=-r;x<=r;x++) for(int y=-r;y<=r;y++) for(int z=-r;z<=r;z++) {
            if(x*x+y*y+z*z>radius*radius) continue;
            pos.set(p.x+x,p.y+y,p.z+z);
            var state=level.getBlockState(pos);
            if(state.isAir() || !state.blocksMotion()) continue;
            found++;
            if(first==null) first=pos.immutable();
            if(hurts && force>0) HullDamageManager.impact(level,pos.immutable(),null,force,1-.5*Math.sqrt(x*x+y*y+z*z)/radius);
        }
        if(first!=null && by!=null) CrewFleet.struck(level,first,by);
        return found;
    }

    /** Bodies and hulls push each other every tick. */
    static void meet(ServerLevel level,Giant g) {
        var s=g.solid;
        var before=g.earlier;
        g.earlier=s;
        if(s==null || before==null) return;
        for(var ship:near(level,new AABB(s.minX,s.minY,s.minZ,s.maxX,s.maxY,s.maxZ))) touch(level,g,before,s,ship);
    }
    private static void touch(ServerLevel level,Giant g,Shape before,Shape s,ServerSubLevel ship) {
        var box=ship.boundingBox();
        var pose=ship.logicalPose();
        var q=new Vector3d();
        double nx=0,ny=0,nz=0,px=0,py=0,pz=0,vx=0,vy=0,vz=0;
        int n=0;
        BlockPos hit=null;
        Vec3 where=null;
        for(int i=0;i<s.body.hunks.length && n<48;i++) {
            if(s.reach(i)==0) continue;
            var c=s.middle(i);
            double r=s.reach(i)+1;
            if(c[0]+r<box.minX() || c[0]-r>box.maxX() || c[1]+r<box.minY() || c[1]-r>box.maxY() || c[2]+r<box.minZ() || c[2]-r>box.maxZ()) continue;
            var a=s.corners(i);
            var b=before.corners(i);
            int step=a.length>60?6:3;
            for(int k=0;k<a.length;k+=step) {
                double x=s.x+a[k],y=s.y+a[k+1],z=s.z+a[k+2];
                if(x<box.minX() || x>box.maxX() || y<box.minY() || y>box.maxY() || z<box.minZ() || z>box.maxZ()) continue;
                pose.transformPositionInverse(q.set(x,y,z));
                var pos=BlockPos.containing(q.x,q.y,q.z);
                var state=level.getBlockState(pos);
                if(state.isAir() || !state.blocksMotion()) continue;
                double ox=x-c[0],oy=y-c[1],oz=z-c[2],l=Math.sqrt(ox*ox+oy*oy+oz*oz)+1e-6;
                nx+=ox/l; ny+=oy/l; nz+=oz/l;
                px+=x; py+=y; pz+=z;
                vx+=x-before.x-b[k]; vy+=y-before.y-b[k+1]; vz+=z-before.z-b[k+2];
                if(hit==null) { hit=pos; where=new Vec3(x,y,z); }
                n++;
            }
        }
        if(n==0) return;
        px/=n; py/=n; pz/=n;
        // The pieces around the ship say which way is out; with all of them against each other, away from the body's middle.
        double l=Math.sqrt(nx*nx+ny*ny+nz*nz);
        var at=centre(ship);
        if(l<n*.15) { nx=at.x-px; ny=.3; nz=at.z-pz; l=Math.sqrt(nx*nx+ny*ny+nz*nz)+1e-6; }
        nx/=l; ny/=l; nz/=l;
        var own=speed(ship);
        double close=(vx/n-own.x)*nx+(vy/n-own.y)*ny+(vz/n-own.z)*nz;
        double heavy=g.weight(),share=heavy/(heavy+mass(ship));
        // Enough to match speeds, plus a little to come apart.
        double kick=(Math.max(0,close)*1.05+Math.min(.09,.012*n))*20*share;
        // A hull that already runs from it isn't bulldozed any faster, and whoever leans on a hull slows down.
        kick=Math.min(kick,9)*Math.clamp(1.4-(own.x*nx+own.y*ny+own.z*nz)*20/8,0,1);
        if(!g.thrown) g.speed*=.84;
        var shove=new Vec3(nx*kick,Math.clamp(ny*kick,-2.5,5),nz*kick);
        // Leaning on a hull tick after tick would roll any ship over: past a heel, only a blow or a leap may go on turning it.
        if(g.thrown || pose.transformNormal(q.set(0,1,0)).y>.92) push(ship,new Vec3(px,py,pz),shove);
        else { push(ship,new Vec3(px,at.y,pz),new Vec3(shove.x,0,shove.z)); push(ship,at,new Vec3(0,shove.y,0)); }
        double back=(1-share)*Math.max(0,close)+.02*(1-share);
        g.shoved(new Vec3(-nx*back,-ny*back*.5,-nz*back));
        double hard=close*20*g.ram();
        if(hard>5 && level.getGameTime()-g.lastBump>8) {
            g.lastBump=level.getGameTime();
            smash(level,ship,where,Math.min(2.6,1+hard*.08),hard,g);
            GiantSounds.play(level,where,GiantSounds.CRACK,2.2f,.7f);
            Fx.send(level,Fx.Kind.DEBRIS,where,new Vec3(nx,ny,nz),1.4,0x9a7650,26);
            Fx.send(level,Fx.Kind.SHAKE,where,.8);
            g.rammed(ship,where,hard);
        }
    }
}
