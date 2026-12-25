package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.crew.CrewPose.Act;
import com.toin.piratesableseas.flood.ShipFloodManager;
import com.toin.piratesableseas.hull.HullDamageData;
import com.toin.piratesableseas.navigation.CrewRig;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.*;
import it.unimi.dsi.fastutil.longs.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector3d;

/**
 * A crew and the ship under it. Sable owns the hull. This class decides who stands where, keeps the machines
 * simulated while somebody works them and hands everything back as real blocks when nobody does.
 */
public final class CrewShip implements CrewedShip {
    static final String DATA="sableseas_crew";
    private static final ShipDefinition.Handling HANDLING=ShipDefinition.Handling.DEFAULT;
    final CrewFleet fleet;
    final ServerLevel level;
    final ServerSubLevel ship;
    /** Plot positions change when Sable reloads a ship, so whatever is saved counts from here. */
    final BlockPos anchor;
    final DeckMap deck;
    final Direction bow;
    final ResourceLocation id;
    final ShipDefinition def;
    final SeaPilot pilot;
    private final String faction;
    /** Structure corner, from the anchor. */
    private final BlockPos corner;
    final List<Sailor> sailors=new ArrayList<>();
    final List<Station> stations=new ArrayList<>();
    CaptainBrain brain;
    ResourceLocation brainId;
    /** What this kind of ship does besides sailing and fighting, most important first. */
    final Map<ResourceLocation,ShipHabit> habits=new LinkedHashMap<>();
    /** The ship this one keeps close to. */
    UUID leader;
    int berth;
    private Gangway side;
    final Housekeeping house=new Housekeeping(this);
    Quarry quarry;
    Vec3 home;
    private Mood mood=Mood.PATROL;
    private boolean active=true,watched=true,rigged;
    /** Far from everybody and at peace: she keeps her course and the hands move on every fifth tick. */
    private boolean distant,held,engaged;
    private int strength;
    private Vec3 position=Vec3.ZERO,velocity=Vec3.ZERO;
    private double heading,flood,wet=1,length=16,sails=1,reach=-1;
    private long alarm=-10_000,hit=-10_000,nextShot,scanned=Long.MIN_VALUE,quiet;
    private int salvo,salvos,keelUp;
    private List<Player> boarders=List.of();
    private final Set<UUID> grudges=new HashSet<>();

    CrewShip(CrewFleet fleet,ServerSubLevel ship,ResourceLocation id,ShipDefinition def,String faction,Direction bow,BlockPos corner) {
        this.fleet=fleet;
        this.ship=ship;
        this.id=id;
        this.def=def;
        this.faction=faction;
        level=fleet.level;
        anchor=ship.getPlot().getCenterBlock();
        this.corner=corner;
        deck=new DeckMap(level);
        this.bow=bow!=null?bow:guessBow();
        measure();
        home=position;
        pilot=new SeaPilot(this);
        scan();
        if(def==null) { mood=Mood.MANUAL; return; }
        CrewFleet.command(this,def.behavior().brain());
        for(var h:def.habits()) habits.put(h.kind().id(),h.start(this));
    }

    // ------------------------------------------------------------ state
    @Override public boolean active() { return active && !ship.isRemoved(); }
    @Override public Optional<ResourceLocation> definition() { return Optional.ofNullable(id); }
    @Override public ServerLevel level() { return level; }
    @Override public ServerSubLevel ship() { return ship; }
    @Override public String faction() { return faction; }
    @Override public Vec3 position() { return position; }
    /** Blocks per tick, as every entity in the game. */
    @Override public Vec3 velocity() { return velocity; }
    @Override public double heading() { return heading; }
    @Override public double flooding() { return flood; }
    @Override public Mood mood() { return mood; }
    @Override public void mood(Mood next) {
        if(mood==next) return;
        mood=next;
        if(next==Mood.CHASE || next==Mood.ENGAGE) alarm=level.getGameTime();
    }
    @Override public List<Mob> crew() { return sailors.stream().map(s->s.mob).filter(Objects::nonNull).toList(); }
    @Override public List<CrewStation> stations() { return List.copyOf(stations); }
    ShipDefinition.Handling handling() { return def==null?HANDLING:def.handling(); }
    ShipDefinition.Gunnery gunnery() { return def==null?ShipDefinition.Gunnery.DEFAULT:def.gunnery(); }
    ShipDefinition.Behavior behavior() { return def==null?ShipDefinition.Behavior.DEFAULT:def.behavior(); }
    Component name() { return def==null?Component.translatable("ship.sableseas.unnamed"):def.name(); }
    double draft() { return handling().draft(); }
    /** Plot position of the structure's corner, or null for ships that came from no file. */
    BlockPos corner() { return corner==null?null:anchor.offset(corner); }
    double speed() { return velocity.horizontalDistance()*20; }
    double length() { return length; }
    double wetness() { return wet; }
    boolean afloat() { return wet>.3; }
    /** Degrees between the ship's own grid and the world. */
    double turn() { return Seamanship.wrap(heading-bow.toYRot()); }
    double bearing(Vec3 point) { return Seamanship.heading(point.x-position.x,point.z-position.z); }
    boolean boarding(SubLevel other) { return quarry!=null && quarry.ship==other; }
    @Override public boolean troubled() { return quarry!=null || !boarders.isEmpty() || underFire() || resting(); }
    boolean alarmed() { return level.getGameTime()-alarm<200; }
    boolean underFire() { return level.getGameTime()-hit<160; }
    boolean resting() { return mood==Mood.STRUCK || mood==Mood.SINKING; }
    double strengthLeft() { return strength==0?0:(double)sailors.size()/strength; }
    double rigging() { return sails; }
    List<Player> boarders() { return boarders; }

    @Override public double speedLimit() {
        var h=handling();
        double sail=sailing(),oars=.85*rowing();
        // Sweeps do not mind where the wind comes from. With both at work she goes a little faster than with the better of the two.
        return h.speed()*CrewConfig.speed.get()*(oars==0?sail:Math.min(1.15,Math.max(sail,oars)+.2*Math.min(sail,oars)))*(1-.75*Math.min(1,flood/.6));
    }
    /** Share of her best speed that the canvas gives with this wind. */
    double sailing() {
        var h=handling();
        var wind=CrewRig.wind(level,anchor);
        double run=Seamanship.sail(heading-Seamanship.heading(wind.x,wind.z));
        double canvas=1;
        double area=0,set=0;
        for(var s:stations) if(s instanceof Station.Winch w) { area+=w.area(); set+=w.area()*w.canvas()*w.condition(); }
        if(area>0) canvas=.2+.8*set/area;
        return (1-h.windInfluence()*(1-run))*canvas;
    }
    /** Share of the sweeps with somebody pulling. */
    double rowing() {
        int all=0,busy=0;
        for(var s:stations) if(s instanceof Station.Bench b) { all++; if(b.manned()) busy++; }
        return all==0 || pilot==null || pilot.stroke==0 && pilot.pull==0?0:(double)busy/all;
    }
    Vec3 velocityAt(Vec3 point) {
        var spin=ship.latestAngularVelocity;
        var arm=new Vector3d(point.x-position.x,point.y-position.y,point.z-position.z);
        var v=new Vector3d(spin).cross(arm).add(ship.latestLinearVelocity).div(20);
        return v.isFinite()?new Vec3(v.x,v.y,v.z):velocity;
    }
    Vec3 motion(LivingEntity who) {
        var under=Sable.HELPER.getTrackingOrVehicleSubLevel(who);
        var root=who.getRootVehicle();
        if(under instanceof ServerSubLevel s) {
            var v=s.latestLinearVelocity;
            return new Vec3(v.x/20,0,v.z/20);
        }
        return new Vec3(root.getX()-root.xo,0,root.getZ()-root.zo);
    }

