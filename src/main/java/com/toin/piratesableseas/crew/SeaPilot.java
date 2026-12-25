package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.api.crew.CrewedShip;
import com.toin.piratesableseas.navigation.CrewRig;
import com.toin.piratesableseas.ocean.*;
import com.toin.piratesableseas.water.LiveWater;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import java.util.*;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * Moves the hull the way its captain wants, as if the ship were walking. Waves, buoyancy, drag and collisions
 * stay with the physics: the pilot only adds the push and the turn that sails and rudder would have given.
 */
final class SeaPilot {
    private static final double DT=.05;
    private final CrewShip crew;
    private double wish,throttle,push,twist;
    private boolean careful=true;
    /** Heading after the obstacles were taken into account. */
    double course;
    double rudder;
    private final double[] danger=new double[Seamanship.RAYS];
    private List<int[]> route=List.of();
    private Vec3 destination;
    private long planned=Long.MIN_VALUE;
    private int stuck,backing;
    boolean blocked;
    /** Throttle that the sea itself asks for, or -1 while it asks for nothing. */
    private double hurry=-1;
    private int warned;
    /** A spot in the sea to lie at, how it moves in metres per second, and the ship it belongs to. Forgotten after a second. */
    private Vec3 spot,way=Vec3.ZERO;
    private double lie;
    private dev.ryanhcode.sable.sublevel.SubLevel friend;
    private long moored=Long.MIN_VALUE;
    /** Ticks without an order to go anywhere. */
    private int idle;
    /** What the rowers hear: 1 ahead, -1 astern, and which way to pull her round. */
    int stroke,pull;
    /** Whether somebody should sit at the sweeps now. */
    boolean rowers;
    private long rowing=Long.MIN_VALUE;
    /** Way the pilot asked for in the last tick, metres per second. */
    private double asked;

    SeaPilot(CrewShip crew) { this.crew=crew; wish=course=crew.heading(); }

    void order(double heading,double throttle,boolean careful) {
        wish=Seamanship.wrap(heading);
        this.throttle=Math.clamp(throttle,-.6,1);
        this.careful=careful;
        destination=null;
        spot=null;
    }
    void sailTo(Vec3 to,double throttle) {
        if(destination==null || destination.distanceToSqr(to)>24*24) { planned=Long.MIN_VALUE; route=List.of(); }
        destination=to;
        spot=null;
        this.throttle=Math.clamp(throttle,0,1);
        careful=true;
    }
    boolean arrived() { return destination==null || flat(destination)<26; }
    /** Sails up to a spot that may be moving and stays on it with oars and boat hooks, the bow at the given heading. */
    void moor(Vec3 spot,Vec3 way,double lie,dev.ryanhcode.sable.sublevel.SubLevel friend) {
        this.spot=spot;
        this.way=way;
        this.lie=lie;
        this.friend=friend;
        moored=crew.level.getGameTime();
        double far=flat(spot);
        wish=far>14?Seamanship.heading(spot.x-crew.position().x,spot.z-crew.position().z):lie;
        // Slow enough to stop there, and slower still while the bow points somewhere else: a wide turn never gets alongside.
        double off=Math.abs(Seamanship.wrap(wish-crew.heading()));
        throttle=Math.clamp((far/50)*Math.clamp(1.3-off/110,.3,1)+way.horizontalDistance()/Math.max(1,crew.speedLimit()),.15,1);
        careful=true;
        destination=null;
    }
    /** She was lying at anchor when the world was saved. */
    void rest() { idle=100; }
    /** Time to let the anchor hold her: nowhere to go, nobody around who bites, and a bottom the chain can reach. */
    boolean riding() { return idle>70 && crew.quarry==null && !crew.alarmed() && crew.fleet.chart.depth(crew.position().x,crew.position().z)<40; }
    /** The ship she lies beside at this moment, or null. */
    dev.ryanhcode.sable.sublevel.ServerSubLevel beside() { return mooring() && flat(spot)<4 && friend instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel s && !s.isRemoved()?s:null; }
    /** Canvas aback and sweeps backing water. */
    boolean astern() { return backing>0 || hurry<0 && !mooring() && throttle<-.05; }
    /** Something about the sea or another ship asks for a quick hand on the wheel. */
    boolean pressed() { return hurry>=0 || backing>0 || stuck>40 || mooring(); }
    private boolean mooring() { return spot!=null && crew.level.getGameTime()-moored<20; }
    private double flat(Vec3 to) { var p=crew.position(); return Math.hypot(to.x-p.x,to.z-p.z); }

