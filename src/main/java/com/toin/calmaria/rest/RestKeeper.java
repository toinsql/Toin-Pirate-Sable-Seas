package com.toin.calmaria.rest;

import com.toin.calmaria.*;
import com.toin.calmaria.api.*;
import com.toin.calmaria.sea.Sea;
import com.toin.calmaria.water.*;
import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.api.physics.*;
import dev.ryanhcode.sable.api.physics.constraint.*;
import dev.ryanhcode.sable.api.sublevel.*;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.*;
import java.lang.Math;
import java.util.*;
import dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyHelper;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.*;

/**
 * Decides which ships of one world may leave the physics engine. A resting ship keeps its body in the engine, pinned where
 * it is and asleep, so that whatever runs into it still meets it. All that asks Sable for the ship's place or speed gets the
 * answer of its raft, and anything that would really move the ship wakes it first.
 */
public final class RestKeeper {
    private static final Map<ServerLevel,RestKeeper> ALL=new IdentityHashMap<>();
    /** Sum of small pushes in one second that a resting ship may swallow, in blocks per second, and the largest single one. */
    private static final double NUDGE=.15,NUDGES=1.2;

    /** What is known about one ship. */
    private static final class Berth {
        final ServerSubLevel ship;
        final Watch watch=new Watch();
        ShipRest rest=ShipRest.AWAKE;
        Raft raft;
        GenericConstraintHandle pin;
        long awakeUntil,since,pushedAt,rousedAt=Long.MIN_VALUE/2;
        /** How often in a row her sleep was cut short. She stays up longer each time. */
        int restless;
        double pushed;
        String why="acabou de aparecer";
        /** Where she was during the last seconds, to tell way from the to and fro of the waves. */
        private final double[] trailX=new double[8],trailZ=new double[8];
        private int trail;
        double way,wayX,wayZ;
        void pace() {
            var p=ship.logicalPose().position();
            int at=trail%8;
            wayX=trail<8?ship.latestLinearVelocity.x:(p.x-trailX[at])/4; wayZ=trail<8?ship.latestLinearVelocity.z:(p.z-trailZ[at])/4;
            way=Math.hypot(wayX,wayZ);
            trailX[at]=p.x; trailZ[at]=p.z; trail++;
        }
        Berth(ServerSubLevel ship) { this.ship=ship; }
    }
    private final ServerLevel level;
    private final Map<ServerSubLevel,Berth> berths=new IdentityHashMap<>();
    /** Bodies that a joint holds together: ropes are not among them. */
    private final List<Joint> joints=new ArrayList<>();
    private record Joint(ServerSubLevel a,ServerSubLevel b,PhysicsConstraintHandle handle) {}
    /** Ships that woke a moment ago. */
    private final List<Ease> waking=new ArrayList<>();
    /** The ship that is being struck right now. A blow shows at once. */
    private ServerSubLevel struck;
    private int resting;
    private boolean own;
    private static boolean foreign;
    private final double[] sea=new double[3];

    private RestKeeper(ServerLevel level) { this.level=level; }
    public static RestKeeper of(ServerLevel level) { return ALL.computeIfAbsent(level,RestKeeper::new); }
    public static void forget(ServerLevel level) { var k=ALL.remove(level); if(k!=null) sleepers-=k.resting; }
    private static Berth berth(ServerSubLevel ship) { var k=ALL.get(ship.getLevel()); return k==null?null:k.berths.get(ship); }

