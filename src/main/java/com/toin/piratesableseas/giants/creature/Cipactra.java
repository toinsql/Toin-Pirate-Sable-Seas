package com.toin.piratesableseas.giants.creature;

import static com.toin.piratesableseas.giants.anim.CrocAnim.*;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.anim.CrocAnim;
import com.toin.piratesableseas.giants.body.Body;
import net.minecraft.server.level.*;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/**
 * Cipactra. Climbing on its back is the way to win and the worst idea on board: there is a mouth at every joint. Shut
 * them one by one. An old story says somebody once fished it out with a foot.
 */
public final class Cipactra extends Giant {
    private final float[] mouth=new float[MOUTHS.length];
    @Override protected float[] wear() { return mouth.clone(); }
    @Override protected void wear(float[] kept) { System.arraycopy(kept,0,mouth,0,kept.length); }
    private int round,side=1;
    private boolean lured,landed;
    private ItemEntity boot;
    public Cipactra(EntityType<? extends Giant> type,Level level,Kind kind) {
        super(type,level,kind,new CrocAnim());
        width=17; cruise=1.6; draft=13; turnMost=1.7f; thrust=.035; climb=.25;
    }
    @Override protected double weight() { return 34000; }
    @Override protected double ram() { return .8; }
    @Override protected BossEvent.BossBarColor colour() { return BossEvent.BossBarColor.GREEN; }
    @Override protected float deadRoll() { return 150; }
    @Override protected double deadDepth() { return 2.5; }
    private int shut() { int n=0; for(int i=0;i<mouth.length;i++) if(flag(i)) n++; return n; }
    private static int mouthOf(Body.Hunk h) { for(int i=0;i<MOUTHS.length;i++) if(h.part.equals("mouth_"+MOUTHS[i])) return i; return -1; }
    @Override protected float soft(Body.Hunk h,DamageSource by,float amount) {
        int i=mouthOf(h);
        if(i>=0) return flag(i)?.5f:2;
        if(act()==GAPE && (h.part.equals("jaw") || h.part.equals("head") || h.part.equals("tooth"))) return 3;
        if(h.weak()) return 1.9f;
        if(h.armor()) return .25f;
        return (Strike.blunt(by)?.9f:.5f)*(shut()==mouth.length?2:1);
    }
    @Override protected void hurtAt(Body.Hunk h,Vec3 at,DamageSource by,float took) {
        int i=mouthOf(h);
        if(i<0 || flag(i) || (mouth[i]+=took)<34) return;
        var level=(ServerLevel)level();
        flag(i,true); flag(8+i,false);
        Fx.send(level,Fx.Kind.BLOOD,at,new Vec3(0,1,0),3.4,blood(),50);
        GiantSounds.play(level,at,GiantSounds.CRACK,5,.7f);
        GiantSounds.play(level,at,GiantSounds.SCREECH,8,.5f);
        loot(level,"tooth",at,by.getEntity());
        setHealth(Math.max(1,getHealth()-26));
        if(!thrown) act(WRITHE);
    }
    private void bite(ServerLevel level) {
        if(tickCount%8!=0) return;
        for(int i=0;i<mouth.length;i++) {
            if(flag(i)) continue;
            var c=at("mouth_"+MOUTHS[i]);
            boolean any=false;
            for(var e:level.getEntitiesOfClass(LivingEntity.class,new AABB(c,c).inflate(4.4),this::fair)) if(e.position().distanceTo(c)<4.2) {
                any=true;
                // Opens first, then bites: there is time to step off.
                if(flag(8+i)) { e.hurt(wrath(),force(6)); GiantSounds.play(level,c,GiantSounds.CLANG,2,1.2f); fling(e,new Vec3(dice.nextGaussian()*.2,.5,dice.nextGaussian()*.2),.35); }
            }
            if(any!=flag(8+i)) flag(8+i,any);
        }
    }

