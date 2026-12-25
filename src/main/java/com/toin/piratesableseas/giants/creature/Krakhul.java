package com.toin.piratesableseas.giants.creature;

import static com.toin.piratesableseas.giants.anim.KrakenAnim.*;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.anim.KrakenAnim;
import com.toin.piratesableseas.giants.body.Body;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.Holder;
import net.minecraft.server.level.*;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.*;

/**
 * Krakhul. Eight arms, each with a life of its own; the head stays below until the arms are too few or a ship is worth a
 * hug, and only then the eyes and the beak are in reach. It can't resist music.
 */
public final class Krakhul extends Giant {
    private static final float ARM=46;
    private final float[] hurt=new float[ARMS];
    @Override protected float[] wear() { return hurt.clone(); }
    @Override protected void wear(float[] kept) { System.arraycopy(kept,0,hurt,0,kept.length); }
    private int round,music,danced;
    private LivingEntity held;
    public Krakhul(EntityType<? extends Giant> type,Level level,Kind kind) {
        super(type,level,kind,new KrakenAnim());
        width=16; cruise=30; draft=20; turnMost=1.6f; thrust=.03; climb=.5;
    }
    @Override protected double weight() { return 26000; }
    @Override protected double ram() { return .25; }
    @Override protected BossEvent.BossBarColor colour() { return BossEvent.BossBarColor.RED; }
    @Override public int blood() { return 0x24406a; }
    @Override protected float deadRoll() { return 10; }
    @Override protected double deadDepth() { return 9; }
    @Override protected float soft(Body.Hunk h,DamageSource by,float amount) {
        if(h.weak()) return act()==RECOIL || act()==EMBRACE?2.4f:1.6f;
        if(h.part.startsWith("arm")) return flag(armOf(h))?.15f:.6f;
        if(h.part.startsWith("beak")) return .6f;
        return act()==RECOIL?1.3f:.8f;
    }
    private static int armOf(Body.Hunk h) { return h.part.charAt(3)-'0'; }
    private int lost() { int n=0; for(int i=0;i<ARMS;i++) if(flag(i)) n++; return n; }
    @Override protected void hurtAt(Body.Hunk h,Vec3 at,DamageSource by,float took) {
        if(!h.part.startsWith("arm") || took<=0) return;
        int i=armOf(h);
        if(flag(i) || (hurt[i]+=took)<ARM*.6) return;
        var level=(ServerLevel)level();
        flag(i,true);
        if(held!=null && chosen(m.flags)==i) free();
        Fx.send(level,Fx.Kind.BLOOD,at,new Vec3(0,1,0),3.4,blood(),50);
        Fx.send(level,Fx.Kind.SHAKE,at,.8);
        GiantSounds.play(level,at,GiantSounds.TEAR,5,.7f);
        GiantSounds.play(level,position(),GiantSounds.SCREECH,7,.6f);
        loot(level,"arm",at,by.getEntity());
        if(act()==SLAM || act()==GRAB) act(RISE);
    }
    /** Sits below, faces the goal, and only drifts. */
    private void sit(Vec3 goal,double far,double deep,double sea) {
        double gap=flat(goal);
        wantYaw=(float)headingTo(goal);
        wantSpeed=gap>far+5?Math.min(.5,.06+(gap-far)*.02):0;
        if(gap<far-7) { wantSpeed=.12; wantYaw+=180; }
        wantY=sea-deep;
    }
    private void pick(Vec3 to) {
        // The arm on that side, unless it is out.
        double best=9;
        int arm=0;
        double w=Math.atan2(to.x-getX(),to.z-getZ())+Math.toRadians(m.yaw);
        for(int i=0;i<ARMS;i++) {
            if(flag(i)) continue;
            double d=Math.abs(Math.IEEEremainder(angle(i)-w,Math.PI*2))+dice.nextDouble()*.7;
            if(d<best) { best=d; arm=i; }
        }
        for(int b=0;b<3;b++) flag(8+b,(arm>>b&1)!=0);
    }
    private Vec3 tip() {
        int arm=chosen(m.flags);
        Vec3 far=position();
        for(int i=0;i<body.hunks.length;i++) if(body.hunks[i].part.startsWith("arm"+arm) && solid.reach(i)>0) { var p=solid.middle(i); far=new Vec3(p[0],p[1],p[2]); }
        return far;
    }