    private void measure() {
        var pose=ship.logicalPose();
        var p=pose.position();
        position=new Vec3(p.x,p.y,p.z);
        var f=pose.transformNormal(new Vector3d(bow.getStepX(),0,bow.getStepZ()));
        heading=Seamanship.heading(f.x,f.z);
        var body=RigidBodyHandle.of(ship);
        if(body!=null && body.isValid()) {
            var v=body.getLinearVelocity(new Vector3d());
            velocity=new Vec3(v.x/20,v.y/20,v.z/20);
        }
    }
    private void sound() {
        var box=ship.boundingBox();
        double surface=fleet.surface(position.x,position.y,position.z);
        var up=ship.logicalPose().transformNormal(new Vector3d(0,1,0));
        wet=up.y<.35?0:Math.clamp((surface-box.minY())/Math.max(1.5,draft()*.7),0,1);
        var plot=ship.getPlot().getBoundingBox();
        length=plot==null?16:Math.max(plot.maxX()-plot.minX(),plot.maxZ()-plot.minZ())+1;
        double area=0,sound=0;
        for(var s:stations) if(s instanceof Station.Winch w) { area+=w.area(); sound+=w.area()*w.condition(); }
        sails=area==0?1:sound/area;
        var hold=ShipFloodManager.status(level,ship.getUniqueId().toString());
        flood=hold==null || hold.interiorCells()==0?0:Math.min(1,hold.volume()/hold.interiorCells());
    }
    private Direction guessBow() {
        Direction wheel=null;
        for(var entity:machines()) {
            if(CrewRig.canvas(entity)) return CrewRig.front(entity);
            if(entity instanceof FixtureEntity f) { if(f.isCore() && f.kind()==FixtureEntity.Kind.HELM) wheel=f.facing.getOpposite(); }
            else if(Station.Wheel.wheel(entity.getBlockState()))
                wheel=entity.getBlockState().getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING).getOpposite();
        }
        return wheel==null?Direction.NORTH:wheel;
    }
    List<net.minecraft.world.level.block.entity.BlockEntity> machines() {
        var found=new ArrayList<net.minecraft.world.level.block.entity.BlockEntity>();
        for(var holder:ship.getPlot().getLoadedChunks()) found.addAll(holder.getChunk().getBlockEntities().values());
        return found;
    }

    /** Finds every machine a crew can work. Stations already known keep their people. */
    void scan() {
        scanned=level.getGameTime();
        for(var it=stations.iterator();it.hasNext();) {
            var s=it.next();
            if(s.present()) continue;
            if(s.worker!=null) s.worker.leave();
            it.remove();
        }
        var known=new HashSet<BlockPos>();
        stations.forEach(s->{
            if(s instanceof Station.Bench b) known.addAll(b.sweeps);
            else if(!(s instanceof Station.Post p && !p.aloft) && !(s instanceof Station.Errand)) known.add(s.pos);
        });
        binnacle=null;
        davits.clear();
        bollards.clear();
        for(var entity:machines()) {
            var pos=entity.getBlockPos();
            var part=CrewRig.part(entity);
            if(part==CrewRig.Part.BINNACLE) binnacle=pos.immutable();
            if(part==CrewRig.Part.DAVIT) davits.add(pos.immutable());
            if(part==CrewRig.Part.BOLLARD) bollards.add(pos.immutable());
            if(known.contains(pos)) continue;
            Station found=null;
            if(part==CrewRig.Part.SWEEP) {
                int row=Station.Bench.row(this,pos);
                var mate=stations.stream().filter(s->s instanceof Station.Bench b && b.sweeps.size()==1 && Station.Bench.row(this,b.pos)==row).findFirst();
                if(mate.isPresent()) ((Station.Bench)mate.get()).add(pos); else stations.add(new Station.Bench(this,pos));
                continue;
            }
            if(part==CrewRig.Part.PUMP) found=new Station.Pump(this,pos);
            if(part==CrewRig.Part.NEST) found=new Station.Post(this,pos,Role.LOOKOUT);
            if(entity instanceof FixtureEntity f) {
                if(f.isCore()) found=f.kind()==FixtureEntity.Kind.HELM?Station.Wheel.find(this,pos):Station.Gun.find(this,pos);
            } else if(CrewRig.winch(entity)) { if(CrewRig.sail(entity)!=null) found=new Station.Winch(this,pos); }
            else if(entity instanceof com.toin.piratesableseas.anchor.AnchorBlockEntity) {
                // Two hands on opposite handles.
                stations.add(new Station.Capstan(this,pos,0));
                found=new Station.Capstan(this,pos,2);
            }
            else if(CannonBridge.mount(entity)) found=Station.Gun.find(this,pos);
            else if(Station.Wheel.wheel(entity.getBlockState())) found=Station.Wheel.find(this,pos);
            if(found!=null) { stations.add(found); known.add(pos); }
        }
        if(stations.stream().noneMatch(s->s instanceof Station.Heads)) for(var entity:machines()) if(CrewRig.part(entity)==CrewRig.Part.BEAKHEAD) {
            var heads=new Station.Heads(this,entity.getBlockPos());
            if(heads.present()) stations.add(heads);
            break;
        }
        if(def!=null && corner!=null && stations.stream().noneMatch(s->s instanceof Station.Post p && !p.aloft))
            for(var post:def.posts()) {
                var at=anchor.offset(corner).offset(post.pos());
                // The crow's nest is a post of its own already.
                if(stations.stream().noneMatch(s->s instanceof Station.Post p && p.aloft && p.pos.equals(at))) stations.add(new Station.Post(this,at,post.role()));
            }
        rigged=stations.stream().anyMatch(s->s instanceof Station.Wheel);
    }
    Station.Wheel wheel() {
        for(var s:stations) if(s instanceof Station.Wheel w) return w;
        return null;
    }
    /** Down or on its way: she stays where she is until it is off the bottom. */
    boolean anchored() {
        for(var s:stations) if(s instanceof Station.Capstan c && !c.free()) return true;
        return false;
    }
    /** Where the binnacle stands, if there is one, and the davits and the bollards. */
    private BlockPos binnacle;
    private final List<BlockPos> davits=new ArrayList<>(),bollards=new ArrayList<>();
    /** The compass keeps her on course while the helmsman does something else. Not with strangers on deck. */
    boolean selfSteering() { return binnacle!=null && !resting() && boarders.isEmpty() && CrewRig.part(level.getBlockEntity(binnacle))==CrewRig.Part.BINNACLE; }
    /** Without a hand on the wheel she only drifts. Hulls that never had one steer by themselves. */
    double steering() { var w=wheel(); return w==null || w.manned()?1:selfSteering()?.6:0; }

    // ------------------------------------------------------------ the ship's day
    /** The mobs of such crews. The world leaves them out of four ticks in five. */
    private static final Set<Entity> DROWSY=Collections.newSetFromMap(new WeakHashMap<>());
    static boolean drowsy(Entity entity) {
        return !DROWSY.isEmpty() && (entity.level().getGameTime()+entity.getId())%5!=0 && DROWSY.contains(entity);
    }
    private void distant(boolean now) {
        if(now) for(var s:sailors) { if(s.mob!=null) DROWSY.add(s.mob); }
        else if(distant) for(var s:sailors) DROWSY.remove(s.mob);
        distant=now;
    }
    boolean distant() { return distant; }
    private boolean remote() {
        if(def==null || brain==null || engaged || quarry!=null || !boarders.isEmpty() || alarmed() || underFire() || resting() || flood>.02 || pilot.pressed()
                || !CrewConfig.spareFar() || !com.toin.piratesableseas.hull.SeaField.far(level,ship)) return false;
        for(var s:sailors) if(s.visiting() || s.free() || s.lent) return false;
        return true;
    }

    void tick() {
        long now=level.getGameTime(),beat=now+ship.getRuntimeId();
        measure();
        if(beat%5==0) distant(remote());
        else if(distant) {
            if(!underFire() && !alarmed()) {
                if(held) pilot.steer();
                if(flood<.45) pilot.support();
                return;
            }
            distant(false);
        }
        watched=distant || !ship.getTrackingPlayers().isEmpty();
        deck.refresh();
        if(distant?beat%20==0:now%20==ship.getRuntimeId()%20) sound();
        if(now-scanned>200 || now<scanned) scan();
        for(var it=List.copyOf(sailors).iterator();it.hasNext();) {
            var s=it.next();
            if(s.tick(watched)) continue;
            s.leave();
            s.spill();
            sailors.remove(s);
            if(s.mob!=null && !s.mob.isAlive()) alarm=now;
        }
        if(sailors.isEmpty()) {
            if(def!=null || strength>0) finish(CrewedShipEvent.Defeated.Cause.CREW_LOST);
            return;
        }
        strength=Math.max(strength,sailors.size());
        if(quarry!=null) {
            quarry.update();
            if(quarry.gone()) quarry=null;
        }
        if((now+ship.getRuntimeId())%10==0) {
            welcome();
            if(!judge()) return;
            battle();
            muster();
        }
        if((now+ship.getRuntimeId())%5==0) {
            if(brain!=null && !resting()) {
                brain.look(this);
                boolean busy=false;
                for(var h:habits.values()) if(busy=h.think(this)) break;
                engaged=busy;
                if(!busy) brain.think(this);
            }
            pilot.look();
            pilot.trim(stations);
        }
        if(brain!=null && !resting()) for(var h:habits.values()) h.tick(this);
        for(var s:List.copyOf(stations)) s.tick(watched);
        stations.removeIf(s->s instanceof Station.Errand e && e.over && e.worker==null);
        held=!resting() && (rigged?wheel()!=null && wheel().simulated():!sailors.isEmpty() && def!=null);
        CrewRig.pilot(ship,held);
        if(def!=null && !resting() && flood<.45) pilot.support();
        var w=wheel();
        held&=w==null || w.manned() || selfSteering();
        if(held) {
            pilot.steer();
            if(w!=null) w.rudder(pilot.rudder);
        } else {
            pilot.drift();
            // A boarder who takes the wheel from them does get to steer.
            if(def!=null && !resting() && w!=null && !CrewRig.steered(level,w.pos)) pilot.heave();
        }
        gunnery(now);
    }

    /** Notices players who came aboard uninvited. */
    private void welcome() {
        long now=level.getGameTime();
        var found=new ArrayList<Player>();
        for(var player:level.players()) {
            if(player.isSpectator() || player.isCreative() || !player.isAlive() || player.distanceToSqr(position)>96*96) continue;
            if(Sable.HELPER.getTrackingOrVehicleSubLevel(player)==ship && hostile(player)) found.add(player);
        }
        if(!found.isEmpty() && boarders.isEmpty()) shout("boarders");
        boarders=found;
        if(found.isEmpty() || resting()) return;
        alarm=now;
        var fighters=new ArrayList<>(sailors);
        fighters.removeIf(s->s.mob==null || s.visiting());
        fighters.sort(Comparator.comparingDouble(s->rank(s)*6+s.mob.distanceTo(nearest(s,found))));
        int calls=2+3*found.size();
        for(var s:fighters) {
            var foe=nearest(s,found);
            boolean cornered=s.mob.distanceToSqr(foe)<16;
            boolean steers=s.post instanceof Station.Wheel;
            if(steers && !cornered) continue;
            if(calls-->0 || cornered) s.unleash(foe,70);
        }
    }
    /** While shots, a ram or a boarding party go between two hulls, both are in combat mode: what they lose is kept for the repair kit. */
    private void battle() {
        if(resting() || quarry==null && boarders.isEmpty()) return;
        boolean ships=quarry!=null && quarry.ship!=null && !quarry.ship.isRemoved();
        if(!boarders.isEmpty() || ships && (mood==Mood.ENGAGE || underFire())) fleet.fighting(ship);
        if(ships && (mood==Mood.ENGAGE || underFire() || !boarders.isEmpty())) fleet.fighting(quarry.ship);
    }
    private static Player nearest(Sailor s,List<Player> players) {
        return players.stream().min(Comparator.comparingDouble(p->p.distanceToSqr(s.mob))).orElseThrow();
    }
    private static int rank(Sailor s) {
        return switch(s.role) { case MARINE -> 0; case SAILOR -> 1; case CAPTAIN,LOOKOUT -> 2; case GUNNER -> 3; case HELMSMAN -> 5; };
    }

    /** Sinking and giving up. Returns false when there is no crew any more. */
    private boolean judge() {
        if(mood==Mood.MANUAL) return true;
        // Keel up for ten seconds is a lost ship, however dry the hold still is.
        keelUp=ship.logicalPose().transformNormal(new Vector3d(0,1,0)).y<.3?keelUp+1:0;
        if(flood>.66 || flood>.4 && !afloat() || keelUp>20) {
            shout("abandon");
            mood=Mood.SINKING;
            lifeboats();
            finish(CrewedShipEvent.Defeated.Cause.SUNK);
            return false;
        }
        double courage=behavior().courage();
        boolean broken=sailors.size()<=Math.max(1,strength*.25) || sailors.size()<=strength*.4 && flood>.35;
        if(mood!=Mood.STRUCK && broken && courage<.95 && (!boarders.isEmpty() || underFire())
                && level.random.nextDouble()<.12*(1.4-courage)) strike();
        return true;
    }
    /** Whoever is close to the davits goes down with the boats. The rest swims. */
    void lifeboats() {
        var left=new ArrayList<>(sailors);
        left.removeIf(s->s.mob==null || !s.mob.isAlive() || s.visiting());
        for(var davit:davits) {
            if(left.isEmpty()) return;
            var boat=CrewRig.lower(level,davit);
            if(boat==null) continue;
            var out=Sailor.world(ship,davit.getCenter().add(Vec3.atLowerCornerOf(CrewRig.outward(level.getBlockEntity(davit)).getNormal()))).subtract(Sailor.world(ship,davit.getCenter()));
            for(int i=boat instanceof net.minecraft.world.entity.vehicle.ChestBoat?1:0;i<2 && !left.isEmpty();i++) {
                var s=closest(left,davit.getCenter());
                left.remove(s);
                sailors.remove(s);
                s.discharge();
                s.mob.startRiding(boat,true);
            }
            boat.setDeltaMovement(out.x*.35,0,out.z*.35);
        }
    }
    void strike() {
        mood=Mood.STRUCK;
        quarry=null;
        shout("struck");
        habits.values().forEach(h->h.end(this));
        for(var s:sailors) { s.leave(); s.lent=false; s.show(Act.YIELD,BlockPos.ZERO); s.look=null; }
        handOver();
        CrewRig.pilot(ship,false);
        NeoForge.EVENT_BUS.post(new CrewedShipEvent.Struck(this));
    }
    /** Every machine becomes real at once. */
    private void handOver() {
        if(binnacle!=null) CrewRig.course(level,binnacle,false,0);
        for(var s:stations) if(s instanceof Station.Winch w && !w.sails().isEmpty()) { CrewRig.aback(level,w.sails().getFirst().getBlockPos(),false); break; }
        for(var s:stations) { var core=s.core(); if(core!=null) core.restore(null); }
    }
    void finish(CrewedShipEvent.Defeated.Cause cause) {
        if(!active) return;
        habits.values().forEach(h->h.end(this));
        active=false;
        distant(false);
        for(var s:List.copyOf(sailors)) s.discharge();
        handOver();
        CrewRig.pilot(ship,false);
        var tag=ship.getUserDataTag();
        if(tag!=null && tag.contains(DATA)) {
            tag=tag.copy();
            tag.remove(DATA);
            ship.setUserDataTag(tag);
        }
        fleet.dismiss(this);
        NeoForge.EVENT_BUS.post(new CrewedShipEvent.Defeated(this,cause));
        if(cause==CrewedShipEvent.Defeated.Cause.CREW_LOST) tell(Component.translatable("message.sableseas.crew.taken",name()),72);
        sailors.clear();
        stations.clear();
    }
    /** The chunk goes to sleep. The mobs travel in the ship's own save. */
    void unload() {
        active=false;
        distant(false);
        CrewRig.pilot(ship,false);
        for(var s:sailors) if(s.mob!=null && !s.mob.isRemoved()) s.mob.discard();
    }

    // ------------------------------------------------------------ who does what
    private List<Sailor> spare(java.util.function.Predicate<Sailor> fit) {
        var list=new ArrayList<Sailor>();
        for(var s:sailors) if(s.ready() && !s.pinned && !s.lent && s.post==null && fit.test(s)) list.add(s);
        return list;
    }
    private void fill(Station station,Role... roles) {
        if(station.worker!=null) return;
        for(var role:roles) {
            var hands=spare(s->s.role==role);
            if(hands.isEmpty()) continue;
            station.take(closest(hands,station.stand));
            return;
        }
        // A place to stand is the first thing to leave when there is work.
        if(station instanceof Station.Post) return;
        for(var role:roles) {
            var hands=sailors.stream().filter(s->s.role==role && s.ready() && !s.pinned && !s.lent && s.post instanceof Station.Post).toList();
            if(hands.isEmpty()) continue;
            var hand=closest(hands,station.stand);
            hand.leave();
            station.take(hand);
            return;
        }
    }
    private static Sailor closest(List<Sailor> hands,Vec3 to) {
        return hands.stream().min(Comparator.comparingDouble(s->s.local.distanceToSqr(to))).orElseThrow();
    }
    private void muster() {
        if(resting()) return;
        boolean action=quarry!=null;
        // Errands first: they are born from what is broken right now.
        chores();
        ropes();
        var wheel=wheel();
        // Sailing alone, the one at the wheel leaves it to the binnacle for as long as there is work.
        boolean solo=wheel!=null && selfSteering() && wheel.simulated() && !action && sailors.stream().noneMatch(s->s.role==Role.SAILOR || s.role==Role.MARINE || s.role==Role.GUNNER);
        if(solo && wheel.worker!=null && !wheel.worker.pinned && work()) wheel.worker.leave();
        if(wheel!=null && !solo) fill(wheel,Role.HELMSMAN,Role.CAPTAIN,Role.SAILOR,Role.MARINE,Role.GUNNER,Role.LOOKOUT);
        if(binnacle!=null) CrewRig.course(level,binnacle,wheel!=null && wheel.simulated() && !wheel.manned() && selfSteering(),heading+180);
        for(var s:stations) if(s instanceof Station.Pump p) {
            if(p.wanted()) fill(p,Role.SAILOR,Role.MARINE,Role.GUNNER,Role.HELMSMAN,Role.CAPTAIN);
            else if(p.worker!=null && !p.worker.pinned) p.worker.leave();
        }

        var guns=new ArrayList<Station.Gun>();
        for(var s:stations) if(s instanceof Station.Gun g) guns.add(g);
        if(action) {
            double bearing=quarry.bearing();
            var value=new IdentityHashMap<Station.Gun,Double>();
            for(var g:guns) {
                var beam=g.beam();
                double bears=Math.cos(Math.toRadians(Seamanship.wrap(Seamanship.heading(beam.x,beam.z)-bearing)));
                value.put(g,bears+(g.worker!=null?.45:0)+(g.loaded()?.1:0));
            }
            guns.sort(Comparator.comparingDouble(g->-value.get(g)));
            int hands=(int)sailors.stream().filter(s->s.ready() && !s.pinned && s.role==Role.GUNNER).count();
            int serve=Math.min(guns.size(),Math.max((hands+1)/2,Math.min(hands,(guns.size()+1)/2)));
            for(int i=serve;i<guns.size();i++) if(guns.get(i).worker!=null && !guns.get(i).worker.pinned) guns.get(i).worker.leave();
            for(var g:guns.subList(0,serve)) fill(g,Role.GUNNER,Role.MARINE);
            for(var g:guns.subList(0,serve)) {
                if(g.worker==null || g.mate!=null) continue;
                var spare=spare(s->s.role==Role.GUNNER);
                if(!spare.isEmpty()) g.help(closest(spare,g.stand));
            }
        } else for(var g:guns) {
            // In quiet waters a gun is loaded, secured and left alone, which makes it a real cannon again.
            if(g.phase!=CannonDrill.READY) fill(g,Role.GUNNER);
            else if(g.worker!=null && !g.worker.pinned && !alarmed()) g.worker.leave();
        }

        Station.Winch slack=null;
        double most=.12;
        for(var s:stations) if(s instanceof Station.Winch w) {
            if(w.worker!=null) { if(w.pending()<.08 && w.worker.arrived() && !w.worker.pinned && !w.worker.busy()) w.worker.leave(); continue; }
            double pending=w.pending();
            if(pending>most) { most=pending; slack=w; }
        }
        for(var s:stations) if(s instanceof Station.Capstan c) {
            if(c.wanted()) fill(c,hands(solo,Role.SAILOR,Role.MARINE,Role.GUNNER));
            else if(c.worker!=null && !c.worker.pinned) c.worker.leave();
        }
        if(slack!=null) fill(slack,hands(solo,action?new Role[]{Role.SAILOR,Role.MARINE}:new Role[]{Role.SAILOR,Role.MARINE,Role.GUNNER}));
        for(var s:stations) if(s instanceof Station.Bench b) {
            if(pilot.rowers) fill(b,Role.MARINE,Role.SAILOR);
            else if(b.worker!=null && !b.worker.pinned) b.worker.leave();
        }
        for(var s:List.copyOf(stations)) {
            if(s instanceof Station.Post p) fill(p,p.role);
            if(s instanceof Station.Errand e) fill(e,hands(solo,Role.SAILOR,Role.MARINE,Role.GUNNER));
        }
        if(solo) fill(wheel,Role.HELMSMAN,Role.CAPTAIN);
        idle(action);
    }
    private static Role[] hands(boolean solo,Role... usual) { return solo?new Role[]{Role.HELMSMAN,Role.CAPTAIN}:usual; }
    /** Something to do away from the wheel. */
    private boolean work() {
        for(var s:stations) if(s instanceof Station.Errand e?e.worker==null && !e.over:s instanceof Station.Winch w?w.pending()>.12:s instanceof Station.Pump p?p.wanted():s instanceof Station.Capstan c && c.wanted()) return true;
        return false;
    }

    // ------------------------------------------------------------ mooring ropes
    /** The own bollard with a rope to the ship alongside, and the bollard at the other end. */
    BlockPos hawser;
    private BlockPos cleat;
    private ServerSubLevel friend;
    /** While she lies beside another ship and both have a bollard free, a rope goes across. It comes off before she leaves. */
    private void ropes() {
        if(bollards.isEmpty() || tow) return;
        var beside=pilot.beside();
        if(hawser!=null) {
            if(!CrewRig.moored(level,hawser)) hawser=null;
            else if(beside!=friend && stations.stream().noneMatch(s->s instanceof Station.Errand e && e.job==Station.Errand.Job.UNTIE)) errand(Station.Errand.Job.UNTIE,hawser);
            return;
        }
        if(beside==null || quarry!=null || stations.stream().anyMatch(s->s instanceof Station.Errand e && e.job==Station.Errand.Job.TIE)) return;
        double best=14;
        BlockPos own=null;
        for(var holder:beside.getPlot().getLoadedChunks()) for(var entity:holder.getChunk().getBlockEntities().values()) {
            if(!CrewRig.free(entity)) continue;
            var there=Sailor.world(beside,entity.getBlockPos().getCenter());
            for(var at:bollards) {
                double far=Sailor.world(ship,at.getCenter()).distanceTo(there);
                if(far>=best || !CrewRig.free(level.getBlockEntity(at))) continue;
                best=far;
                own=at;
                cleat=entity.getBlockPos().immutable();
            }
        }
        if(own==null) return;
        friend=beside;
        errand(Station.Errand.Job.TIE,own);
    }
    private boolean errand(Station.Errand.Job job,BlockPos at) {
        var stand=deck.reach(at,walkable());
        if(stand==null) return false;
        stations.add(new Station.Errand(this,job,at,deck.point(stand)));
        return true;
    }
    /** A habit that tows wants the ropes for itself, so the one that held her alongside comes off first. */
    boolean tow;
    void towing(boolean on) {
        tow=on;
        if(!on) return;
        for(var s:stations) if(s instanceof Station.Errand e && (e.job==Station.Errand.Job.TIE || e.job==Station.Errand.Job.UNTIE)) { e.over=true; if(e.worker!=null) e.worker.leave(); }
        if(hawser!=null) CrewRig.castOff(level,hawser);
        hawser=null;
    }
    List<BlockPos> bollards() { return bollards; }
    Station.Pump pump() { for(var s:stations) if(s instanceof Station.Pump p) return p; return null; }
    /** People without a post still behave like people: they look at the enemy, shoot from the rail or stroll about. */
    private void idle(boolean action) {
        for(var s:sailors) {
            if(s.lent) continue;
            if(!s.ready() || s.post!=null) { if(s.post==null) s.look=null; continue; }
            s.show(action && s.role==Role.CAPTAIN?Act.POINT:Act.NONE,BlockPos.ZERO);
            s.look=action?quarry.at:null;
            if(!s.arrived() || level.random.nextInt(action?14:9)!=0) continue;
            var step=s.local.add(level.random.nextInt(9)-4,0,level.random.nextInt(13)-6);
            var cell=deck.settle(step);
            if(cell!=null && Math.abs(cell.getY()-s.local.y)<1.6 && !deck.ladder(cell)) s.go(deck.point(cell));
        }
    }

    // ------------------------------------------------------------ damage control
    private void chores() {
        long now=level.getGameTime();
        if(now%40>=10) return;
        int open=0;
        var taken=new HashSet<BlockPos>();
        for(var s:stations) if(s instanceof Station.Errand e) { open++; taken.add(e.pos); }
        if(open>=4) return;
        open+=house.alarm(4-open,taken);
        var self=ship.getUniqueId().toString();
        var harm=HullDamageData.get(level);
        for(var d:harm.damage.values()) {
            if(open>=4) return;
            var pos=BlockPos.of(d.pos());
            if(!d.shipId().equals(self) || !d.leaks() || taken.contains(pos)) continue;
            var stand=deck.reach(pos.relative(d.outside().getOpposite()),walkable());
            if(stand==null) continue;
            stations.add(new Station.Errand(this,Station.Errand.Job.PLUG,pos,deck.point(stand)));
            if(open++==0) shout("leak");
        }
        if(quarry!=null && mood!=Mood.REPAIR) return;
        for(var lost:CrewRig.wreckage(level,ship).entrySet()) {
            if(open>=4) return;
            if(taken.contains(lost.getKey()) || !plank(lost)) continue;
            var stand=deck.reach(lost.getKey(),walkable());
            if(stand==null) continue;
            stations.add(new Station.Errand(this,Station.Errand.Job.PLANK,lost.getKey(),deck.point(stand)));
            open++;
        }
        // A pump lifts more than three buckets. They only come out as well when it cannot keep up.
        for(int hands=pump()!=null?flood>.2?2:0:flood>.08?3:flood>.003?1:0;hands>0 && open<4;hands--) {
            var low=puddle();
            var stand=low==null?null:deck.stands(low) && walkable().contains(low.asLong())?low:deck.reach(low,walkable());
            if(stand!=null && !taken.contains(low)) { stations.add(new Station.Errand(this,Station.Errand.Job.BAIL,low,deck.point(stand))); taken.add(low); open++; }
        }
        if(quarry==null) house.rounds(4-open,taken);
    }
    private boolean plank(Map.Entry<BlockPos,net.minecraft.world.level.block.state.BlockState> lost) {
        return level.isEmptyBlock(lost.getKey()) && !lost.getValue().hasBlockEntity()
                && lost.getValue().getCollisionShape(level,lost.getKey()).max(Direction.Axis.Y)>=1;
    }
    private LongSet walkable=LongSets.EMPTY_SET;
    private long walked=-10_000;
    /** Every cell the crew can walk to from where they are. */
    LongSet walkable() {
        long now=level.getGameTime();
        if(now-walked<100 && now>=walked && !walkable.isEmpty()) return walkable;
        walked=now;
        walkable=LongSets.EMPTY_SET;
        for(var s:sailors) {
            if(s.visiting() || s.mob==null) continue;
            var cell=deck.settle(s.local);
            if(cell==null || walkable.contains(cell.asLong())) continue;
            var part=deck.region(cell);
            if(part.size()>walkable.size()) walkable=part;
        }
        return walkable;
    }
    /** Water in the hold, close to the bottom. */
    private BlockPos puddle() {
        var box=ship.getPlot().getBoundingBox();
        if(box==null) return null;
        var self=ship.getUniqueId().toString();
        for(int i=0;i<60;i++) {
            var pos=new BlockPos(box.minX()+level.random.nextInt(box.maxX()-box.minX()+1),box.minY()+1+level.random.nextInt(4),
                    box.minZ()+level.random.nextInt(box.maxZ()-box.minZ()+1));
            if(ShipFloodManager.levelAt(level,self,pos.getX(),pos.getY(),pos.getZ())>.05) return pos;
        }
        return null;
    }
    boolean needed(Station.Errand e) {
        return switch(e.job) {
            case PLUG -> { var d=HullDamageData.get(level).damage.get(e.pos.asLong()); yield d!=null && d.leaks(); }
            case PLANK -> CrewRig.wreckage(level,ship).containsKey(e.pos) && level.isEmptyBlock(e.pos);
            case BAIL -> flood>.001 && quarry==null;
            case TIE -> friend!=null && !friend.isRemoved() && pilot.beside()==friend && CrewRig.free(level.getBlockEntity(e.pos));
            case UNTIE -> CrewRig.moored(level,e.pos);
            default -> house.needed(e);
        };
    }
    void finished(Station.Errand e) {
        var self=ship.getUniqueId().toString();
        switch(e.job) {
            case PLUG -> {
                var data=HullDamageData.get(level);
                var d=data.damage.get(e.pos.asLong());
                if(d!=null) data.put(d.repair(d.outside().getOpposite(),false));
                e.over=true;
            }
            case PLANK -> {
                var state=CrewRig.wreckage(level,ship).get(e.pos);
                if(state!=null) level.setBlockAndUpdate(e.pos,state);
                deck.forget();
                e.over=true;
            }
            case BAIL -> {
                float out=0;
                for(int i=0;i<3;i++) out+=ShipFloodManager.scoopVolume(level,self,e.pos.getX(),e.pos.getY(),e.pos.getZ());
                if(out<=0) e.over=true;
            }
            case TIE -> {
                e.over=true;
                if(CrewRig.moor(level,e.pos,cleat)) hawser=e.pos;
            }
            case UNTIE -> { e.over=true; CrewRig.castOff(level,e.pos); hawser=null; }
            default -> house.finished(e);
        }
        if(e.over && e.worker!=null) e.worker.leave();
    }

    // ------------------------------------------------------------ gunnery
    double skill() {
        double skill=gunnery().accuracy()*CrewConfig.accuracy.get();
        if(sailors.stream().noneMatch(s->s.role==Role.CAPTAIN)) skill*=.8;
        if(!boarders.isEmpty()) skill*=.8;
        return Math.clamp(skill,0,1);
    }
    /** Aim improves salvo after salvo while the target keeps the same course. */
    double bracket() { return Math.max(.28,Math.pow(.74,salvos)); }
    int reload(boolean helped) { return (int)Math.max(20,gunnery().reload()*CrewConfig.reload.get()*(helped?1:1.45)); }
    ResourceLocation round() {
        var g=gunnery();
        return quarry!=null && quarry.range()<g.closeRange()?g.closeRound():g.round();
    }
    double reach() {
        if(reach<0) reach=Ballistics.reach(gunnery().charge(),CannonBridge.shell(level,gunnery().round()),Math.toRadians(gunnery().elevate()));
        return Math.min(reach*.96,CrewConfig.cannonRange.get());
    }
    /** Loaded guns on one beam, 0 to 1. side is +1 for starboard. */
    double broadside(int side) {
        int all=0,ready=0;
        for(var s:stations) if(s instanceof Station.Gun g) {
            if(side*Seamanship.wrap(g.gun.muzzle().toYRot()-bow.toYRot())<=0) continue;
            all++;
            if(g.loaded()) ready++;
        }
        return all==0?0:(double)ready/all;
    }
    /** Loaded guns of the whole ship. */
    long loaded() { return stations.stream().filter(s->s instanceof Station.Gun g && g.loaded()).count(); }
    /** Every gun looks over the bow. */
    boolean chaser() {
        boolean any=false;
        for(var s:stations) if(s instanceof Station.Gun g) { if(g.gun.muzzle()!=bow) return false; any=true; }
        return any;
    }
    boolean armed() { return stations.stream().anyMatch(s->s instanceof Station.Gun); }
    Vec3 mark() { return quarry==null?null:quarry.at; }
    void fired(Station.Gun gun) {
        long now=level.getGameTime();
        if(++salvo>=3) { salvo=0; salvos++; }
        alarm=now;
        nextShot=now+4+level.random.nextInt(5);
    }
    void lostMark() { salvos=Math.max(0,salvos-2); }
    private void gunnery(long now) {
        if(quarry==null || resting()) return;
        double range=quarry.range();
        boolean snipe=(now&3)==0;
        if(snipe && range<44) {
            var foe=victim();
            if(foe!=null) for(var s:sailors) if(s.ready() && (s.post==null || s.post instanceof Station.Post)) s.snipe(foe,skill());
        }
        if(range>reach() || now-quarry.seen>60) return;
        var mark=quarry.mark(mood==Mood.EVADE);
        var way=quarry.way.scale(.05);
        int i=0;
        for(var s:stations) {
            if(!(s instanceof Station.Gun g)) continue;
            i++;
            if(!g.loaded() || !g.manned()) continue;
            var beam=g.beam();
            double off=Seamanship.wrap(Seamanship.heading(beam.x,beam.z)-quarry.bearing());
            if(Math.abs(off)>gunnery().traverse()+20) continue;
            if((now+i)%4==0) g.aim(mark,way);
            if(now>=nextShot && g.laid() && clear(g,range)) g.fire();
        }
    }
    private LivingEntity victim() {
        if(quarry.ship==null) return quarry.body;
        LivingEntity best=null;
        for(var player:level.players())
            if(!player.isCreative() && !player.isSpectator() && Sable.HELPER.getTrackingOrVehicleSubLevel(player)==quarry.ship
                    && (best==null || player.distanceToSqr(position)<best.distanceToSqr(position))) best=player;
        if(best!=null) return best;
        var other=fleet.at(quarry.ship);
        if(other==null || other.sailors.isEmpty()) return null;
        return other.sailors.get(level.random.nextInt(other.sailors.size())).mob;
    }
    /** Nobody shoots through their own rigging or through a friend. */
    private boolean clear(Station.Gun gun,double range) {
        var bore=gun.bore();
        var inside=ship.logicalPose().transformNormalInverse(new Vector3d(bore.x,bore.y,bore.z));
        var from=gun.gun.bore().getLast().getCenter();
        for(int i=1;i<=7;i++) {
            var pos=BlockPos.containing(from.x+inside.x*i,from.y+inside.y*i,from.z+inside.z*i);
            if(!level.getBlockState(pos).getCollisionShape(level,pos).isEmpty()) return false;
        }
        for(var friend:fleet.ships()) {
            if(friend==this || friend.ship==quarry.ship || !friend.active() || hates(friend)) continue;
            double dx=friend.position().x-position.x,dz=friend.position().z-position.z,along=dx*bore.x+dz*bore.z;
            if(along>0 && along<range+20 && Math.abs(dx*bore.z-dz*bore.x)<14) return false;
        }
        return true;
    }

    // ------------------------------------------------------------ friends and foes
    boolean hostile(Entity who) {
        if(grudges.contains(who.getUUID())) return true;
        if(!(who instanceof Player player) || def==null) return false;
        var foes=def.allegiance().hostile();
        return foes.contains("players") || foes.contains("outlaws") && SeaLedger.wanted(level,player);
    }
    boolean hates(CrewedShip other) {
        if(other instanceof CrewShip c && grudges.contains(c.ship.getUniqueId())) return true;
        return def!=null && !faction.equals(other.faction()) && def.allegiance().hostile().contains(other.faction());
    }
    double sight() {
        double see=behavior().sight()*CrewConfig.sight.get();
        if(stations.stream().anyMatch(s->s instanceof Station.Post p && p.aloft && p.manned())) see*=1.3;
        if(level.isNight()) see*=.72;
        if(level.isThundering()) see*=.65; else if(level.isRaining()) see*=.82;
        return see;
    }
    /** Somebody hit the ship or one of the crew. */
    void provoke(Entity by) {
        // A bottle or a bolt of their own that lands on the wrong deck.
        if(by instanceof Mob mate && sailor(mate)!=null) return;
        long now=level.getGameTime();
        hit=now;
        alarm=now;
        if(by==null || resting()) return;
        if(by instanceof Mob mob && mob.getPersistentData().contains(Sailor.TAG)) {
            var other=mob.getPersistentData().getCompound(Sailor.TAG).getUUID("Ship");
            if(!other.equals(ship.getUniqueId())) resent(other);
        } else if(by instanceof Player player && !player.isCreative() && !player.isSpectator()) resent(by.getUUID());
        fleet.distress(this,by);
    }
    /** Friends in the same convoy take it personally too. */
    private void resent(UUID who) {
        grudges.add(who);
        for(var mate:fleet.ships()) if(mate!=this && (mate.ship.getUniqueId().equals(leader) || ship.getUniqueId().equals(mate.leader)
                || leader!=null && leader.equals(mate.leader))) mate.grudges.add(who);
    }
    void remember(UUID foe) { grudges.add(foe); }
    /** Something bit one of the crew at close quarters. The nearest armed hands answer. */
    void defend(LivingEntity foe) {
        if(resting() || foe.level()!=level || foe instanceof Player p && (p.isCreative() || p.isSpectator())) return;
        int calls=3;
        for(var s:List.copyOf(sailors)) {
            if(s.mob==null || s.mob==foe || s.visiting() || s.post instanceof Station.Wheel || s.mob.distanceToSqr(foe)>144) continue;
            if(s.role!=Role.MARINE && s.mob.distanceToSqr(foe)>16) continue;
            s.unleash(foe,90);
            if(--calls==0) return;
        }
    }
    boolean grudge(UUID who) { return grudges.contains(who); }
    void forgive() { grudges.clear(); }

    void shout(String order) {
        long now=level.getGameTime();
        if(!CrewConfig.shouts.get() || def!=null && !def.behavior().shouts() || now<quiet && !order.equals("struck") && !order.equals("abandon")) return;
        quiet=now+90;
        say(Component.translatable("message.sableseas.crew.order."+order));
    }
    @Override public void say(Component words) {
        var captain=sailors.stream().filter(s->s.role==Role.CAPTAIN && s.mob!=null).findFirst();
        Component who=captain.<Component>map(s->s.mob.getDisplayName()).orElse(name());
        tell(Component.translatable("message.sableseas.crew.shout",who,words),110);
    }
    private void tell(Component text,double far) {
        for(var player:level.players()) if(player.distanceToSqr(position)<far*far) player.displayClientMessage(text,true);
    }

    // ------------------------------------------------------------ API
    @Override public void course(double heading,double throttle,boolean careful) { pilot.order(heading,throttle,careful); }
    @Override public void sailTo(Vec3 destination,double throttle) { pilot.sailTo(destination,throttle); }
    @Override public boolean hire(Mob mob,Role role) {
        if(!active() || mob.level()!=level || !mob.isAlive() || mob.getPersistentData().contains(Sailor.TAG)) return false;
        var p=ship.logicalPose().transformPositionInverse(new Vector3d(mob.getX(),mob.getY(),mob.getZ()));
        var cell=deck.settle(new Vec3(p.x,p.y,p.z));
        if(cell==null) return false;
        var sailor=new Sailor(this,mob,role,deck.point(cell));
        sailor.hired=true;
        enlist(sailor);
        return true;
    }
    void enlist(Sailor sailor) {
        sailors.add(sailor);
        sailor.muster();
        strength=Math.max(strength,sailors.size());
    }
    private Sailor sailor(Mob mob) {
        for(var s:sailors) if(s.mob==mob) return s;
        return null;
    }
    Sailor sailor(Entity entity) { return entity instanceof Mob mob?sailor(mob):null; }
    @Override public boolean assign(Mob mob,CrewStation station) {
        var s=sailor(mob);
        if(s==null) return false;
        if(station==null) { s.pinned=s.lent=false; return true; }
        // Asking a ship for its stations before it had a crew gives objects of an older scan.
        var own=stations.stream().filter(x->x==station || x.pos.equals(station.pos()) && x.kind()==station.kind()).findFirst().orElse(null);
        if(own==null) return false;
        s.pinned=true;
        own.take(s);
        return true;
    }
    @Override public void release(Mob mob) {
        var s=sailor(mob);
        if(s==null) return;
        s.discharge();
        sailors.remove(s);
    }
    @Override public double alongside(ServerSubLevel other,double gap) {
        if(side==null || side.other!=other) side=new Gangway(this,other);
        side.approach(gap);
        return side.gap();
    }
    @Override public boolean cross(Mob mob,ServerSubLevel to) {
        var s=sailor(mob);
        if(s==null) return false;
        if(s.floor()==to && !s.flying()) return true;
        var way=to==ship?s.floor():to;
        if(side==null || side.other!=way) side=new Gangway(this,way);
        s.lent=true;
        return to==ship?side.back(s):side.over(s);
    }
    @Override public boolean walk(Mob mob,BlockPos pos) {
        var s=sailor(mob);
        if(s==null || s.flying() || s.free()) return false;
        var cell=s.deck().settle(Vec3.atBottomCenterOf(pos));
        if(cell==null) return false;
        if(s.floor()==ship) s.leave();
        s.lent=true;
        s.go(s.deck().point(cell));
        return s.at(s.deck().point(cell));
    }
    @Override public Optional<Entity> target() { return Optional.ofNullable(quarry).map(q->q.body!=null?q.body:null); }
    @Override public void target(LivingEntity target) {
        if(target==null) { quarry=null; return; }
        var under=Sable.HELPER.getTrackingOrVehicleSubLevel(target);
        quarry=new Quarry(this,under instanceof ServerSubLevel s && s!=ship?s:null,target);
    }
    @Override public void disband() { finish(CrewedShipEvent.Defeated.Cause.DISBANDED); }
    void changed(Station station) { NeoForge.EVENT_BUS.post(new CrewedShipEvent.StationChanged(this,station)); }

    // ------------------------------------------------------------ travelling
    CompoundTag save() {
        var tag=new CompoundTag();
        if(id!=null) tag.putString("Ship",id.toString());
        tag.putString("Faction",faction);
        tag.putString("Mood",mood.name());
        tag.putInt("Bow",bow.get2DDataValue());
        if(corner!=null) tag.putLong("Corner",corner.asLong());
        if(brainId!=null) tag.putString("Brain",brainId.toString());
        tag.putInt("Strength",strength);
        tag.putDouble("HomeX",home.x);
        tag.putDouble("HomeZ",home.z);
        if(leader!=null) { tag.putUUID("Leader",leader); tag.putInt("Berth",berth); }
        var ways=new CompoundTag();
        habits.forEach((name,h)->{ var kept=h.save(); if(!kept.isEmpty()) ways.put(name.toString(),kept); });
        if(!ways.isEmpty()) tag.put("Habits",ways);
        house.save(tag);
        var crew=new ListTag();
        for(var s:sailors) crew.add(s.save());
        tag.put("Crew",crew);
        return tag;
    }
    void restore(CompoundTag tag) {
        strength=tag.getInt("Strength");
        house.load(tag);
        if(anchored()) pilot.rest();
        home=new Vec3(tag.getDouble("HomeX"),position.y,tag.getDouble("HomeZ"));
        try { mood=Mood.valueOf(tag.getString("Mood")); } catch(IllegalArgumentException old) { mood=Mood.PATROL; }
        if(mood==Mood.CHASE || mood==Mood.ENGAGE) mood=Mood.PATROL;
        if(tag.hasUUID("Leader")) { leader=tag.getUUID("Leader"); berth=tag.getInt("Berth"); }
        habits.forEach((name,h)->{ if(tag.getCompound("Habits").contains(name.toString())) h.load(tag.getCompound("Habits").getCompound(name.toString())); });
        for(var each:tag.getList("Crew",Tag.TAG_COMPOUND)) {
            var data=(CompoundTag)each;
            if(!data.contains("Mob")) continue;
            var local=new Vec3(data.getDouble("X")+anchor.getX(),data.getDouble("Y")+anchor.getY(),data.getDouble("Z")+anchor.getZ());
            var at=ship.logicalPose().transformPosition(new Vector3d(local.x,local.y,local.z));
            var entity=EntityType.loadEntityRecursive(data.getCompound("Mob"),level,e->{ e.moveTo(at.x,at.y,at.z); return e; });
            if(!(entity instanceof Mob mob)) continue;
            Role role;
            try { role=Role.valueOf(data.getString("Role")); } catch(IllegalArgumentException old) { role=Role.SAILOR; }
            var sailor=new Sailor(this,mob,role,local);
            sailor.facing=data.getFloat("Facing");
            sailor.hired=data.getBoolean("Hired");
            for(var loot:data.getList("Bag",Tag.TAG_COMPOUND)) net.minecraft.world.item.ItemStack.parse(level.registryAccess(),loot).ifPresent(sailor.bag::add);
            enlist(sailor);
            if(mood==Mood.STRUCK) sailor.show(Act.YIELD,BlockPos.ZERO);
            level.addFreshEntity(mob);
        }
    }
}
