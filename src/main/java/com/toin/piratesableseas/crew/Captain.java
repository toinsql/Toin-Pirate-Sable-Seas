package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.api.crew.CrewedShip.Mood;
import com.toin.piratesableseas.crew.ShipDefinition.Stance;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The captain every ship gets unless its file asks for another one. Hunts with a lead on the target, crosses to the
 * side with loaded guns, keeps out of the enemy's own arc, runs for open water when it goes badly and comes back repaired.
 */
final class Captain implements CaptainBrain {
    private CrewShip crew;
    private Vec3 waypoint;
    private int side=1;
    private long turned,volley,fled,nearestAt,begun,braked;
    private double nearest;
    private final Map<Object,Long> bored=new HashMap<>();

    @Override public void think(CrewedShip ship) {
        if(!(ship instanceof CrewShip own)) return;
        crew=own;
        long now=crew.level.getGameTime();
        var q=crew.quarry;
        if(q==null) { peace(now); return; }
        double range=q.range(),reach=crew.reach();
        double hurt=hurt();
        var stance=crew.behavior().stance();
        boolean timid=stance==Stance.EVASIVE || !crew.armed();
        double limit=crew.behavior().courage();
        if(crew.mood()==Mood.EVADE?timid || hurt>limit*.6:timid && range<crew.sight()*.8 || hurt>limit) {
            if(crew.mood()!=Mood.EVADE) { fled=now; crew.shout("flee"); }
            crew.mood(Mood.EVADE);
            evade(q,range,now);
            return;
        }
        // The chase counts as lost when the gap stops closing.
        if(range<nearest-6) { nearest=range; nearestAt=now; }
        if(range>reach*.7 && now-nearestAt>crew.behavior().giveUp()) {
            bored.put(key(q),now+1600);
            crew.quarry=null;
            crew.shout("lost");
            return;
        }
        double wanted=wanted(q);
        boolean close=range<(crew.mood()==Mood.ENGAGE?Math.max(wanted*1.9,58):Math.max(wanted*1.5,46));
        crew.mood(close?Mood.ENGAGE:Mood.CHASE);
        if(crew.chaser()) charge(q,range,wanted,now);
        else if(close) engage(q,range,wanted,now);
        else chase(q,range,reach,now);
    }
    @Override public void look(CrewedShip ship) {
        if(!(ship instanceof CrewShip own)) return;
        crew=own;
        watch(crew.level.getGameTime());
    }
    private static Object key(Quarry q) { return q.ship!=null?q.ship.getUniqueId():q.body.getUUID(); }

    /** 0 fresh, 1 finished. */
    private double hurt() {
        double water=crew.flooding()/.5,men=(1-crew.strengthLeft())*.95,rig=(1-crew.rigging())*.6;
        return Math.max(water,Math.max(men,rig));
    }
    /** With heavier guns than theirs stay close and end it. Outgunned, make them shoot far. */
    private double wanted(Quarry q) {
        double wish=crew.behavior().range();
        long own=crew.stations.stream().filter(s->s instanceof Station.Gun).count();
        int theirs=q.guns();
        if(theirs==0) return wish*.72;
        return wish*Math.clamp(.7+.35*theirs/Math.max(1,own),.8,1.5);
    }

