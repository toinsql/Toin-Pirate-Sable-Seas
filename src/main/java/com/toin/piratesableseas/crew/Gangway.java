package com.toin.piratesableseas.crew;

import dev.ryanhcode.sable.sublevel.*;
import it.unimi.dsi.fastutil.longs.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** Two hulls side by side: where to lie, how much water is between them, and where the crew jumps across. */
final class Gangway {
    /** Farthest leap from rail to rail. */
    private static final double LEAP=8.5;
    final CrewShip crew;
    final ServerSubLevel other;
    final DeckMap ground;
    private int side;
    private double gap=Double.MAX_VALUE;
    private Beam own,theirs;
    private long measured=Long.MIN_VALUE;

    Gangway(CrewShip crew,ServerSubLevel other) {
        this.crew=crew;
        this.other=other;
        ground=new DeckMap(crew.level);
    }
    double gap() { return gap; }

    /** Middle of a hull and half its width at the water, in its own grid. */
    private record Beam(Vec3 middle,double half,boolean long_) {
        static Beam of(ServerLevel level,ServerSubLevel ship,double surface) {
            var box=ship.getPlot().getBoundingBox();
            boolean z=box.maxZ()-box.minZ()>=box.maxX()-box.minX();
            var p=ship.logicalPose().position();
            int y=(int)Math.floor(ship.logicalPose().transformPositionInverse(new Vector3d(p.x(),surface+.4,p.z())).y);
            int a0=z?box.minX():box.minZ(),a1=z?box.maxX():box.maxZ(),l0=z?box.minZ():box.minX(),l1=z?box.maxZ():box.maxX();
            int lo=Integer.MAX_VALUE,hi=Integer.MIN_VALUE;
            var at=new BlockPos.MutableBlockPos();
            for(int l=l0+(l1-l0)/4;l<=l1-(l1-l0)/4;l++) for(int h=0;h<2;h++) for(int a=a0;a<=a1;a++) {
                if(a>=lo && a<=hi) continue;
                if(!level.getBlockState(at.set(z?a:l,y+h,z?l:a)).blocksMotion()) continue;
                lo=Math.min(lo,a);
                hi=Math.max(hi,a);
            }
            if(lo>hi) { lo=a0; hi=a1; }
            double mid=(lo+hi+1)*.5,along=(l0+l1+1)*.5;
            return new Beam(new Vec3(z?mid:along,y,z?along:mid),(hi-lo+1)*.5,z);
        }
    }

    /** Lies abeam with that much water in between, on the side she came from. */
    void approach(double room) {
        var level=crew.level;
        long now=level.getGameTime();
        ground.refresh();
        if(own==null || now-measured>200 || now<measured) {
            measured=now;
            double sea=crew.fleet.surface(crew.position().x,crew.position().y,crew.position().z);
            own=Beam.of(level,crew.ship,sea);
            theirs=Beam.of(level,other,sea);
        }
        var pose=other.logicalPose();
        var middle=Sailor.world(other,theirs.middle);
        var axis=pose.transformNormal(new Vector3d(theirs.long_?0:1,0,theirs.long_?1:0));
        double lie=Seamanship.heading(axis.x,axis.z);
        var way=other.latestLinearVelocity;
        // With way on her the bow points where she goes. At rest whichever end is closer will do.
        double ahead=way.x*axis.x+way.z*axis.z;
        if(Math.abs(ahead)>.8?ahead<0:Math.abs(Seamanship.wrap(lie-crew.heading()))>90) lie=Seamanship.wrap(lie+180);
        double ax=-Seamanship.z(lie),az=Seamanship.x(lie);
        var here=Sailor.world(crew.ship,own.middle);
        double off=(here.x-middle.x)*ax+(here.z-middle.z)*az;
        if(side==0 || Math.abs(off)>theirs.half+own.half+14) side=off>=0?1:-1;
        double beam=side*(theirs.half+own.half+room);
        // The hull turns around its centre of mass, which is rarely its middle.
        var p=crew.position();
        var spot=new Vec3(middle.x+ax*beam+p.x-here.x,0,middle.z+az*beam+p.z-here.z);
        crew.pilot.moor(spot,new Vec3(way.x,0,way.z),lie,other);
        double along=(here.x-middle.x)*Seamanship.x(lie)+(here.z-middle.z)*Seamanship.z(lie);
        double water=Math.abs(off)-theirs.half-own.half,past=Math.max(0,Math.abs(along)-crew.length()*.5-reach(other)*.5);
        gap=Math.hypot(Math.max(0,water),past);
    }
    private static double reach(ServerSubLevel ship) {
        var box=ship.getPlot().getBoundingBox();
        return Math.max(box.maxX()-box.minX(),box.maxZ()-box.minZ())+1;
    }

