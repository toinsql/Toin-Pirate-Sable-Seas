package com.toin.piratesableseas.giants.creature;

import static com.toin.piratesableseas.giants.anim.WhaleAnim.*;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.anim.WhaleAnim;
import com.toin.piratesableseas.giants.body.Body;
import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** Baleia-Catedral. She means no harm. She is just very big, very hungry and doesn't look where she opens her mouth. */
public final class Baleia extends Giant {
    private int breath=600,hunger=400,play=1800;
    /** Whoever is inside. */
    public final Set<UUID> inside=new HashSet<>();
    public Baleia(EntityType<? extends Giant> type,Level level,Kind kind) {
        super(type,level,kind,new WhaleAnim());
        width=20; cruise=13; draft=20; turnMost=.55f; thrust=.008; climb=.14;
    }
    @Override protected double weight() { return 60000; }
    @Override protected float pace() { return .028f+m.speed*.16f; }
    @Override protected float deadRoll() { return 38; }
    @Override protected double deadDepth() { return 5; }
    @Override protected float soft(Body.Hunk h,DamageSource by,float amount) { return h.weak()?1.6f:h.armor()?.3f:.8f; }
    /** Just inside the lips. */
    public Vec3 mouth() { var j=at("jaw"); return j.add(ahead().scale(8)).add(0,2,0); }
    public Vec3 blowhole() { var h=at("head"); return h.add(ahead().scale(-4)).add(0,9,0); }