    /** Follows the route, planned again every few seconds because the chart grows as chunks load. */
    private void navigate() {
        long now=crew.level.getGameTime();
        var here=crew.position();
        int sx=SeaChart.cell(here.x),sz=SeaChart.cell(here.z);
        if(now-planned>(route.isEmpty()?120:320) || now<planned) {
            planned=now+crew.level.random.nextInt(20);
            double far=flat(destination),share=Math.min(1,480/Math.max(1,far));
            // Long passages go in legs. The next leg is planned long before this one ends.
            int gx=SeaChart.cell(here.x+(destination.x-here.x)*share),gz=SeaChart.cell(here.z+(destination.z-here.z)*share);
            var cost=crew.fleet.chart.cost(crew.draft());
            route=RoutePlanner.straighten(RoutePlanner.find(sx,sz,gx,gz,cost,2200),sx,sz,cost);
            blocked=route.isEmpty() && (sx!=gx || sz!=gz);
        }
        while(!route.isEmpty() && Math.hypot(SeaChart.middle(route.getFirst()[0])-here.x,SeaChart.middle(route.getFirst()[1])-here.z)<18)
            route=route.subList(1,route.size());
        if(route.isEmpty()) wish=Seamanship.heading(destination.x-here.x,destination.z-here.z);
        else wish=Seamanship.heading(SeaChart.middle(route.getFirst()[0])-here.x,SeaChart.middle(route.getFirst()[1])-here.z);
    }

