package com.toin.piratesableseas.giants.creature;

import static com.toin.piratesableseas.giants.anim.DrainAnim.*;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.anim.DrainAnim;
import com.toin.piratesableseas.giants.body.Body;
import net.minecraft.server.level.*;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.*;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/**
 * Sorvedouro. Rooted to the bottom, it pulls the sea down its throat, and ships with it. Blades barely scratch the rock;
 * whatever it swallows, though, it swallows whole. Feed it powder. Sailing away only makes it dig: it opens again under you.
 */
public final class Sorvedouro extends Giant {
    private int round,dig;
    private LivingEntity held;
    private float torn;
    private boolean sick;
    public Sorvedouro(EntityType<? extends Giant> type,Level level,Kind kind) {
        super(type,level,kind,new DrainAnim());
        width=24; cruise=26; draft=18; turnMost=.2f; climb=.2;
    }
    @Override protected double weight() { return 200000; }
    @Override protected double ram() { return 0; }
    @Override protected BossEvent.BossBarColor colour() { return BossEvent.BossBarColor.RED; }
    @Override protected float deadRoll() { return 12; }
    @Override protected double deadDepth() { return 9; }
    @Override protected int prizeCut() { return 9; }
    @Override protected float soft(Body.Hunk h,DamageSource by,float amount) {
        float k=act()==CHOKE?1.8f:1;
        if(h.weak()) return 3;
        if(h.part.startsWith("tongue")) return 1.2f*k;
        return (Strike.blunt(by)?1.1f:.5f)*k;
    }
    @Override protected void hurtAt(Body.Hunk h,Vec3 at,DamageSource by,float took) {
        if(!h.part.startsWith("tongue") || (torn+=took)<26) return;
        torn=0;
        if(held!=null) { held=null; act(CHOKE); GiantSounds.play((ServerLevel)level(),at,GiantSounds.SCREECH,7,.5f); }
    }
    private Vec3 mouth() { return position().add(0,-1,0); }
    /** Powder in the throat. */
    @Override protected void blasted(Vec3 at,double power) {
        if(carcass() || at.distanceTo(mouth())>15 || at.y>getY()+9) return;
        choke(30*power);
    }
    private void choke(double damage) {
        var level=(ServerLevel)level();
        var c=mouth();
        Fx.send(level,Fx.Kind.BLAST,c,Vec3.ZERO,10,0xffa040,34);
        Fx.send(level,Fx.Kind.SHAKE,c,1.8);
        double sea=sea();
        Fx.send(level,Fx.Kind.JET,new Vec3(c.x,sea-4,c.z),new Vec3(0,30,0),6,0xe8f6ff,50);
        GiantSounds.play(level,c,GiantSounds.BOOM,9,.5f);
        GiantSounds.play(level,c,GiantSounds.ROAR,9,.4f);
        held=null;
        var by=damageSources().explosion(null,getTarget());
        Strike.hit(this,at("core"),by,(float)(damage/3));
        if(!carcass()) act(CHOKE);
    }

