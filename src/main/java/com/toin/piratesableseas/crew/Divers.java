package com.toin.piratesableseas.crew;

import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.api.crew.CrewedShip.Role;
import com.toin.piratesableseas.crew.CrewPose.Act;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;

/** Lies over a bank and sends the sailors down on one breath. What they find goes into the chests, or to whoever watches. */
final class Divers implements ShipHabit {
    record Settings(int work,int rest,int least,int most,ResourceLocation loot,ResourceLocation prize) {
        static final MapCodec<Settings> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
                Codec.intRange(100,72_000).optionalFieldOf("work_ticks",1500).forGetter(Settings::work),
                Codec.intRange(0,72_000).optionalFieldOf("rest_ticks",700).forGetter(Settings::rest),
                Codec.intRange(2,64).optionalFieldOf("shallowest",6).forGetter(Settings::least),
                Codec.intRange(2,64).optionalFieldOf("deepest",34).forGetter(Settings::most),
                ResourceLocation.CODEC.optionalFieldOf("loot",ResourceLocation.fromNamespaceAndPath("sableseas","chests/pearl_bank")).forGetter(Settings::loot),
                ResourceLocation.CODEC.optionalFieldOf("prize",ResourceLocation.withDefaultNamespace("ender_pearl")).forGetter(Settings::prize)).apply(i,Settings::new));
    }
    private final CrewShip crew;
    private final Settings rules;
    private boolean diving;
    private long turn,next;
    int dives;

    Divers(CrewedShip ship,Settings rules) { crew=(CrewShip)ship; this.rules=rules; turn=crew.level.getGameTime()+160+crew.level.random.nextInt(300); }

    @Override public boolean think(CrewedShip ship) {
        long now=crew.level.getGameTime();
        if(crew.troubled()) { stop(now); return false; }
        double depth=crew.fleet.chart.depth(crew.position().x,crew.position().z);
        if(now>=turn) {
            if(diving) stop(now);
            else if(depth>=Math.max(rules.least,crew.draft()+1) && depth<=rules.most) {
                diving=true;
                turn=now+rules.work;
                crew.shout("dive");
            }
        }
        if(!diving) return false;
        crew.course(crew.heading(),0,true);
        // Nobody jumps from a ship that still has way on her.
        if(now<next || crew.speed()>1.4) return true;
        for(var s:crew.stations) if(s instanceof Station.Post p && p.role==Role.SAILOR && p.manned() && p.worker.local.distanceToSqr(p.stand)<.3) {
            next=now+45+crew.level.random.nextInt(50);
            var who=p.worker;
            var right=Vec3.atLowerCornerOf(crew.bow.getClockWise().getNormal());
            var box=crew.ship.getPlot().getBoundingBox();
            double side=p.stand.subtract(new Vec3((box.minX()+box.maxX()+1)*.5,p.stand.y,(box.minZ()+box.maxZ()+1)*.5)).dot(right);
            var out=right.scale(side>=0?1:-1);
            var over=Sailor.world(crew.ship,p.stand.add(out.scale(4.5)));
            double floor=crew.level.getSeaLevel()-crew.fleet.chart.depth(over.x,over.z)+1;
            who.dive(out.scale(4.5),Math.max(floor,crew.level.getSeaLevel()-16),50+crew.level.random.nextInt(50),()->back(who));
            dives++;
            break;
        }
        return true;
    }
    private void back(Sailor who) {
        if(!crew.active() || who.mob==null) return;
        var near=crew.level.getNearestPlayer(who.mob,10);
        boolean first=true;
        for(var stack:Goods.loot(crew.level,rules.loot,who.mob.position())) {
            boolean rare=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(rules.prize);
            if(rare) crew.shout("pearl");
            // Whoever stands by gets the second best.
            if(first && !rare && near!=null && !crew.hostile(near) && crew.level.random.nextInt(2)==0) Goods.toss(crew.level,who.mob,near.position().add(0,1,0),stack);
            else Goods.stow(crew.level,Goods.holds(crew.level,crew.ship),stack);
            first=false;
        }
    }
    private void stop(long now) {
        if(!diving) return;
        diving=false;
        turn=now+rules.rest;
        if(!crew.troubled()) crew.shout("surface");
    }
    /** Nobody sails off while somebody is still down there. */
    @Override public void tick(CrewedShip ship) {
        if(!diving && crew.sailors.stream().anyMatch(Sailor::under) && crew.quarry==null) crew.course(crew.heading(),0,true);
    }
    @Override public String toString() { return (diving?"mergulhando ":"navegando ")+dives+" mergulhos"; }
}