    @Override protected void think() {
        var level=(ServerLevel)level();
        var foe=prey(90);
        double sea=sea();
        int t=t();
        wait--;
        if(music>0) music--;
        if(foe==null) { free(); if(act()!=LURK) act(LURK); roam(.14); wantY=sea-24; return; }
        var ship=ship(foe);
        Vec3 goal=ship!=null?Ships.centre(ship):foe.position();
        double size=ship==null?0:Ships.half(ship)*.6;
        double far=20+size;
        int lost=lost();
        boolean open=lost>=5;
        double deep=open?11:22;
        if(act()!=LURK && act()!=DANCE && music>60 && danced<level.getGameTime()) { free(); act(DANCE); return; }
        switch(act()) {
            case LURK -> {
                aim(foe.position());
                sit(goal,far,26,sea);
                if(t%50==20 && flat(goal)<far+30) { bubbles(level,goal,sea); GiantSounds.play(level,position(),GiantSounds.GROWL,6,.4f); }
                if(wait<=0 && flat(goal)<far+8) {
                    act(RISE);
                    GiantSounds.play(level,position(),GiantSounds.ROAR,8,.5f);
                    Fx.send(level,Fx.Kind.SHAKE,position(),1);
                    for(int i=0;i<ARMS;i++) if(!flag(i)) { double a=angle(i)-Math.toRadians(m.yaw); Fx.send(level,Fx.Kind.SPLASH,new Vec3(getX()+Math.sin(a)*15,sea,getZ()+Math.cos(a)*15),Vec3.ZERO,5,0xffffff,34); }
                }
            }
            case RISE -> {
                aim(foe.position());
                sit(goal,far,deep,sea);
                if(t<(lost>3?26:44)) return;
                int n=round++;
                if(open) {
                    // Too few arms to hide behind: it comes up to bite.
                    if(ship!=null && n%2==0) embrace(level,ship); else act(INK);
                } else if(ship!=null && n%5==4) embrace(level,ship);
                else if(n%7==6) act(INK);
                else { pick(foe.position()); aim(foe.position()); mark(foe.position()); act(n%3==1 && foe.getVehicle()==null?GRAB:SLAM); }
            }
            case SLAM -> {
                sit(goal,far,deep,sea);
                if(t<20) aim(foe.position());
                if(t==16) GiantSounds.play(level,foe.position(),GiantSounds.WIND,4,1.5f);
                if(t>=SLAM_HIT-3 && t<=SLAM_HIT+2) blow("arm"+chosen(m.flags),1.3,15,1.7);
                if(t==SLAM_HIT) {
                    var at=aim();
                    GiantSounds.play(level,at,GiantSounds.CRASH,7,.8f);
                    Fx.send(level,Fx.Kind.SHAKE,at,1.1);
                    if(at.y<sea+4) { Fx.send(level,Fx.Kind.SPLASH,new Vec3(at.x,sea,at.z),Vec3.ZERO,9,0xffffff,38); Fx.send(level,Fx.Kind.RING,new Vec3(at.x,sea,at.z),Vec3.ZERO,24,0xffffff,50); }
                    wash(at,10);
                    burst(at,5,9,1.4);
                    for(var s:Ships.near(level,new AABB(at,at).inflate(5))) if(Ships.smash(level,s,at,2.8,24,this)>0) {
                        Ships.push(s,at,new Vec3(0,-3.2,0));
                        Fx.send(level,Fx.Kind.DEBRIS,at,new Vec3(0,1,0),2.4,0x9a7650,34);
                    }
                }
                if(t>66) turn();
            }
            case GRAB -> {
                sit(goal,far,deep,sea);
                if(t<24) mark(foe.position());
                if(t==10) GiantSounds.play(level,foe.position(),GiantSounds.HISS,4,.7f);
                if(t==27) {
                    var tip=tip();
                    if(foe.position().distanceTo(tip)<7.5 && fair(foe)) {
                        held=foe;
                        foe.stopRiding();
                        GiantSounds.play(level,tip,GiantSounds.SQUISH,4,.6f);
                    } else { act(RISE); return; }
                }
                if(held!=null) {
                    if(!held.isAlive() || held.level()!=level) { held=null; act(RISE); return; }
                    var tip=tip();
                    var to=tip.subtract(held.getBoundingBox().getCenter());
                    if(to.length()>14) { free(); act(RISE); return; }
                    held.setDeltaMovement(to.scale(.45));
                    held.hurtMarked=true;
                    held.resetFallDistance();
                    if(t%20==0) { held.hurt(wrath(),force(3.5)); GiantSounds.play(level,tip,GiantSounds.CRACK,1.4f,.6f); }
                    if(t>104) {
                        var out=held.position().subtract(position()).multiply(1,0,1).normalize();
                        fling(held,out.add(0,.7,0),2.6);
                        GiantSounds.play(level,tip,GiantSounds.WIND,4,1);
                        held=null;
                        turn();
                    }
                } else if(t>40) turn();
            }
            case EMBRACE -> {
                if(ship==null) { turn(); return; }
                mark(goal);
                aim(goal);
                double gap=flat(goal);
                sit(goal,15+size*.8,7,sea);
                if(t==30) { GiantSounds.play(level,goal,GiantSounds.CRACK,5,.5f); Fx.send(level,Fx.Kind.SHAKE,goal,1.2); }
                if(t>30 && gap<far+24) {
                    // Pulls the ship in and leans on it.
                    var way=position().subtract(goal).multiply(1,0,1).normalize();
                    if(t%4==0) Ships.push(ship,goal.add(way.scale(size)).add(0,1,0),way.scale(gap>17+size*.8?.38:.05).add(0,-.16,0));
                    if(t%36==0) {
                        double a=dice.nextDouble()*Math.PI*2;
                        var at=goal.add(Math.cos(a)*size,1,Math.sin(a)*size);
                        for(int i=0;i<6 && Ships.smash(level,ship,at,2.3,17,this)==0;i++) at=at.lerp(goal,.25);
                        GiantSounds.play(level,at,GiantSounds.CRACK,3,.6f);
                        Fx.send(level,Fx.Kind.DEBRIS,at,new Vec3(0,1,0),1.8,0x9a7650,28);
                    }
                }
                if(t>30 && t%18==0) for(var p:level.players()) if(fair(p) && p.position().distanceTo(at("beak"))<7) { p.hurt(wrath(),force(9)); GiantSounds.play(level,at("beak"),GiantSounds.CLANG,3,.6f); }
                if(pain>60) {
                    act(RECOIL);
                    GiantSounds.play(level,position(),GiantSounds.SCREECH,8,.5f);
                    Fx.send(level,Fx.Kind.SHAKE,position(),1.4);
                    return;
                }
                if(t>300) turn();
            }
            case RECOIL -> { sit(goal,far-6,6,sea); wantSpeed*=.3; if(t>130) { act(INK); } }
            case INK -> {
                sit(goal,far,deep-6,sea);
                if(t==4) GiantSounds.play(level,position(),GiantSounds.BREATH,7,.5f);
                if(t>=12 && t<52 && t%5==2) {
                    var c=new Vec3(getX(),sea,getZ()).lerp(foe.position(),(t-12)/40.);
                    Fx.send(level,Fx.Kind.INK,c.add(0,1,0),Vec3.ZERO,7,0x0a0a16,130);
                    for(var p:level.players()) if(fair(p) && p.position().distanceTo(c)<10) {
                        p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,90,0,true,false));
                        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,90,1,true,false));
                    }
                }
                if(t>70) { act(LURK); wait=open?40:110; }
            }
            case DANCE -> {
                sit(goal,far,open?9:13,sea);
                aim(foe.position());
                if(music<=0 || pain>30) {
                    danced=(int)Math.min(Integer.MAX_VALUE,level.getGameTime()+6000);
                    if(pain<=30 && t>500) {
                        // A whole song. It pays the band and leaves.
                        loot(level,"secret",foe.position().add(0,4,0),foe);
                        GiantSounds.play(level,position(),GiantSounds.SONG,8,.6f);
                        act(LURK); wait=1200;
                    } else act(RISE);
                }
            }
            default -> act(LURK);
        }
    }
    private void embrace(ServerLevel level,ServerSubLevel ship) {
        mark(Ships.centre(ship));
        act(EMBRACE);
        GiantSounds.play(level,position(),GiantSounds.ROAR,8,.65f);
    }
    private void turn() {
        free();
        // Now and then it goes down and comes back somewhere else.
        if(dice.nextInt(5)==0) { act(LURK); wait=70; } else act(RISE);
    }
    private void free() { held=null; }
    private void bubbles(ServerLevel level,Vec3 goal,double sea) {
        for(int i=0;i<4;i++) { double a=dice.nextDouble()*Math.PI*2; Fx.send(level,Fx.Kind.BUBBLES,new Vec3(goal.x+Math.cos(a)*14,sea-5,goal.z+Math.sin(a)*14),new Vec3(0,.2,0),4,0xffffff,40); }
    }
    @Override protected void sensed(Holder<GameEvent> what,Vec3 at) { if(what.is(GameEvent.JUKEBOX_PLAY)) music=Math.min(140,music+45); }
    @Override protected int prizeCut() { return 0; }
    @Override protected double born() { return 26; }
}