    /** Every five ticks: rays around the hull for shoals, land and other ships. */
    void look() {
        if(destination!=null) navigate();
        // Orders from another mod are carried out to the letter.
        double want=crew.brain==null?calm():weather();
        course=want;
        if(!careful && hurry<0) return;
        var at=crew.position();
        double speed=Math.max(3,crew.speed()),length=crew.length();
        double limit=Math.min(88,length*.7+speed*7);
        Arrays.fill(danger,0);
        for(int i=0;i<danger.length;i++) {
            double heading=i*360./danger.length;
            double free=crew.fleet.chart.clear(at.x,at.z,heading,limit,crew.draft());
            if(free<limit) danger[i]=Math.clamp(1.15-(free-length*.45)/(limit-length*.45),0,1);
        }
        var container=SubLevelContainer.getContainer(crew.level);
        if(container!=null) for(var other:container.getAllSubLevels()) {
            if(other==crew.ship || other.isRemoved() || mooring() && other==friend && flat(spot)<36) continue;
            var box=other.boundingBox();
            double ox=(box.minX()+box.maxX())*.5,oz=(box.minZ()+box.maxZ())*.5;
            double dx=ox-at.x,dz=oz-at.z,far=Math.hypot(dx,dz);
            double size=Math.max(box.maxX()-box.minX(),box.maxZ()-box.minZ())*.5;
            if(far>limit+size+20 || box.maxY()<crew.level.getSeaLevel()-3) continue;
            var way=other.latestLinearVelocity;
            double room=size*.75+length*.35+(crew.boarding(other)?-6:5);
            for(int i=0;i<danger.length;i++) {
                double h=i*360./danger.length;
                var close=Seamanship.approach(dx,dz,way.x-Seamanship.x(h)*speed,way.z-Seamanship.z(h)*speed);
                if(close[1]<room && close[0]<14) danger[i]=Math.max(danger[i],Math.clamp((1-close[1]/room)*1.6*(1-close[0]/16),0,1));
            }
        }
        if(crew.brain!=null) holes();
        course=Seamanship.avoid(want,crew.heading(),danger);
    }
    private double calm() { hurry=-1; return wish; }
    /** Blocks around a whirlpool or a boiling sea where no captain wants to be. */
    private static double berth(SeaSwell.Swell s) { return s.shape()==SeaSwell.Shape.FUNNEL?64:48; }
    private boolean hole(SeaSwell.Swell s) { return !(s.shape()==SeaSwell.Shape.WALL) && Math.abs(s.height())>1.5 && crew.level.getGameTime()<s.start()+s.life(); }
    /** Bow or stern to a giant wave, and out of a whirlpool with everything she has. */
    private double weather() {
        calm();
        var at=crew.position();
        long now=crew.level.getGameTime();
        double want=wish;
        for(var s:SeaSwell.in(crew.level)) {
            if(s.wall() && now<s.start()+s.life()) {
                double d=s.ahead(at.x,at.z,now),eta=d/s.pace();
                if(d<-40 || eta>380 || s.aside(at.x,at.z)>1.3 || GerstnerOcean.getWaveFactor(crew.level,at.x,at.z)<.2) continue;
                double bow=Seamanship.heading(-s.dx(),-s.dz()),stern=Seamanship.wrap(bow+180);
                want=Math.abs(Seamanship.wrap(bow-crew.heading()))<120?bow:stern;
                hurry=.6;
                warn(s.id(),"wave");
                return want;
            }
            if(hole(s) && Math.hypot(at.x-s.x(),at.z-s.z())<berth(s)) {
                want=Seamanship.heading(at.x-s.x(),at.z-s.z());
                hurry=1;
                warn(s.id(),"whirl");
            }
        }
        return hurry<0?slap(want):want;
    }
    private final com.toin.piratesableseas.water.WaterGrid.Spot wave=new com.toin.piratesableseas.water.WaterGrid.Spot();
    private double meet;
    private long braced=Long.MIN_VALUE,cried=Long.MIN_VALUE;
    /** Whether she is turned to a wave of the moving water. */
    boolean meeting() { return braced!=Long.MIN_VALUE && crew.level.getGameTime()-braced<=30; }
    /** Water that a giant or a blast threw at her: the nearer end goes to the crest until it has passed. */
    private double slap(double want) {
        long now=crew.level.getGameTime();
        if(mooring() || crew.anchored()) return want;
        var at=crew.position();
        double half=crew.length()*.5,far=half+30,tall=crew.length()<24?1.2:1.7;
        // Next to a giant the water never rests. Guns that bear on it come before a wet deck.
        if(crew.mood()==CrewedShip.Mood.ENGAGE) tall+=1.3;
        if(LiveWater.peak(crew.level,at.x-far,at.z-far,at.x+far,at.z+far)>=tall) {
            double top=tall,from=0;
            for(int i=0;i<16;i++) for(double d=half+4;d<=far;d+=8) {
                double h=i*22.5,x=Seamanship.x(h),z=Seamanship.z(h);
                // Only what runs towards her.
                if(!LiveWater.sample(crew.level,at.x+x*d,at.z+z*d,wave) || wave.height<=top || wave.flowX*x+wave.flowZ*z>-.02) continue;
                top=wave.height; from=h;
            }
            if(top>tall) {
                meet=Math.abs(Seamanship.wrap(from-crew.heading()))<100?from:Seamanship.wrap(from+180);
                if(cried==Long.MIN_VALUE || now-cried>600 || now<cried) { cried=now; crew.shout("slap"); }
                braced=now;
            }
        }
        if(braced==Long.MIN_VALUE || now-braced>30 || now<braced) return want;
        hurry=Math.max(.5,throttle);
        return meet;
    }
    private void warn(int id,String order) { if(warned!=id) { warned=id; crew.shout(order); } }
    /** What lies in the way counts as a shoal, long before the pull is felt. */
    private void holes() {
        var at=crew.position();
        for(var s:SeaSwell.in(crew.level)) if(hole(s)) {
            double far=Math.hypot(s.x()-at.x,s.z()-at.z),room=berth(s);
            if(far>room+70) continue;
            double bearing=Seamanship.heading(s.x()-at.x,s.z()-at.z),wide=far<=room?95:Math.toDegrees(Math.asin(room/far));
            for(int i=0;i<danger.length;i++) if(Math.abs(Seamanship.wrap(i*360./danger.length-bearing))<wide) danger[i]=Math.max(danger[i],.85);
        }
    }
    double risk(double heading) {
        return danger[Math.floorMod((int)Math.round(heading*danger.length/360),danger.length)];
    }