    // ------------------------------------------------------------ lookout
    private void watch(long now) {
        bored.values().removeIf(t->t<now);
        double sight=crew.sight();
        var held=crew.quarry;
        // A monster comes before any quarrel between ships, for as long as it goes on fighting nearby.
        if(held!=null && held.body instanceof com.toin.piratesableseas.giants.Giant g && !g.carcass() && !held.gone() && now-held.seen<240) return;
        Quarry best=null;
        double score=Double.MAX_VALUE;
        for(var player:crew.level.players()) {
            if(player.isSpectator() || player.isCreative() || !player.isAlive()) continue;
            boolean foe=crew.hostile(player);
            if(!foe || crew.behavior().stance()!=Stance.AGGRESSIVE && !crew.grudge(player.getUUID())) continue;
            var under=Sable.HELPER.getTrackingOrVehicleSubLevel(player) instanceof ServerSubLevel s?s:null;
            if(under==crew.ship) continue;
            double far=Math.hypot(player.getX()-crew.position().x,player.getZ()-crew.position().z);
            boolean current=held!=null && held.same(under,player);
            if(far>sight*(current?1.3:1)) continue;
            if(bored.containsKey(under!=null?under.getUniqueId():player.getUUID()) && far>crew.reach()*.5) continue;
            // Nobody wastes powder on a hermit far inland.
            if(under==null && !afloat(player) && far>crew.reach()*.6) continue;
            double value=far+(under==null?45:0)-(current?40:0);
            if(value>=score) continue;
            score=value;
            best=current?held:new Quarry(crew,under,player);
            best.body=player;
            best.seen=now;
        }
        if(CrewConfig.shipBattles.get()) for(var other:crew.fleet.ships()) {
            if(other==crew || !other.active() || other.resting()) continue;
            boolean foe=crew.hates(other) && (crew.behavior().stance()==Stance.AGGRESSIVE || crew.grudge(other.ship.getUniqueId()));
            boolean fear=crew.behavior().stance()==Stance.EVASIVE && other.hates(crew);
            if(!foe && !fear) continue;
            double far=crew.position().distanceTo(other.position());
            boolean current=held!=null && held.same(other.ship,null);
            if(far>sight*(current?1.3:1) || bored.containsKey(other.ship.getUniqueId()) && far>crew.reach()*.5) continue;
            double value=far+15-(current?40:0);
            if(value>=score) continue;
            score=value;
            best=current?held:new Quarry(crew,other.ship,null);
            best.seen=now;
        }
        if(best!=null) {
            if(best!=held) {
                nearest=best.range();
                nearestAt=begun=now;
                volley=now+60;
                if(held==null) crew.shout(crew.behavior().stance()==Stance.EVASIVE?"strangers":"sighted");
            }
            crew.quarry=best;
        } else if(held!=null && now-held.seen>Math.min(500,crew.behavior().giveUp())) {
            crew.quarry=null;
            crew.shout("lost");
        }
    }
    private static boolean afloat(Player player) {
        return player.isInWater() || player.getVehicle() instanceof net.minecraft.world.entity.vehicle.Boat;
    }

    // ------------------------------------------------------------ hunting
    private void chase(Quarry q,double range,double reach,long now) {
        // Out of sight for a moment: steer for where they must be by now.
        double blind=Math.min(200,now-q.seen)/20.;
        double dx=q.at.x-crew.position().x+q.way.x*blind,dz=q.at.z-crew.position().z+q.way.z*blind;
        // A long shot: turn just enough to let the broadside go, then take up the chase again.
        if(range<reach*.9 && now>volley && now-q.seen<20) {
            int ready=crew.broadside(1)>=crew.broadside(-1)?1:-1;
            if(crew.broadside(ready)>=.6) {
                double lay=Seamanship.broadside(q.bearing(),range,range,ready);
                double turn=Math.abs(Seamanship.wrap(lay-crew.heading()));
                if(turn<135) {
                    crew.course(lay,.75,true);
                    if(now>volley+190) volley=now+150;
                    side=ready;
                    return;
                }
            } else if(now>volley+20) volley=now+60;
        }
        double t=Seamanship.intercept(dx,dz,q.way.x,q.way.z,Math.max(2,crew.speedLimit()));
        double lead=Double.isFinite(t)?Math.min(t,range/4):Math.min(20,range/6);
        var meet=new Vec3(q.at.x+q.way.x*(blind+lead*.85),0,q.at.z+q.way.z*(blind+lead*.85));
        if(range>90 || !open(meet)) { crew.sailTo(meet,1); return; }
        double heading=Seamanship.heading(meet.x-crew.position().x,meet.z-crew.position().z);
        crew.course(weave(q,heading,range,now),1,true);
    }
    private boolean open(Vec3 to) {
        double far=Math.hypot(to.x-crew.position().x,to.z-crew.position().z);
        return crew.fleet.chart.clear(crew.position().x,crew.position().z,crew.bearing(to),far,crew.draft())>=far;
    }
    /** While their guns bear, a changing course spoils their aim. */
    private double weave(Quarry q,double heading,double range,long now) {
        double threat=q.threat(crew.position().x,crew.position().z);
        return threat<=0 || range<30?heading:heading+17*threat*Math.sin((now-begun)*.045);
    }

