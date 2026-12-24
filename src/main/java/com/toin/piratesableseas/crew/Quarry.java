package com.toin.piratesableseas.crew;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.*;
import java.util.*;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** What the captain knows about whoever is being hunted or run from. */
final class Quarry {
    private final CrewShip crew;
    final ServerSubLevel ship;
    LivingEntity body;
    Vec3 at=Vec3.ZERO;
    /** Metres per second. */
    Vec3 way=Vec3.ZERO;
    long seen;
    private List<Direction> guns=List.of();
    private long studied=Long.MIN_VALUE;

    Quarry(CrewShip crew,ServerSubLevel ship,LivingEntity body) {
        this.crew=crew;
        this.ship=ship;
        this.body=body;
        seen=crew.level.getGameTime();
        update();
    }
    boolean same(ServerSubLevel other,LivingEntity who) { return ship!=null?ship==other:other==null && body==who; }
    boolean gone() { return ship!=null?ship.isRemoved():body==null || !body.isAlive() || body.level()!=crew.level; }

    void update() {
        if(ship!=null) {
            var p=ship.logicalPose().position();
            var v=ship.latestLinearVelocity;
            at=new Vec3(p.x,p.y,p.z);
            way=new Vec3(v.x,0,v.z);
        } else if(body!=null) {
            at=body instanceof com.toin.piratesableseas.giants.Giant g?g.crest():body.position().add(0,body.getBbHeight()*.5,0);
            var root=body.getRootVehicle();
            var step=root.position().subtract(root.xo,root.yo,root.zo);
            way=way.lerp(new Vec3(step.x,0,step.z).scale(20),.25);
        }
    }
    double range() { var p=crew.position(); return Math.hypot(at.x-p.x,at.z-p.z); }
    double bearing() { var p=crew.position(); return Seamanship.heading(at.x-p.x,at.z-p.z); }

    /** Low into the hull to sink her, or up into the yards to slow her down. */
    Vec3 mark(boolean rigging) {
        if(ship==null) return at;
        double water=crew.fleet.surface(at.x,at.y,at.z);
        return new Vec3(at.x,Math.max(water+.8,Math.min(at.y,water+2))+(rigging?6.5:0),at.z);
    }

    /** Counts the guns they carry and where those point. Looked at again now and then. */
    private void study() {
        long now=crew.level.getGameTime();
        if(ship==null || now-studied<160 && now>=studied) return;
        studied=now;
        var found=new ArrayList<Direction>();
        for(var holder:ship.getPlot().getLoadedChunks()) for(var entity:holder.getChunk().getBlockEntities().values()) {
            if(entity instanceof FixtureEntity f) { if(f.isCore() && f.kind()==FixtureEntity.Kind.CANNON) found.add(f.facing); }
            else if(CannonBridge.mount(entity)) {
                var gun=CannonBridge.read(crew.level,entity.getBlockPos());
                if(gun!=null) found.add(gun.muzzle());
            }
        }
        guns=found;
    }
    int guns() { study(); return guns.size(); }
    /** Share of their guns that bear on a point of the sea. */
    double threat(double x,double z) {
        study();
        if(guns.isEmpty()) return 0;
        double bearing=Seamanship.heading(x-at.x,z-at.z);
        int bear=0;
        for(var muzzle:guns) {
            var d=ship.logicalPose().transformNormal(new Vector3d(muzzle.getStepX(),0,muzzle.getStepZ()));
            if(Math.abs(Seamanship.wrap(Seamanship.heading(d.x,d.z)-bearing))<24) bear++;
        }
        return (double)bear/guns.size();
    }
}