    void steer() {
        var body=RigidBodyHandle.of(crew.ship);
        if(body==null || !body.isValid()) return;
        var way=body.getLinearVelocity(new Vector3d());
        var spin=body.getAngularVelocity(new Vector3d());
        double heading=crew.heading(),fx=Seamanship.x(heading),fz=Seamanship.z(heading);
        double ahead=way.x*fx+way.z*fz,aside=-way.x*fz+way.z*fx;
        var handling=crew.handling();
        double throttle=hurry<0?this.throttle:hurry,top=crew.speedLimit(),wanted=throttle*top;
        double error=Seamanship.wrap(course-heading);
        idle=hurry<0 && destination==null && !mooring() && Math.abs(throttle)<.01?idle+1:0;
        if(crew.anchored()) {
            // The chain does the work now. The hands only keep her upright.
            push=twist=0;
            stuck=backing=0;
            var up=crew.ship.logicalPose().transformNormal(new Vector3d(0,1,0));
            var level=new Vector3d(up).cross(0,1,0).mul(1.3*DT*crew.wetness());
            if(crew.flooding()<.45 && level.isFinite()) body.addLinearAndAngularVelocity(new Vector3d(),level);
            // The chain is pulling her over: let the ground go at once and haul it in.
            if(up.y<.88) { idle=0; for(var s:crew.stations) if(s instanceof Station.Capstan c) c.weigh(); }
            return;
        }

        if(backing>0) { backing--; wanted=-.35*top; error=Seamanship.wrap(openWater()-heading)*.5; }
        else if(throttle>.35 && Math.abs(ahead)<.35 && crew.afloat()) { if(++stuck>140) { stuck=0; backing=130; } }
        else stuck=Math.max(0,stuck-2);
        double sidle=0;
        boolean near=mooring() && hurry<0 && flat(spot)<22;
        if(near) {
            var p=crew.position();
            double vx=way.x+(spot.x-p.x)*.35,vz=way.z+(spot.z-p.z)*.35;
            wanted=Math.clamp(vx*fx+vz*fz,-.5*top,1.1*top);
            sidle=Math.clamp(vz*fx-vx*fz,-3,3);
            stuck=backing=0;
        }
        // A hard turn or a wall right ahead takes the way off her.
        wanted*=1-.45*Math.clamp((Math.abs(error)-35)/110,0,1);
        if(careful && backing==0 && !near && wanted>0) wanted*=1-.7*risk(heading)*risk(heading);

        asked=wanted;
        // The integral carries the drag of the hull, whatever the sea and the load make of it.
        double lag=wanted-ahead;
        push=Math.clamp(push+lag*.02,-handling.acceleration()*.5,handling.acceleration()*12);
        if(Math.abs(wanted)<.05) push*=.9;
        // Oars and boat hooks take the way off a ship that lies down beside another faster than any sail.
        if(near && lag*push<0) push*=.85;
        double brake=near?Math.max(3,handling.acceleration()):handling.acceleration();
        double drive=Math.clamp(lag*1.2,-brake,handling.acceleration())+push;
        drive*=crew.wetness();
        double slip=(sidle-aside)*Math.min(1,DT*(near?3.2:1.6))*crew.wetness();

        double bite=.4+.6*Math.min(1,Math.abs(ahead)/Math.max(1,top*.45));
        double rate=Math.clamp(error*.55,-handling.turnRate(),handling.turnRate())*bite*crew.steering();
        double turning=-Math.toDegrees(spin.y);
        double miss=rate-turning;
        twist=Math.clamp(twist+miss*.06,-handling.turnRate()*4,handling.turnRate()*4);
        double turn=(Math.clamp(miss*2.5,-handling.turnRate()*2,handling.turnRate()*2)+twist)*crew.wetness();
        // Heeling too far, she eases off and the hands shift ballast to bring her back up.
        var up=crew.ship.logicalPose().transformNormal(new Vector3d(0,1,0));
        double heel=Math.toDegrees(Math.acos(Math.clamp(up.y,-1,1)));
        if(heel>9) {
            double ease=Math.clamp(1-(heel-9)/25,.15,1);
            drive*=ease;
            turn*=ease;
        }
        var linear=new Vector3d(fx*drive*DT-fz*slip,0,fz*drive*DT+fx*slip);
        var angular=new Vector3d(0,-Math.toRadians(turn)*DT,0);
        if(crew.flooding()<.45) angular.add(new Vector3d(up).cross(0,1,0).mul(1.3*DT*crew.wetness()));
        if(linear.isFinite() && angular.isFinite()) body.addLinearAndAngularVelocity(linear,angular);
        rudder=Math.clamp(error*1.1-turning*.8,-38,38);
    }
    /** The sea only holds a hull up over loaded chunks. At the edge of the world somebody loaded, the pilot does the rest. */
    void support() {
        var body=RigidBodyHandle.of(crew.ship);
        if(body==null || !body.isValid()) return;
        var box=crew.ship.boundingBox();
        int lost=0;
        for(int i=0;i<9;i++) {
            double x=box.minX()+(box.maxX()-box.minX())*(i%3)/2,z=box.minZ()+(box.maxZ()-box.minZ())*(i/3)/2;
            if(crew.level.getChunkSource().getChunkNow((int)Math.floor(x)>>4,(int)Math.floor(z)>>4)==null) lost++;
        }
        var at=crew.position();
        double deep=crew.fleet.surface(at.x,at.y,at.z)-box.minY()-crew.draft();
        if(lost==0 && deep<=0) return;
        double gravity=Math.abs(DimensionPhysicsData.getGravity(crew.level).y),rise=body.getLinearVelocity(new Vector3d()).y;
        double lift=gravity*lost/9.-rise*1.5*(deep>0?1:lost/9.)+Math.max(0,deep)*5;
        body.addLinearAndAngularVelocity(new Vector3d(0,Math.clamp(lift,-4,20)*DT,0),new Vector3d());
    }
    void drift() { push*=.95; twist*=.9; rudder*=.95; }
    /** Everybody is busy with boarders. She lies to, so that the fight doesn't end on the rocks. */
    void heave() {
        var body=RigidBodyHandle.of(crew.ship);
        if(body==null || !body.isValid()) return;
        var way=body.getLinearVelocity(new Vector3d());
        double hold=DT*1.2*crew.wetness();
        var linear=new Vector3d(-way.x*hold,0,-way.z*hold);
        var angular=new Vector3d(0,-body.getAngularVelocity(new Vector3d()).y*hold,0);
        if(linear.isFinite() && angular.isFinite()) body.addLinearAndAngularVelocity(linear,angular);
    }
    private double openWater() {
        var at=crew.position();
        double best=crew.heading(),score=-1;
        for(int i=0;i<Seamanship.RAYS;i++) {
            double h=i*360./Seamanship.RAYS;
            double free=Math.min(120,crew.fleet.chart.clear(at.x,at.z,h,96,crew.draft()));
            if(free>score) { score=free; best=h; }
        }
        return best;
    }