    // ------------------------------------------------------------ asked by the mixins
    private static int sleepers;
    /** Cheap enough to be asked everywhere: nobody rests in any world most of the time. */
    public static boolean asleep(ServerSubLevel ship) { if(sleepers==0) return false; var b=berth(ship); return b!=null && b.raft!=null; }
    private static Raft raft(PhysicsPipelineBody body) { if(sleepers==0 || !(body instanceof ServerSubLevel ship)) return null; var b=berth(ship); return b==null?null:b.raft; }
    public static Pose3d pose(ServerSubLevel ship) { var r=raft(ship); return r==null?null:r.pose; }
    public static Vector3dc speed(PhysicsPipelineBody body) { var r=raft(body); return r==null || inside(body)?null:r.speed; }
    public static Vector3dc spin(PhysicsPipelineBody body) { var r=raft(body); return r==null || inside(body)?null:r.spin; }
    /** While the keeper itself talks to the engine. */
    private static boolean inside(PhysicsPipelineBody body) { var k=ALL.get(((ServerSubLevel)body).getLevel()); return k!=null && k.own; }
    /** Somebody pushes a resting ship. True when the push is too small to matter and may be dropped. */
    public static boolean swallows(PhysicsPipelineBody body,double kick) {
        if(raft(body)==null) {
            // Struck in the moment she wakes: that is no hop to smooth out.
            if(kick>=.8 && body instanceof ServerSubLevel ship) { var k=ALL.get(ship.getLevel()); if(k!=null && !k.own && !k.waking.isEmpty()) k.waking.removeIf(e->e.ship==ship); }
            return false;
        }
        if(inside(body)) return false;
        var b=berth((ServerSubLevel)body);
        long now=b.ship.getLevel().getGameTime();
        b.pushed=b.pushed*Math.pow(.9,Math.max(0,now-b.pushedAt))+kick;
        b.pushedAt=now;
        // Her own anchor tugs at her in every swell. That is no reason to get up.
        double loose=Ropes.any(b.ship)?2.5:1;
        if(kick<NUDGE*loose && b.pushed<NUDGES*loose) return true;
        var k=ALL.get(b.ship.getLevel());
        if(kick>=.5) k.struck=b.ship;
        wake(b.ship,"empurrão de "+Math.round(kick*100)/100.+" m/s");
        k.struck=null;
        return false;
    }
    public static void disturb(PhysicsPipelineBody body,String why) { if(raft(body)!=null && !inside(body)) wake((ServerSubLevel)body,why); }
    public static void joined(ServerLevel level,PhysicsPipelineBody a,PhysicsPipelineBody b,PhysicsConstraintHandle handle) {
        var k=of(level);
        if(k.own || handle==null) return;
        k.joints.add(new Joint(a instanceof ServerSubLevel s?s:null,b instanceof ServerSubLevel s?s:null,handle));
    }
    public static void gone(ServerSubLevel ship) {
        var k=ALL.get(ship.getLevel());
        if(k==null) return;
        var b=k.berths.remove(ship);
        if(b!=null && b.raft!=null) { k.resting--; sleepers--; }
        k.waking.removeIf(e->e.ship==ship);
        k.joints.removeIf(j->j.a==ship || j.b==ship);
    }

    private static boolean soft;
    /** A block of the world or of a ship is about to change. True when nothing at rest has to know. */
    public static boolean changed(ServerLevel level,SectionPos section,int x,int y,int z,BlockState before,BlockState after) {
        if(sleepers==0) return false;
        var at=new BlockPos(section.minBlockX()+x,section.minBlockY()+y,section.minBlockZ()+z);
        if(dev.ryanhcode.sable.Sable.HELPER.getContaining(level,section) instanceof ServerSubLevel ship) {
            if(asleep(ship) && (PhysicsBlockPropertyHelper.getMass(level,at,before)!=PhysicsBlockPropertyHelper.getMass(level,at,after)
                    || !before.getCollisionShape(level,at).equals(after.getCollisionShape(level,at)))) wake(ship,"bloco mudou a bordo");
            return false;
        }
        // Flowing water and growing weed touch hulls all the time. Water that goes away, or a new wall, is another matter.
        return soft=!before.liquid() && before.getCollisionShape(level,at).isEmpty() && after.getCollisionShape(level,at).isEmpty();
    }
    public static void settled() { soft=false; }
    /** Sable wakes the bodies around a change. True when this one may sleep on. */
    public static boolean sleepsOn(PhysicsPipelineBody body) {
        if(raft(body)==null || inside(body)) return false;
        if(soft) return true;
        wake((ServerSubLevel)body,"bloco mudou perto");
        return false;
    }

    // ------------------------------------------------------------ asked by other mods
    public static ShipRest rest(ServerSubLevel ship) { var b=berth(ship); return b==null?ShipRest.AWAKE:b.rest; }
    public static String why(ServerSubLevel ship) { var b=berth(ship); return b==null?"":b.why; }
    public static void wake(ServerSubLevel ship,String reason) { var k=ALL.get(ship.getLevel()); if(k!=null) for(var s:k.party(ship)) k.rouse(s,reason); }
    public static void keepAwake(ServerSubLevel ship,int ticks) {
        var k=of(ship.getLevel());
        wake(ship,"pedido de outro mod");
        for(var s:k.party(ship)) { var b=k.berths.computeIfAbsent(s,Berth::new); b.awakeUntil=Math.max(b.awakeUntil,k.level.getGameTime()+ticks); b.why="pedido de outro mod"; }
    }
    /** Everything that moves together with this ship: joints, winches, towed hulls. */
    private Set<ServerSubLevel> party(ServerSubLevel ship) {
        var all=Collections.<ServerSubLevel>newSetFromMap(new IdentityHashMap<>());
        var next=new ArrayDeque<ServerSubLevel>();
        next.add(ship);
        while(!next.isEmpty()) {
            var s=next.poll();
            if(s.isRemoved() || !all.add(s)) continue;
            for(var o:SubLevelHelper.getConnectedChain(s)) if(o instanceof ServerSubLevel other && !all.contains(other)) next.add(other);
            for(var j:joints) { if(j.a==s && j.b!=null) next.add(j.b); if(j.b==s && j.a!=null) next.add(j.a); }
            for(var o:Ropes.tied(s)) next.add(o);
            for(var o:Sea.get().tied(s)) next.add(o);
        }
        return all;
    }