    @Override protected void think() {
        var level=(ServerLevel)level();
        double sea=sea();
        int t=t();
        wait--;
        bite(level);
        if(thrown) { leap(level,sea); return; }
        var foe=prey(95);
        if(foe==null) { if(act()!=SWIM) act(SWIM); roam(.2); return; }
        if(act()==SWIM && tickCount%10==0 && !lured) for(var i:level.getEntitiesOfClass(ItemEntity.class,getBoundingBox().inflate(34),i->i.getItem().is(ItemTags.FOOT_ARMOR))) { boot=i; lured=true; }
        if(boot!=null && !boot.isRemoved() && act()!=GAPE) {
            // Somebody left a boot in the water. It has never once resisted a boot.
            swim(headingTo(boot.position()),.7,sea-1.6);
            if(at("jaw").distanceTo(boot.position())<14 || flat(boot.position())<30) { boot.discard(); boot=null; act(GAPE); GiantSounds.play(level,at("jaw"),GiantSounds.GULP,7,.6f); loot(level,"secret",at("jaw").add(0,3,0),foe); }
            return;
        }
        var ship=ship(foe);
        Vec3 goal=ship!=null?Ships.centre(ship):foe.position();
        double gap=water(foe,ship),size=ship==null?0:Ships.half(ship);
        boolean rage=getHealth()<getMaxHealth()*.5;
        switch(act()) {
            case SWIM -> {
                aim(foe.position());
                if(!riders().isEmpty() && wait<=0 && dice.nextInt(30)==0) { act(ROLL); return; }
                if(wait>0) { circle(goal,30+size,.55,side,sea-1.6); return; }
                if(gap>30) { swim(headingTo(goal),.65,sea-1.8); if(gap<56 && ship!=null && dice.nextInt(70)==0) hurl(level,goal); return; }
                if(gap>(ship==null?24:22)) { swim(headingTo(foe.position()),.45,sea-1.6); return; }
                int n=round++;
                if(ship!=null && n%5==4) hurl(level,goal); else act(n%3==2?TAIL:n%4==3?ROLL:SNAP);
            }
            case SNAP -> {
                wantYaw=(float)headingTo(foe.position()); wantY=sea-1;
                if(t<14) wantSpeed=0; else if(t<22) { wantSpeed=.9; speed=Math.max(speed,.6); } else wantSpeed=0;
                if(t==8) GiantSounds.play(level,at("head"),GiantSounds.GROWL,7,.6f);
                if(t>=SNAP_HIT-3 && t<=SNAP_HIT+3) blow("head|jaw|tooth",1.2,17,1.5);
                if(t==SNAP_HIT) {
                    var at=at("jaw").add(ahead().scale(16));
                    GiantSounds.play(level,at,GiantSounds.CLANG,7,.6f);
                    Fx.send(level,Fx.Kind.SHAKE,at,1);
                    for(var s:Ships.near(level,new AABB(at,at).inflate(8))) for(int i=0;i<6;i++) { var p=at.lerp(Ships.centre(s),i*.13).add(0,1.5,0); if(Ships.smash(level,s,p,2.8,32,this)>0) { Ships.push(s,p,ahead().scale(-2)); Fx.send(level,Fx.Kind.DEBRIS,p,new Vec3(0,1,0),2.2,0x9a7650,30); break; } }
                }
                if(t>44) next(rage?14:34);
            }
            case ROLL -> {
                wantSpeed=.1; wantY=sea-2;
                if(t==8) GiantSounds.play(level,position(),GiantSounds.ROAR,8,.6f);
                if(t>12 && t<56) {
                    if(t%10==0) { Fx.send(level,Fx.Kind.SPLASH,new Vec3(getX(),sea,getZ()),Vec3.ZERO,12,0xffffff,34); GiantSounds.play(level,position(),GiantSounds.CRASH,6,.8f); }
                    blow("body|leg|scute|claw|fluke",.7,10,2);
                    if(t%14==0) for(var s:Ships.near(level,getBoundingBox().inflate(3))) { var d=Ships.centre(s).subtract(position()).multiply(1,0,1).normalize(); Ships.push(s,Ships.centre(s).subtract(d.scale(3)).add(0,2,0),d.scale(3).add(0,1.4,0)); }
                }
                if(t>72) next(rage?20:46);
            }
            case TAIL -> {
                wantYaw=(float)headingTo(goal)+150; wantSpeed=0; wantY=sea-1.4;
                if(t>=TAIL_HIT-3 && t<=TAIL_HIT+6) blow("fluke|body",1.2,13,2.6);
                if(t==TAIL_HIT) {
                    var f=at("fluke");
                    GiantSounds.play(level,f,GiantSounds.CRASH,7,.8f);
                    Fx.send(level,Fx.Kind.SPLASH,new Vec3(f.x,sea,f.z),Vec3.ZERO,12,0xffffff,40);
                    var d=goal.subtract(f).multiply(1,0,1).normalize();
                    com.toin.piratesableseas.api.water.SeaWater.wave(level,f,d,12,3.8);
                    for(int i=1;i<5;i++) Fx.send(level,Fx.Kind.SPRAY,f.add(d.scale(i*4)).add(0,2,0),d.scale(1).add(0,.35,0),3.4,0xffffff,26);
                    for(var s:Ships.near(level,new AABB(f,f).inflate(22))) { Ships.push(s,f.lerp(Ships.centre(s),.7),d.scale(5).add(0,1,0)); Ships.smash(level,s,f.lerp(Ships.centre(s),.5),2,16,this); }
                }
                if(t>60) next(rage?16:40);
            }
            case GAPE -> {
                wantSpeed=0; wantY=sea-.6;
                if(t%30==0) GiantSounds.play(level,at("jaw"),GiantSounds.BREATH,5,.6f);
                if(t>170) next(10);
            }
            case WRITHE -> { wantSpeed=.2; if(t%14==0) Fx.send(level,Fx.Kind.SPLASH,new Vec3(getX(),sea,getZ()),Vec3.ZERO,9,0xffffff,30); if(t>(shut()==mouth.length?220:46)) next(10); }
            default -> act(SWIM);
        }
    }
    private void next(int rest) { act(SWIM); wait=rest; side=dice.nextBoolean()?1:-1; }
    private void hurl(ServerLevel level,Vec3 goal) {
        if(Waters.depth(level,getX(),getZ())<draft) { act(SNAP); return; }
        double d=flat(goal),up=.98,ticks=2*up/.042;
        wantYaw=(float)headingTo(goal); m.yaw=wantYaw;
        thrown=true; landed=false;
        way=ahead().scale(Math.clamp(d*1.1/ticks,.3,1.2)).add(0,up,0);
        act(LEAP);
        GiantSounds.play(level,position(),GiantSounds.ROAR,9,.55f);
        Fx.send(level,Fx.Kind.SPLASH,new Vec3(getX(),sea(),getZ()),Vec3.ZERO,13,0xffffff,44);
    }
    /** Fifty tons of crocodile looking for a deck. */
    private void leap(ServerLevel level,double sea) {
        if(t()>14 && !landed) {
            var ships=Ships.near(level,getBoundingBox());
            for(var s:ships) if(way.y<0 && Ships.gap(s,position())<4 && getY()<s.boundingBox().maxY()*.6+s.boundingBox().minY()*.4+4) {
                landed=true;
                GiantSounds.play(level,position(),GiantSounds.CRACK,8,.5f);
                GiantSounds.play(level,position(),GiantSounds.CRASH,8,.6f);
                Fx.send(level,Fx.Kind.SHAKE,position(),1.8);
                for(int i=-1;i<=1;i++) { var p=position().add(ahead().scale(i*8)); Ships.smash(level,s,new Vec3(p.x,s.boundingBox().maxY()*.45+s.boundingBox().minY()*.55,p.z),3.2,30,this); Fx.send(level,Fx.Kind.DEBRIS,p,new Vec3(0,1,0),3,0x9a7650,40); }
                Ships.push(s,position(),new Vec3(0,-6,0));
                burst(position(),14,14,2);
                way=way.multiply(.6,-.3,.6);
            }
        }
        if(getY()<sea-1 && way.y<0 && t()>16) {
            thrown=false; speed=.3;
            Fx.send(level,Fx.Kind.SPLASH,new Vec3(getX(),sea,getZ()),Vec3.ZERO,17,0xffffff,50);
            Fx.send(level,Fx.Kind.RING,new Vec3(getX(),sea,getZ()),Vec3.ZERO,50,0xffffff,70);
            GiantSounds.play(level,position(),GiantSounds.CRASH,8,.55f);
            burst(position(),13,8,1.6);
            next(50);
        }
    }
    @Override protected double born() { return 2; }
}