    /** Guns over the bow: run straight at them while loaded, then show the stern and circle until the next round is in. */
    private void charge(Quarry q,double range,double wanted,long now) {
        double t=Math.min(range/70,1.2);
        double heading=Seamanship.heading(q.at.x+q.way.x*t-crew.position().x,q.at.z+q.way.z*t-crew.position().z);
        nearestAt=range<wanted*2.4?now:nearestAt;
        if(crew.loaded()>0) { crew.course(range>wanted*2.4?weave(q,heading,range,now):heading,range<wanted*.7?.25:1,true); return; }
        if(now-turned>200) { turned=now; side=crew.level.random.nextBoolean()?1:-1; }
        crew.course(heading+side*Math.clamp(150-range*1.6,55,130),1,true);
    }
    private void engage(Quarry q,double range,double wanted,long now) {
        double bearing=q.bearing();
        // Right under their bows: canvas aback until there is room to turn.
        if(now<braked || now>braked+260 && range<crew.length()*.6+12 && crew.speed()>2 && Math.abs(Seamanship.wrap(bearing-crew.heading()))<48) {
            if(now>=braked) { braked=now+90; crew.shout("astern"); }
            crew.course(crew.heading(),-.5,true);
            nearestAt=now;
            return;
        }
        double best=Double.NEGATIVE_INFINITY;
        int choice=side;
        for(int s=-1;s<=1;s+=2) {
            double heading=Seamanship.broadside(bearing,range,wanted,s);
            double turn=Math.abs(Seamanship.wrap(heading-crew.heading()));
            // Where this course leaves us in six seconds, seen from their gun ports.
            double run=Math.max(2.5,crew.speedLimit()*.8)*6;
            double x=crew.position().x+Seamanship.x(heading)*run,z=crew.position().z+Seamanship.z(heading)*run;
            double exposed=q.threat(x-q.way.x*6,z-q.way.z*6);
            double value=crew.broadside(s)*1.1-turn/115-exposed*.75-crew.pilot.risk(heading)*1.4+(s==side?.35:0);
            if(value>best) { best=value; choice=s; }
        }
        if(choice!=side && now-turned>140) {
            side=choice;
            turned=now;
            crew.shout(side>0?"starboard":"port");
        }
        double heading=Seamanship.broadside(bearing,range,wanted,side);
        double pace=q.way.horizontalDistance()/Math.max(1,crew.speedLimit());
        // Match their speed abeam, and hurry only when out of place.
        double throttle=Math.clamp(.42+pace*.6+Math.abs(range-wanted)/wanted*.5,.4,1);
        if(crew.flooding()>.25) throttle*=.8;
        crew.course(heading,throttle,true);
        nearestAt=now;
    }

    // ------------------------------------------------------------ running
    private void evade(Quarry q,double range,long now) {
        double away=Seamanship.wrap(q.bearing()+180);
        var wind=com.toin.piratesableseas.navigation.CrewRig.wind(crew.level,crew.anchor);
        double down=Seamanship.heading(wind.x,wind.z);
        double best=away,score=Double.NEGATIVE_INFINITY;
        for(int i=0;i<Seamanship.RAYS;i++) {
            double heading=i*360./Seamanship.RAYS;
            double open=Math.min(140,crew.fleet.chart.clear(crew.position().x,crew.position().z,heading,136,crew.draft()))/140;
            double value=Math.cos(Math.toRadians(Seamanship.wrap(heading-away)))+1.1*open
                    +.9*crew.handling().windInfluence()*Seamanship.sail(heading-down)
                    +.18*Math.cos(Math.toRadians(Seamanship.wrap(heading-crew.heading())));
            if(value>score) { score=value; best=heading; }
        }
        // Cornered or caught: turn the side with loaded guns and make them pay for it.
        boolean caught=range<34 && crew.armed() && Math.max(crew.broadside(1),crew.broadside(-1))>.3;
        if(caught) {
            int s=crew.broadside(1)>=crew.broadside(-1)?1:-1;
            best=Seamanship.broadside(q.bearing(),range,90,s);
        }
        crew.course(caught?best:weave(q,best,range,now),1,true);
        if(range>crew.sight()*1.15 && now-fled>300) { bored.put(key(q),now+900); crew.quarry=null; }
    }