    @Override protected void think() {
        var level=(ServerLevel)level();
        double sea=sea();
        int t=t();
        breath--; hunger--; play--;
        if(thrown) { leap(level,sea); return; }
        // Whoever sneezes or claps has to lie level for it, or the sky it aims at is the sea floor.
        steep=act()==SNEEZE || act()==SLAP?5:34;
        switch(act()) {
            case SWIM -> {
                roam(.26);
                if(breath<220) wantY=sea-7.5;
                if(breath<=0 && getY()>sea-9.5) {
                    breath=1300+dice.nextInt(700);
                    var b=blowhole();
                    Fx.send(level,Fx.Kind.JET,b,new Vec3(0,24,0),2.6,0xeaf6ff,50);
                    GiantSounds.play(level,b,GiantSounds.BREATH,7,.7f);
                    act(SONG);
                    return;
                }
                if(hunger<=0 && tickCount%10==0) for(var p:level.players()) if(fair(p) && tasty(p)) { setTarget(p); act(GULP); GiantSounds.play(level,at("head"),GiantSounds.GROWL,7,.5f); return; }
                if(getLastHurtByMob()!=null && pain>30) { act(SLAP); return; }
                if(play<=0 && Waters.depth(level,getX(),getZ())>=26 && riders().isEmpty()) {
                    // Down first, then up and out.
                    wantY=sea-22; climb=.3;
                    if(getY()<sea-19 || play<-160) { play=3600+dice.nextInt(2400); climb=.14; hurl(.62,1.02); act(BREACH); GiantSounds.play(level,position(),GiantSounds.SONG,8,1.2f); }
                }
            }
            case SONG -> {
                wantSpeed=.12;
                wantY=sea-8;
                if(t==14) GiantSounds.play(level,at("head"),GiantSounds.SONG,8,.8f+dice.nextFloat()*.3f);
                if(t>150) act(SWIM);
            }
            case GULP -> {
                var p=getTarget();
                var mouth=mouth();
                if(p!=null && t<30) { wantYaw=(float)headingTo(p.position()); wantSpeed=.55; speed=Math.max(speed,.3); wantY=p.getY()-3.5; }
                if(t==20) GiantSounds.play(level,mouth,GiantSounds.GULP,7,.6f);
                if(t>=26 && t<62) {
                    // The sea runs into the mouth and takes everything along.
                    if(t%5==0) Fx.send(level,Fx.Kind.SPRAY,mouth.add(ahead().scale(12)),ahead().scale(-.8),4,0xffffff,18);
                    for(var e:level.getEntitiesOfClass(Entity.class,new AABB(mouth,mouth).inflate(24),e->!(e instanceof Giant) && (e instanceof LivingEntity l?fair(l):e instanceof ItemEntity || e instanceof net.minecraft.world.entity.vehicle.Boat))) {
                        var d=mouth.subtract(e.position());
                        double l=d.length();
                        if(ahead().dot(d.scale(-1/Math.max(l,.1)))<.2 && l>7 || Ships.under(e)!=null) continue;
                        e.setDeltaMovement(e.getDeltaMovement().scale(.8).add(d.scale(.16/Math.max(1,l*.5))));
                        e.hurtMarked=true;
                        if(l<6.5 && e instanceof ServerPlayer q && dice.nextDouble()<GiantsConfig.get(GiantsConfig.swallow)) Belly.swallow(this,q);
                    }
                }
                if(t>92) { hunger=1500+dice.nextInt(900); setTarget(null); act(SWIM); }
            }
            case SNEEZE -> {
                wantSpeed=.05; wantY=sea-6;
                if(t==4 || t==24) GiantSounds.play(level,at("head"),GiantSounds.BREATH,6,1.3f);
                if(t==40) {
                    var mouth=mouth();
                    GiantSounds.play(level,mouth,GiantSounds.SNEEZE,9,.8f);
                    Fx.send(level,Fx.Kind.JET,mouth,ahead().scale(34).add(0,16,0),5,0xe8f7ff,40);
                    Fx.send(level,Fx.Kind.SPLASH,new Vec3(mouth.x,sea,mouth.z),Vec3.ZERO,15,0xffffff,44);
                    Fx.send(level,Fx.Kind.SHAKE,mouth,1.3);
                    Belly.spit(this,mouth.add(ahead().scale(9)).add(0,3,0),ahead().scale(1.9).add(0,1.15,0));
                }
                if(t>84) { hunger=2400; act(SWIM); }
            }
            case SLAP -> {
                wantSpeed=.04; wantY=sea-6;
                if(t==38) {
                    var f=at("fluke");
                    GiantSounds.play(level,f,GiantSounds.CRASH,8,.6f);
                    Fx.send(level,Fx.Kind.SPLASH,new Vec3(f.x,sea,f.z),Vec3.ZERO,17,0xffffff,46);
                    // The flat of the tail sends a wall of water at whoever hurt it.
                    var foe=getLastHurtByMob();
                    com.toin.piratesableseas.api.water.SeaWater.wave(level,f,foe==null?ahead().scale(-1):foe.position().subtract(f),11,3.4);
                    Fx.send(level,Fx.Kind.SHAKE,f,1.4);
                    burst(f,17,14,2.4);
                    for(var s:Ships.near(level,new AABB(f,f).inflate(20))) {
                        var d=Ships.centre(s).subtract(f);
                        Ships.push(s,f.lerp(Ships.centre(s),.5),d.multiply(1,0,1).normalize().scale(4).add(0,1.5,0));
                    }
                }
                if(t>70) act(SWIM);
            }
            default -> { if(act()!=SWIM) act(SWIM); }
        }
    }
    private boolean tasty(ServerPlayer p) {
        if(Ships.under(p)!=null || !(p.isInWater() || p.getVehicle() instanceof net.minecraft.world.entity.vehicle.Boat) || inside.contains(p.getUUID())) return false;
        var d=p.position().subtract(mouth());
        double l=Math.hypot(d.x,d.z);
        return l<38 && (d.x*ahead().x+d.z*ahead().z)/Math.max(1,l)>.55;
    }
    private boolean fell;
    private void hurl(double forward,double up) { thrown=true; fell=false; way=ahead().scale(forward).add(0,up,0); }
    /** A hundred metres of whale in the air, and then not. */
    private void leap(ServerLevel level,double sea) {
        if(t()==14 || t()==22) Fx.send(level,Fx.Kind.SPLASH,new Vec3(getX(),sea,getZ()),Vec3.ZERO,14,0xffffff,40);
        if(!fell && way.y<-.25 && getY()<sea+5) {
            fell=true;
            GiantSounds.play(level,position(),GiantSounds.CRASH,10,.45f);
            for(int i=-2;i<=2;i++) Fx.send(level,Fx.Kind.SPLASH,new Vec3(getX(),sea,getZ()).add(ahead().scale(i*17)),Vec3.ZERO,20,0xffffff,60);
            Fx.send(level,Fx.Kind.RING,new Vec3(getX(),sea,getZ()),Vec3.ZERO,70,0xffffff,90);
            Fx.send(level,Fx.Kind.SHAKE,position(),1.8);
            for(int i=-1;i<=1;i++) burst(position().add(ahead().scale(i*30)),22,12,2);
            for(var s:Ships.near(level,getBoundingBox().inflate(26,8,26))) {
                var d=Ships.centre(s).subtract(position()).multiply(1,0,1).normalize();
                Ships.push(s,Ships.centre(s).subtract(d.scale(5)),d.scale(6).add(0,3,0));
            }
        }
        if(fell && getY()<sea-9) { thrown=false; speed=.35; act(SWIM); }
    }
    @Override protected double born() { return 14; }
}