    /** Yards square to the wind that reaches them, and as much canvas as the captain can use. */
    void trim(List<Station> stations) {
        double throttle=hurry<0?this.throttle:hurry;
        boolean reef=crew.level.isThundering();
        boolean astern=astern();
        double share=astern?.8:Math.abs(throttle)<.05?0:Math.clamp(.35+.65*throttle,0,1)*(reef?.6:1);
        var wind=CrewRig.wind(crew.level,crew.anchor);
        double off=Seamanship.wrap(Seamanship.heading(wind.x,wind.z)-crew.heading());
        double brace=Math.clamp(off*.5,-40,40);
        boolean told=false;
        for(var s:stations) if(s instanceof Station.Winch winch) {
            winch.order(share,-brace);
            var sails=told?List.<net.minecraft.world.level.block.entity.BlockEntity>of():winch.sails();
            if(!sails.isEmpty()) { told=true; CrewRig.aback(crew.level,sails.getFirst().getBlockPos(),astern); }
        }
        oars(stations,astern);
    }
    /** The sweeps come out when the wind does not do the work: against it, going astern, alongside and in a fight. */
    private void oars(List<Station> stations,boolean astern) {
        stroke=0;
        long now=crew.level.getGameTime();
        if(crew.anchored() || stations.stream().noneMatch(s->s instanceof Station.Bench)) { pull=0; rowers=false; return; }
        double error=Seamanship.wrap(course-crew.heading());
        pull=Math.abs(error)>(pull==0?24:9)?(int)Math.signum(error):0;
        stroke=asked>.3?1:asked<-.3?-1:0;
        boolean work=stroke!=0 || pull!=0 && Math.abs(throttle)>.05;
        if(work && (astern || mooring() || crew.quarry!=null || crew.sailing()<.72 || pull!=0 && crew.speed()<2)) rowing=now;
        rowers=rowing!=Long.MIN_VALUE && now-rowing<180 && now>=rowing;
        if(!work) pull=0;
    }
}
