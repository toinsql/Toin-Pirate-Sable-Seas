package com.toin.piratesableseas.crew;

import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.navigation.CrewRig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** Drives the ram into whoever the captain hates, backs out with the sweeps and comes again. The blow itself is left to the hulls. */
final class Spur implements ShipHabit {
    record Settings(int back,double run) {
        static final MapCodec<Settings> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
                Codec.intRange(20,2400).optionalFieldOf("back_ticks",130).forGetter(Settings::back),
                Codec.doubleRange(8,160).optionalFieldOf("run_up",34.).forGetter(Settings::run)).apply(i,Settings::new));
    }
    private final CrewShip crew;
    private final Settings rules;
    private List<BlockPos> beak;
    private boolean backing;
    private long since,touched;
    int blows;

    Spur(CrewedShip ship,Settings rules) { crew=(CrewShip)ship; this.rules=rules; }

    /** The points of iron at the waterline, looked up once in a while because they can be shot away. */
    private List<BlockPos> beak() {
        if(beak!=null && crew.level.getGameTime()%400>=5) return beak;
        beak=new ArrayList<>();
        var box=crew.ship.getPlot().getBoundingBox();
        for(var at:BlockPos.betweenClosed(box.minX(),box.minY(),box.minZ(),box.maxX(),Math.min(box.maxY(),box.minY()+9),box.maxZ()))
            if(CrewRig.ram(crew.level.getBlockState(at))) beak.add(at.immutable());
        return beak;
    }
    /** Solid planks of theirs within a step of the point of the ram. */
    private boolean touches(Quarry q) {
        for(var at:beak()) {
            var tip=Sailor.world(crew.ship,at.getCenter().add(Vec3.atLowerCornerOf(crew.bow.getNormal()).scale(.9)));
            var p=q.ship.logicalPose().transformPositionInverse(new Vector3d(tip.x,tip.y,tip.z));
            for(var near:BlockPos.betweenClosed(BlockPos.containing(p.x-.8,p.y-.8,p.z-.8),BlockPos.containing(p.x+.8,p.y+.8,p.z+.8)))
                if(crew.level.getBlockState(near).blocksMotion()) return true;
        }
        return false;
    }
    @Override public boolean think(CrewedShip ship) {
        var q=crew.quarry;
        if(q==null || q.ship==null || !CrewConfig.ramming.get() || crew.flooding()>.4 || !crew.boarders().isEmpty() || beak().isEmpty()) { backing=false; return false; }
        long now=crew.level.getGameTime();
        double range=q.range(),dx=q.at.x-crew.position().x,dz=q.at.z-crew.position().z;
        crew.mood(range<60?CrewedShip.Mood.ENGAGE:CrewedShip.Mood.CHASE);
        q.seen=now;
        if(backing) {
            // Straight back, until there is room for another run.
            if(now-since<rules.back && range<rules.run+crew.length()*.5) { crew.course(crew.heading(),-.6,false); return true; }
            backing=false;
            touched=0;
        }
        double t=Seamanship.intercept(dx,dz,q.way.x,q.way.z,Math.max(3,crew.speedLimit()));
        double lead=Double.isFinite(t)?Math.min(t,16):4;
        double heading=Seamanship.heading(dx+q.way.x*lead,dz+q.way.z*lead);
        if(range>80) { crew.sailTo(new Vec3(q.at.x+q.way.x*lead,0,q.at.z+q.way.z*lead),1); return true; }
        // Too close to turn on her: open the distance first.
        double off=Math.abs(Seamanship.wrap(heading-crew.heading()));
        if(range<rules.run*.7 && off>70) { crew.course(Seamanship.wrap(heading+180),1,true); return true; }
        crew.course(heading,off>50?.55:1,range>rules.run+crew.length()*.5);
        if(touches(q)) {
            if(touched==0) { touched=now; blows++; crew.shout("spur"); }
            if(now-touched>=10) { backing=true; since=now; }
        } else touched=0;
        return true;
    }
    @Override public String toString() { return (backing?"RE":"AVANTE")+" "+blows+" golpes"; }
}