    @Override protected void think() {
        var level=(ServerLevel)level();
        double sea=sea();
        int t=t();
        wait--;
        wantSpeed=0; speed=0;
        int depth=Waters.depth(level,getX(),getZ());
        wantY=Math.min(sea-20,level.getSeaLevel()-Math.min(depth,40)+6);
        eat(level);
        var foe=prey(80);
        if(dig>0) { burrow(level,foe,sea); return; }
        if(foe==null) { if(act()!=WAIT && act()!=CHOKE) act(WAIT); held=null; if(act()==CHOKE && t>120) act(WAIT); return; }
        double gap=flat(foe.position());
        boolean rage=getHealth()<getMaxHealth()*.5;
        switch(act()) {
            case WAIT -> {
                if(t%60==0) Fx.send(level,Fx.Kind.RING,new Vec3(getX(),sea,getZ()),Vec3.ZERO,16,0xbfe0f0,60);
                if(wait>0) return;
                if(gap>30) { dig=1; return; }
                int n=round++;
                act(n%3==0?SPIN:n%3==1?SPIT:TONGUE);
                if(act()==SPIN) GiantSounds.play(level,new Vec3(getX(),sea,getZ()),GiantSounds.DRONE,9,.7f);
            }
            case SPIN -> {
                if(t==2) com.toin.piratesableseas.giants.event.SwellCue.send(level,new com.toin.piratesableseas.ocean.SeaSwell.Swell(getId(),com.toin.piratesableseas.ocean.SeaSwell.Shape.FUNNEL,getX(),getZ(),0,0,9,17,0,level.getGameTime(),rage?424:304));
                double grow=Math.min(1,t/60.);
                var c=new Vec3(getX(),sea-2,getZ());
                drag(c,48,.085*grow,.10*grow,.10);
                // Down the pipe
                for(var e:level.getEntitiesOfClass(Entity.class,new AABB(getX()-9,getY()-4,getZ()-9,getX()+9,sea+2,getZ()+9),e->!(e instanceof Giant) && e.isInWater() && (!(e instanceof LivingEntity l) || fair(l)))) {
                    e.setDeltaMovement(e.getDeltaMovement().scale(.9).add((getX()-e.getX())*.02,-.12,(getZ()-e.getZ())*.02));
                    e.hurtMarked=true;
                }
                if(t%5==0) Fx.send(level,Fx.Kind.RING,c.add(0,2,0),Vec3.ZERO,40-(t/5%5)*7,0xd8f0ff,24);
                if(t%3==0) { double a=t*.21; for(int i=0;i<2;i++) { double r=12+i*12,b=a+i*2.2,sx=getX()+Math.cos(b)*r,sz=getZ()+Math.sin(b)*r; Fx.send(level,Fx.Kind.SPRAY,new Vec3(sx,Waters.surface(level,sx,sz)+.4,sz),new Vec3(-Math.sin(b),.24,Math.cos(b)).scale(.7),2.2,0xffffff,18); } }
                if(t%50==0) GiantSounds.play(level,c,GiantSounds.DRONE,8,.8f);
                if(t%12==0) blow("tooth|petal|claw",1.2,7,.4);
                if(t%12==0 && t>40) act0();
                if(t>(rage?420:300)) next(60);
            }
            case SPIT -> {
                if(t==6) GiantSounds.play(level,mouth(),GiantSounds.GULP,8,.4f);
                if(t==26) {
                    // Everything it couldn't digest: wrecks, rocks, cannons.
                    GiantSounds.play(level,new Vec3(getX(),sea,getZ()),GiantSounds.SNEEZE,9,.5f);
                    Fx.send(level,Fx.Kind.JET,new Vec3(getX(),sea-3,getZ()),new Vec3(0,26,0),5,0xe8f6ff,40);
                    Fx.send(level,Fx.Kind.SPLASH,new Vec3(getX(),sea,getZ()),Vec3.ZERO,12,0xffffff,40);
                    int n=rage?11:7;
                    for(int i=0;i<n;i++) {
                        var aim=foe.position().add(foe.getDeltaMovement().multiply(20,0,20)).add(i==0?0:dice.nextGaussian()*9,0,i==0?0:dice.nextGaussian()*9);
                        lob(new Vec3(getX(),sea+2,getZ()),aim,22+dice.nextDouble()*8,46+i*5,4.6,12,24,0x5a4a3a);
                    }
                }
                if(t>70) next(50);
            }
            case TONGUE -> {
                if(gap>34 && held==null) { next(20); return; }
                if(t<22) mark(foe.position());
                if(t==8) GiantSounds.play(level,mouth(),GiantSounds.HISS,7,.5f);
                if(t==26 && fair(foe) && gap<34) { held=foe; foe.stopRiding(); torn=0; GiantSounds.play(level,foe.position(),GiantSounds.SQUISH,4,.6f); }
                if(held!=null) {
                    if(!held.isAlive() || held.level()!=level || t>200) { held=null; next(40); return; }
                    var to=mouth().add(0,3,0).subtract(held.position());
                    mark(held.position());
                    held.setDeltaMovement(to.normalize().scale(Math.min(.42,to.length()*.1)));
                    held.hurtMarked=true;
                    if(to.length()<5) { if(t%10==0) { held.hurt(wrath(),force(6)); GiantSounds.play(level,mouth(),GiantSounds.CLANG,3,.7f); } }
                    // Stays reaching for as long as it holds on.
                    if(t==56) since=30;
                } else if(t>70) next(40);
            }
            case CHOKE -> {
                if(t%12==0) Fx.send(level,Fx.Kind.BUBBLES,mouth().add(0,6,0),new Vec3(0,.4,0),9,0xffffff,60);
                if(t>140) next(30);
            }
            default -> act(WAIT);
        }
    }
    /** Closes, goes down into the bottom, and comes up again in the way of whoever was leaving. */
    private void burrow(ServerLevel level,ServerPlayer foe,double sea) {
        if(dig++==1) { GiantSounds.play(level,mouth(),GiantSounds.GROWL,8,.35f); Fx.send(level,Fx.Kind.SHAKE,mouth(),1.2); }
        climb=.7;
        if(dig<50) {
            wantY-=30;
            if(dig%6==0) Fx.send(level,Fx.Kind.BUBBLES,mouth().add(0,8,0),new Vec3(0,.4,0),10,0xd8e8e0,60);
            return;
        }
        if(dig==50) {
            var ship=ship(foe);
            var goal=foe==null?null:ship==null?foe.position():Ships.centre(ship).add(Ships.speed(ship).multiply(40,0,40));
            boolean found=false;
            for(int i=0;i<16 && goal!=null && !found;i++) {
                double a=dice.nextDouble()*Math.PI*2,r=6+i*1.6,x=goal.x+Math.cos(a)*r,z=goal.z+Math.sin(a)*r;
                if(!Waters.room(level,x,z,12,kind.depth())) continue;
                setPos(x,wantY-30,z);
                found=true;
            }
            round=0;
            if(!found) wait=160;
            return;
        }
        // The water says it first.
        if(dig%5==0) Fx.send(level,Fx.Kind.BUBBLES,new Vec3(getX()+dice.nextGaussian()*6,sea-1,getZ()+dice.nextGaussian()*6),new Vec3(0,.3,0),5,0xffffff,50);
        if(dig%14==0) Fx.send(level,Fx.Kind.RING,new Vec3(getX(),sea,getZ()),Vec3.ZERO,22,0xbfe0f0,40);
        if(dig>108) { dig=0; climb=.2; act(WAIT); }
    }
    private void act0() { for(var p:level().getEntitiesOfClass(LivingEntity.class,new AABB(mouth(),mouth()).inflate(8),this::fair)) if(once(p)) GiantSounds.play((ServerLevel)level(),mouth(),GiantSounds.CLANG,4,.6f); }
    private void next(int rest) { held=null; act(WAIT); wait=getHealth()<getMaxHealth()*.5?rest/2:rest; }
    /** Things that fell into the throat. */
    private void eat(ServerLevel level) {
        if(tickCount%4!=0) return;
        var c=mouth();
        for(var e:level.getEntitiesOfClass(Entity.class,new AABB(c,c).inflate(9,12,9),e->e instanceof ItemEntity || e instanceof PrimedTnt)) {
            if(e instanceof PrimedTnt tnt) { if(tnt.getFuse()>4) tnt.setFuse(4); continue; }
            var stack=((ItemEntity)e).getItem();
            boolean powder=stack.is(Items.TNT) || stack.is(Items.TNT_MINECART) || stack.is(Items.FIRE_CHARGE) || stack.is(Items.END_CRYSTAL);
            if(powder && act()!=CHOKE) {
                stack.shrink(1);
                if(stack.isEmpty()) e.discard();
                choke(100);
                return;
            }
            if(stack.is(Items.PUFFERFISH) && !sick) {
                // It never learns.
                sick=true;
                stack.shrink(1);
                if(stack.isEmpty()) e.discard();
                double sea=sea();
                GiantSounds.play(level,new Vec3(getX(),sea,getZ()),GiantSounds.SNEEZE,10,.45f);
                Fx.send(level,Fx.Kind.JET,new Vec3(getX(),sea-3,getZ()),new Vec3(0,34,0),7,0xffe8b0,70);
                for(int i=0;i<4;i++) loot(level,"secret",new Vec3(getX()+dice.nextGaussian()*3,sea+2,getZ()+dice.nextGaussian()*3),getTarget());
                act(CHOKE);
                return;
            }
        }
    }
    @Override protected double born() { return 24; }
}
