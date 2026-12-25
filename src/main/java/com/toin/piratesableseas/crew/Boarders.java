package com.toin.piratesableseas.crew;

import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.api.crew.CrewedShip.Role;
import com.toin.piratesableseas.crew.CrewPose.Act;
import dev.ryanhcode.sable.Sable;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Comes alongside and settles it hand to hand: the marines leap over the rail, fight and come home with whatever is worth carrying. */
final class Boarders implements ShipHabit {
    record Settings(int party,double losses,int stacks,int rest) {
        static final MapCodec<Settings> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
                Codec.intRange(1,24).optionalFieldOf("party",5).forGetter(Settings::party),
                Codec.doubleRange(0,1).optionalFieldOf("give_up_losses",.5).forGetter(Settings::losses),
                Codec.intRange(0,64).optionalFieldOf("loot_stacks",4).forGetter(Settings::stacks),
                Codec.intRange(0,72_000).optionalFieldOf("rest_ticks",1200).forGetter(Settings::rest)).apply(i,Settings::new));
    }
    private final CrewShip crew;
    private final Settings rules;
    private final List<Sailor> party=new ArrayList<>();
    private int start;
    private long since,clear,rest;
    private boolean home;
    private dev.ryanhcode.sable.sublevel.ServerSubLevel prize;

    Boarders(CrewedShip ship,Settings rules) { crew=(CrewShip)ship; this.rules=rules; }

    @Override public boolean think(CrewedShip ship) {
        long now=crew.level.getGameTime();
        party.removeIf(s->s.mob==null || !s.mob.isAlive() || !crew.sailors.contains(s));
        if(prize!=null) return fight(now);
        var q=crew.quarry;
        if(q==null || q.ship==null || now<rest || !CrewConfig.boarding.get() || !crew.boarders().isEmpty() || crew.flooding()>.3) return false;
        q.seen=now;
        double range=q.range();
        crew.mood(range<50?CrewedShip.Mood.ENGAGE:CrewedShip.Mood.CHASE);
        if(range>64) {
            double t=Seamanship.intercept(q.at.x-crew.position().x,q.at.z-crew.position().z,q.way.x,q.way.z,Math.max(3,crew.speedLimit()));
            double lead=Double.isFinite(t)?Math.min(t,16):4;
            crew.sailTo(new Vec3(q.at.x+q.way.x*lead,0,q.at.z+q.way.z*lead),1);
            return true;
        }
        var way=q.ship.latestLinearVelocity;
        if(crew.alongside(q.ship,1.4)>4.4 || Math.hypot(way.x-crew.velocity().x*20,way.z-crew.velocity().z*20)>3.4) return true;
        var hands=new ArrayList<>(crew.sailors);
        hands.removeIf(s->!s.ready() || s.pinned || s.role!=Role.MARINE && s.role!=Role.SAILOR);
        hands.sort(Comparator.comparingInt(s->s.role==Role.MARINE?0:1));
        for(var s:hands.subList(0,Math.min(hands.size(),rules.party))) { s.leave(); s.lent=true; party.add(s); }
        if(party.isEmpty()) return false;
        start=party.size();
        prize=q.ship;
        since=clear=now;
        home=false;
        crew.shout("board");
        return true;
    }
    private List<LivingEntity> foes() {
        var found=new ArrayList<LivingEntity>();
        for(var p:crew.level.players()) if(!p.isCreative() && !p.isSpectator() && p.isAlive() && Sable.HELPER.getTrackingOrVehicleSubLevel(p)==prize) found.add(p);
        var theirs=crew.fleet.at(prize);
        if(theirs!=null) for(var s:theirs.sailors) if(s.mob!=null && s.mob.isAlive() && s.floor()==prize && !s.flying()) found.add(s.mob);
        return found;
    }
    private boolean fight(long now) {
        if(prize.isRemoved() || party.isEmpty() || crew.resting()) { over(now); return false; }
        crew.alongside(prize,1.4);
        var foes=foes();
        if(!foes.isEmpty()) clear=now;
        if(!home && party.size()<=start*(1-rules.losses)-.01) { home=true; crew.shout("repelled"); }
        if(!home && now-clear>50 && party.stream().anyMatch(s->s.floor()==prize)) { home=true; crew.shout("taken"); plunder(); }
        if(now-since>2400) home=true;
        for(var s:party) {
            if(s.flying() || s.free()) continue;
            if(home) { s.show(s.bag.isEmpty()?Act.NONE:Act.CARRY,BlockPos.ZERO); crew.cross(s.mob,crew.ship); continue; }
            if(s.floor()!=prize) { s.show(Act.NONE,BlockPos.ZERO); crew.cross(s.mob,prize); continue; }
            foes.stream().min(Comparator.comparingDouble(f->f.distanceToSqr(s.mob))).ifPresent(f->s.unleash(f,70));
        }
        if(home && party.stream().allMatch(s->s.floor()==crew.ship && !s.flying() && !s.free()) || now-since>3200) { over(now); return false; }
        return true;
    }
    /** The nearest chests, one stack for each pair of hands. */
    private void plunder() {
        if(!CrewConfig.robbery.get()) return;
        int left=rules.stacks;
        var hands=party.stream().filter(s->s.floor()==prize).iterator();
        for(var pos:Goods.holds(crew.level,prize)) {
            var hold=Goods.of(crew.level,pos);
            for(int i=0;i<hold.getSlots() && left>0 && hands.hasNext();i++) {
                var stack=hold.extractItem(i,64,false);
                if(stack.isEmpty()) continue;
                var s=hands.next();
                s.bag.add(stack);
                s.carry(stack.copy());
                left--;
                break;
            }
        }
    }
    private void over(long now) {
        var holds=Goods.holds(crew.level,crew.ship);
        for(var s:party) {
            if(s.visiting()) { s.lent=false; s.discharge(); crew.sailors.remove(s); continue; }
            s.bag.replaceAll(stack->Goods.stow(crew.level,holds,stack));
            s.bag.removeIf(ItemStack::isEmpty);
            s.rearm();
            s.show(Act.NONE,BlockPos.ZERO);
            s.lent=false;
        }
        party.clear();
        prize=null;
        rest=now+rules.rest;
    }
    @Override public void end(CrewedShip ship) { if(prize!=null) over(crew.level.getGameTime()); }
    @Override public String toString() { return prize==null?"cacando":"abordagem "+party.size()+" de "+start+(home?" voltando":""); }
}