    /** Standing places under open sky around a point of the world, the closest first. */
    private static List<BlockPos> ledges(ServerLevel level,ServerSubLevel ship,DeckMap map,Vec3 to) {
        var p=ship.logicalPose().transformPositionInverse(new Vector3d(to.x,to.y,to.z));
        var middle=BlockPos.containing(p.x,p.y,p.z);
        var found=new TreeMap<Double,BlockPos>();
        var at=new BlockPos.MutableBlockPos();
        for(int y=-6;y<=5;y++) for(int x=-12;x<=12;x++) for(int z=-12;z<=12;z++) {
            double dx=middle.getX()+x+.5-p.x,dy=middle.getY()+y-p.y,dz=middle.getZ()+z+.5-p.z,d=dx*dx+dz*dz+dy*dy*2;
            if(d>=13*13) continue;
            at.set(middle.getX()+x,middle.getY()+y,middle.getZ()+z);
            if(!map.stands(at) || map.ladder(at)) continue;
            boolean open=true;
            for(int up=2;up<5 && open;up++) open=level.getBlockState(at.above(up)).getCollisionShape(level,at.above(up)).isEmpty();
            if(open) found.put(d,at.immutable());
        }
        return List.copyOf(found.values());
    }
    /** The part of a ship where people live. A runner or a bowsprit is closer to the other rail, but it leads nowhere. */
    private LongSet mainland(ServerSubLevel ship,DeckMap map,List<BlockPos> ledges) {
        long now=crew.level.getGameTime();
        var known=land.get(ship);
        if(known!=null && now-known.read<200 && now>=known.read && ledges.stream().anyMatch(c->known.cells.contains(c.asLong()))) return known.cells;
        LongSet best=LongSets.EMPTY_SET;
        var seen=new LongOpenHashSet();
        int tries=0;
        for(var cell:ledges) {
            if(seen.contains(cell.asLong())) continue;
            var part=map.region(cell);
            seen.addAll(part);
            if(part.size()>best.size()) best=part;
            if(++tries>=6 || best.size()>400) break;
        }
        land.put(ship,new Land(best,now,new LongOpenHashSet(),new LongOpenHashSet()));
        return best;
    }
    private record Land(LongSet cells,long read,LongSet good,LongSet trap) {}
    private final Map<ServerSubLevel,Land> land=new IdentityHashMap<>();
    private BlockPos ledge(ServerSubLevel ship,DeckMap map,Vec3 to) {
        var near=ledges(crew.level,ship,map,to);
        var main=mainland(ship,map,near);
        var home=land.get(ship);
        for(var cell:near) {
            long key=cell.asLong();
            if(!main.contains(key) || home.trap.contains(key)) continue;
            if(home.good.contains(key)) return cell;
            // From the rail one can drop to a runner, but nobody climbs back up from there.
            var part=map.region(cell);
            if(part.size()*4>=main.size()) { home.good.add(key); return cell; }
            home.trap.addAll(part);
        }
        return null;
    }
    /** Where somebody who jumps from there comes down. */
    BlockPos landing(Vec3 from) { return ledge(other,ground,from); }
    /** Takes a hand one step closer to standing on the other deck. */
    boolean over(Sailor s) { return cross(s,crew.ship,crew.deck,other,ground); }
    boolean back(Sailor s) { return cross(s,other,ground,crew.ship,crew.deck); }
    private boolean cross(Sailor s,ServerSubLevel from,DeckMap floor,ServerSubLevel to,DeckMap beyond) {
        if(s.flying() || s.free() || s.mob==null) return false;
        if(s.floor()==to) return true;
        if((crew.level.getGameTime()+s.mob.getId())%10>=5) return false;
        var landing=ledge(to,beyond,s.world());
        if(landing==null) return false;
        var mark=Sailor.world(to,beyond.point(landing));
        var edge=ledge(from,floor,mark);
        if(edge==null) return false;
        var start=floor.point(edge);
        if(s.floor()==crew.ship) s.leave();
        s.go(start);
        var here=s.world();
        // Far from the edge but close enough already: go.
        boolean set=s.local.distanceToSqr(start)<2.3 || s.arrived();
        if(!set || here.distanceTo(mark)>LEAP || Math.abs(here.y-mark.y)>6) return false;
        s.leap(to,beyond,beyond.point(landing));
        return false;
    }
}