    // ------------------------------------------------------------ quiet days
    private void peace(long now) {
        boolean broken=crew.flooding()>.03 || crew.rigging()<.8;
        crew.mood(broken?Mood.REPAIR:Mood.PATROL);
        if(convoy()) return;
        if(!broken && sleepy()) { crew.course(crew.heading(),0,true); return; }
        if(waypoint==null || crew.pilot.arrived() || crew.pilot.blocked) waypoint=next();
        crew.sailTo(waypoint,broken?.25:.55);
    }
    /** With an anchor on board nobody sails through the night if the bottom is close enough. */
    private boolean sleepy() {
        if(!crew.level.isNight()) return false;
        double depth=crew.fleet.chart.depth(crew.position().x,crew.position().z);
        return depth>crew.draft()+1.5 && depth<36 && crew.stations.stream().anyMatch(s->s instanceof Station.Capstan);
    }
    /** Keeps the place in the wake of the leader, one to each side. */
    private boolean convoy() {
        var first=crew.leader==null?null:crew.fleet.ship(crew.leader);
        if(first==null || !first.active() || first.resting()) return false;
        if(first.quarry!=null && crew.quarry==null && crew.behavior().stance()==Stance.AGGRESSIVE && first.quarry.ship!=crew.ship) {
            crew.quarry=new Quarry(crew,first.quarry.ship,first.quarry.body);
            nearest=crew.quarry.range();
            nearestAt=begun=crew.level.getGameTime();
            return true;
        }
        // Two that would have to cross each other's bows trade places instead.
        for(var mate:crew.fleet.ships()) if(mate!=crew && crew.leader.equals(mate.leader) && mate.berth!=crew.berth) {
            Vec3 mine=place(first,crew.berth),theirs=place(first,mate.berth);
            if(flat(crew,theirs)+flat(mate,mine)+4<flat(crew,mine)+flat(mate,theirs)) { int swap=mate.berth; mate.berth=crew.berth; crew.berth=swap; }
        }
        var at=place(first,crew.berth);
        crew.home=first.home;
        if(flat(crew,at)>34 || !open(at)) crew.sailTo(at,1);
        else crew.pilot.moor(at,first.velocity().scale(20),first.heading(),null);
        return true;
    }
    private static Vec3 place(CrewShip first,int berth) {
        double h=first.heading(),wide=(berth%2==0?1:-1)*(16+first.length()*.4),back=(berth/2+1)*(14+first.length()*.5);
        return first.position().add(-Seamanship.x(h)*back-Seamanship.z(h)*wide,0,-Seamanship.z(h)*back+Seamanship.x(h)*wide);
    }
    private static double flat(CrewShip ship,Vec3 to) { return Math.hypot(to.x-ship.position().x,to.z-ship.position().z); }
    /** A point of deep water within the patrol, not straight back where we came from. */
    private Vec3 next() {
        var random=crew.level.random;
        double leash=crew.behavior().leash();
        var cost=crew.fleet.chart.cost(crew.draft()+2);
        for(int i=0;i<16;i++) {
            double angle=random.nextDouble()*Math.PI*2,far=leash*Math.sqrt(random.nextDouble());
            var to=new Vec3(crew.home.x+Math.cos(angle)*far,0,crew.home.z+Math.sin(angle)*far);
            double leg=Math.hypot(to.x-crew.position().x,to.z-crew.position().z);
            if(leg<70 || cost.at(SeaChart.cell(to.x),SeaChart.cell(to.z))>1.3) continue;
            if(i<10 && Math.abs(Seamanship.wrap(crew.bearing(to)-crew.heading()))>120) continue;
            return to;
        }
        return crew.position().add(Seamanship.x(crew.heading())*80,0,Seamanship.z(crew.heading())*80);
    }
}