    // ------------------------------------------------------------ once per tick, before Sable's physics
    public void tick(ServerSubLevelContainer container,PhysicsPipeline pipeline) {
        if(!(pipeline instanceof SeaPipeline)) {
            // World Engine and the like bring an engine of their own. Nobody there would know that a ship rests.
            if(!foreign) { foreign=true; CalmariaMod.LOG.info("Outro mod trocou o motor de física do Sable ({}). Navio parado não dorme e a água fica com ele; o resto do Calmaria segue valendo.",pipeline.getClass().getSimpleName()); }
            return;
        }
        if(!Settings.rest()) { if(resting>0) for(var b:List.copyOf(berths.values())) rouse(b,"desligado"); return; }
        long now=level.getGameTime();
        if(now%40==0) joints.removeIf(j->j.a!=null && j.a.isRemoved() || j.b!=null && j.b.isRemoved() || !j.handle.isValid());
        var ships=container.getAllSubLevels();
        try {
            if(resting>0) watchOver(ships,now);
            for(var ship:List.copyOf(ships)) {
                if(ship.isRemoved()) continue;
                var b=berths.computeIfAbsent(ship,s->{ var fresh=new Berth(s); fresh.awakeUntil=now+100; return fresh; });
                if(b.raft!=null) continue;
                long turn=now+ship.getRuntimeId();
                if(turn%10==0) b.pace();
                if(turn%Watch.STEP==0) observe(b,now);
                if(turn%20==0) consider(b,pipeline,now);
            }
        } catch(LinkageError e) { Sea.broken(e); for(var b:List.copyOf(berths.values())) rouse(b,"Sable Seas diferente"); }
    }
    /** Looks after the ships at rest: moves them with the swell and wakes them in time. */
    private void watchOver(List<ServerSubLevel> ships,long now) {
        double near=Settings.wakeDistance(),view=Settings.swayDistance();
        for(var b:List.copyOf(berths.values())) {
            if(b.raft==null) continue;
            var ship=b.ship;
            if(ship.isRemoved()) continue;
            if(Tide.near(level,ship,near)) { wake(ship,"jogador perto"); continue; }
            if(b.raft.strained()) { wake(ship,"onda alta"); continue; }
            long turn=now+ship.getRuntimeId();
            if(turn%10==0) {
                var busy=Sea.get().busy(level,ship);
                if(busy!=null) { wake(ship,busy); continue; }
                // Nobody sees what a wave does to a ship far out, so she sleeps through it.
                var rough=b.rest==ShipRest.AFLOAT?Sea.get().rough(level,ship.boundingBox()):null;
                if(rough!=null) { wake(ship,rough); continue; }
            }
        }
        for(var mover:ships) {
            if(mover.isRemoved() || asleep(mover)) continue;
            var by=berths.get(mover);
            // Ships that bob side by side do not wake each other. One that comes alongside does.
            if(by==null || by.way<.5 && mover.latestLinearVelocity.lengthSquared()<9) continue;
            var m=mover.boundingBox();
            double ahead=3+Math.max(by.way,mover.latestLinearVelocity.length()-2)*2;
            boolean fast=mover.latestLinearVelocity.lengthSquared()>=9;
            double vx=fast?mover.latestLinearVelocity.x:by.wayX,vz=fast?mover.latestLinearVelocity.z:by.wayZ;
            for(var b:berths.values()) {
                if(b.raft==null) continue;
                var s=b.ship.boundingBox();
                // Only what comes towards her matters.
                double tx=s.minX()+s.maxX()-m.minX()-m.maxX(),tz=s.minZ()+s.maxZ()-m.minZ()-m.maxZ();
                if(vx*tx+vz*tz<.3*Math.hypot(vx,vz)*Math.hypot(tx,tz)) continue;
                if(m.maxX()+ahead<s.minX() || m.minX()-ahead>s.maxX() || m.maxZ()+ahead<s.minZ() || m.minZ()-ahead>s.maxZ() || m.maxY()+ahead<s.minY() || m.minY()-ahead>s.maxY()) continue;
                wake(b.ship,"outro navio chegando");
                break;
            }
        }
        // Moved last. A ship that wakes this tick is carried on by the engine, and two steps in one tick would show as a jolt.
        for(var b:berths.values()) {
            if(b.raft==null || b.ship.isRemoved()) continue;
            boolean seen=b.raft.lifts() && Tide.near(level,b.ship,view);
            b.rest=seen?ShipRest.AFLOAT:ShipRest.STILL;
            if(seen) b.raft.swing(level); else b.raft.hold();
            follow(b,now+b.ship.getRuntimeId());
        }
    }
    /** Keeps the body in the engine where everybody sees the ship, so that ropes and other hulls meet her there. */
    private void follow(Berth b,long turn) {
        if(!b.raft.stirs() || b.pin==null || !b.pin.isValid()) return;
        if(turn%10!=0 && !Ropes.any(b.ship)) return;
        var pose=b.raft.pose;
        own=true;
        try {
            b.pin.setFrame1(pose.position(),pose.orientation());
            SubLevelContainer.getContainer(level).physicsSystem().getPipeline().teleport(b.ship,pose.position(),pose.orientation());
        } finally { own=false; }
    }
    private void observe(Berth b,long now) {
        var ship=b.ship;
        // Ships that race along or that somebody walks on are far from any rest. Their seconds do not count.
        if(now<b.awakeUntil-Settings.calmTicks() || ship.getMassTracker()==null || ship.getMassTracker().getCenterOfMass()==null
                || Math.hypot(ship.latestLinearVelocity.x,ship.latestLinearVelocity.z)>3 || Tide.near(level,ship,Settings.restDistance())) {
            if(b.watch.ticks()==0) return; b.watch.clear(); return; }
        b.watch.look(level,ship,sea);
    }
    /** Whether this ship, seen by itself, could rest now. Writes down why not. */
    private boolean calm(Berth b,long now) {
        var ship=b.ship;
        if(now<b.awakeUntil) return b.why.isEmpty()?no(b,"acordou agora"):false;
        if(ship.getMassTracker()==null || ship.getMassTracker().getCenterOfMass()==null) return no(b,"sem massa");
        if(Tide.near(level,ship,Settings.restDistance())) return no(b,"jogador perto");
        boolean alone=Settings.driftDistance()>0 && !Tide.near(level,ship,Settings.driftDistance());
        int want=alone?60:Settings.calmTicks();
        if(b.watch.ticks()<want) return no(b,"em movimento");
        b.watch.sum(want);
        double wander=b.watch.wander/(want/20.);
        if(alone?wander>1.5:b.watch.wander>Settings.wander() || b.watch.yaw>.5) return no(b,"em movimento");
        if(Math.abs(b.watch.sink)>.6) return no(b,"subindo ou descendo");
        var busy=Sea.get().busy(level,ship);
        if(busy!=null) return no(b,busy);
        var rough=Tide.near(level,ship,Settings.swayDistance())?Sea.get().rough(level,ship.boundingBox()):null;
        return rough==null || no(b,rough);
    }
    private static boolean no(Berth b,String why) { b.why=why; return false; }
    private void consider(Berth b,PhysicsPipeline pipeline,long now) {
        if(!calm(b,now)) return;
        var party=party(b.ship);
        for(var s:party) {
            if(s==b.ship) continue;
            var o=berths.computeIfAbsent(s,Berth::new);
            if(o.raft==null && !calm(o,now)) { b.why="preso a outro que está acordado"; return; }
        }
        for(var s:party) if(NeoForge.EVENT_BUS.post(new ShipRestEvent.MayRest(s)).isCanceled()) { for(var o:party) { var x=berths.get(o); x.awakeUntil=now+60; x.why="outro mod não deixou"; } return; }
        for(var s:party) { var o=berths.get(s); if(o.raft==null) settle(o,pipeline,party.size()>1 && jointed(s),now); }
    }
    private boolean jointed(ServerSubLevel ship) { for(var j:joints) if(j.a==ship || j.b==ship) return true; return false; }

    /** Takes a ship out of the engine. */
    private void settle(Berth b,PhysicsPipeline pipeline,boolean stiff,long now) {
        var ship=b.ship;
        var v=pipeline.getLinearVelocity(ship,new Vector3d());
        var w=pipeline.getAngularVelocity(ship,new Vector3d());
        var pose=ship.logicalPose();
        own=true;
        try {
            // Zero speed first, or the pin would have to stop her.
            pipeline.addLinearAndAngularVelocity(ship,v.negate(new Vector3d()),w.negate(new Vector3d()));
            b.pin=pipeline.addConstraint(null,ship,new GenericConstraintConfiguration(new Vector3d(pose.position()),new Vector3d(pose.rotationPoint()),new Quaterniond(pose.orientation()),new Quaterniond(),EnumSet.allOf(ConstraintJointAxis.class)));
        } finally { own=false; }
        if(b.pin==null) { b.awakeUntil=now+200; b.why="não coube no motor"; return; }
        b.raft=new Raft(ship,b.watch,v,w);
        // Bodies on a joint would each find their own way in the swell.
        if(stiff) b.raft.freeze();
        // The engine moves nobody who rests, so this tick is hers already.
        boolean seen=b.raft.lifts() && Tide.near(level,ship,Settings.swayDistance());
        b.rest=seen?ShipRest.AFLOAT:ShipRest.STILL;
        if(seen) b.raft.swing(level); else b.raft.hold();
        b.why="dormindo";
        b.since=now;
        b.pushed=0;
        resting++; sleepers++;
        NeoForge.EVENT_BUS.post(new ShipRestEvent.Resting(ship));
    }
    private void rouse(ServerSubLevel ship,String why) { var b=berths.get(ship); if(b!=null) rouse(b,why); }
    /** Puts a ship back into the engine, where and as fast as everybody saw her last. */
    private void rouse(Berth b,String why) {
        if(b.raft==null) return;
        var ship=b.ship;
        var raft=b.raft;
        long now=level.getGameTime();
        NeoForge.EVENT_BUS.post(new ShipRestEvent.Waking(ship,why));
        if(b.raft==null) return;
        b.raft=null;
        resting--; sleepers--;
        b.rest=ShipRest.AWAKE;
        b.why=why;
        b.restless=now-b.since<600 && now-b.rousedAt<2400?Math.min(5,b.restless+1):0;
        b.rousedAt=now;
        b.awakeUntil=now+Settings.awakeTicks()*(1L+b.restless);
        b.watch.clear();
        if(ship.isRemoved()) return;
        var pipeline=SubLevelContainer.getContainer(level).physicsSystem().getPipeline();
        own=true;
        try {
            if(b.pin!=null && b.pin.isValid()) b.pin.remove();
            b.pin=null;
            pipeline.teleport(ship,raft.pose.position(),raft.pose.orientation());
            pipeline.addLinearAndAngularVelocity(ship,raft.speed.sub(pipeline.getLinearVelocity(ship,new Vector3d()),new Vector3d()),raft.spin.sub(pipeline.getAngularVelocity(ship,new Vector3d()),new Vector3d()));
            pipeline.wakeUp(ship);
        } finally { own=false; }
        waking.removeIf(e->e.ship==ship);
        if(ship!=struck) waking.add(new Ease(ship,raft.speed,raft.spin,now+Ease.TICKS));
    }
    /** Around every step of the engine. */
    public static void before(ServerLevel level,PhysicsPipeline engine) {
        var k=ALL.get(level);
        if(k==null || k.waking.isEmpty()) return;
        long now=level.getGameTime();
        k.waking.removeIf(e->e.until<now || e.ship.isRemoved() || asleep(e.ship) || e.ship instanceof Body b && b.calmaria$out());
        for(var e:k.waking) e.before(engine);
    }
    public static void after(ServerLevel level,PhysicsPipeline engine,double step) {
        var k=ALL.get(level);
        if(k==null || k.waking.isEmpty()) return;
        k.own=true;
        try { for(var e:k.waking) e.after(engine,step); } finally { k.own=false; }
    }
    public int resting() { return resting; }
    public List<String> report() {
        var out=new ArrayList<String>();
        for(var b:berths.values()) if(!b.ship.isRemoved()) out.add((b.ship.getName()==null?"navio "+b.ship.getRuntimeId():b.ship.getName())+": "+switch(b.rest) { case AWAKE->"acordado"; case AFLOAT->"dormindo, na onda"; case STILL->"dormindo, parado"; }+(b.rest==ShipRest.AWAKE?" ("+b.why+")":""));
        return out;
    }
}
