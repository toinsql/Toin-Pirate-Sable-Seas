package com.toin.piratesableseas.giants.creature;

import static com.toin.piratesableseas.giants.anim.MoonAnim.*;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.anim.MoonAnim;
import com.toin.piratesableseas.giants.body.Body;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.*;

/**
 * Come-Lua. It ate the moon and wears it in its belly, and while it does nothing hurts it much. Every village in the old
 * stories knew what to do: go out with pots and bells and make a racket until it gives the moon back.
 */
public final class ComeLua extends Giant {
    private int noise,quiet,round,side=1,out,held;
    private Vec3 moon;
    private Vec3 burn;
    private boolean dark;
    public ComeLua(EntityType<? extends Giant> type,Level level,Kind kind) {
        super(type,level,kind,new MoonAnim());
        width=17; cruise=5; draft=16; turnMost=1.9f; thrust=.04; climb=.35;
    }
    @Override protected double weight() { return 60000; }
    @Override protected double ram() { return 1; }
    @Override protected BossEvent.BossBarColor colour() { return BossEvent.BossBarColor.PURPLE; }
    @Override public int blood() { return 0x5a3ab0; }
    @Override protected float deadRoll() { return 0; }
    @Override public float glow() { return carcass()?.1f:flag(OUT)?.35f:1; }
    @Override protected float soft(Body.Hunk h,DamageSource by,float amount) {
        if(flag(OUT)) return h.weak()?2.6f:1.5f;
        return h.part.startsWith("belly")?.6f:h.weak()?.8f:.25f;
    }
    @Override public void heard(SoundEvent sound,Vec3 at,float volume) {
        if(flag(OUT) || act()==SPIT || tickCount<quiet || at.distanceTo(position())>110) return;
        var name=sound.getLocation().getPath();
        boolean bell=sound==SoundEvents.BELL_BLOCK || name.contains("bell"),note=name.startsWith("block.note_block"),pot=name.startsWith("block.anvil") || name.startsWith("block.lantern.place") || name.startsWith("block.copper") || name.startsWith("block.cauldron");
        if(!bell && !note && !pot) return;
        racket(bell?3:1);
    }
    @Override protected void sensed(Holder<GameEvent> what,Vec3 at) { if(what.is(GameEvent.INSTRUMENT_PLAY) && !flag(OUT) && tickCount>=quiet) racket(6); }
    private void racket(int loud) {
        quiet=tickCount+4;
        noise+=loud;
        var level=(ServerLevel)level();
        Fx.send(level,Fx.Kind.SHOCK,at("moon"),Vec3.ZERO,6+noise*.6,0xf4f0d0,14);
        for(var p:level.players()) if(p.distanceToSqr(this)<110*110) p.displayClientMessage(Component.translatable("message.sableseas.comelua.noise",Math.min(100,noise*100/24)),true);
        if(noise<24 || thrown) return;
        noise=0;
        act(SPIT);
    }

    @Override protected void think() {
        var level=(ServerLevel)level();
        double sea=sea();
        int t=t();
        wait--;
        if(tickCount%40==0 && noise>0) noise--;
        if(moon!=null) keep(level);
        var foe=prey(120);
        if(level.isDay() && moon==null && foe==null && tickCount>1200) { wantY=sea-60; if(getY()<sea-40) discard(); return; }
        if(foe==null) { if(act()!=SWIM) act(SWIM); roam(.3); return; }
        if(!dark) {
            // The moon goes out.
            dark=true;
            GiantSounds.play(level,foe.position(),GiantSounds.GULP,9,.4f);
            for(var p:level.players()) if(p.distanceToSqr(this)<200*200) { Fx.send(level,Fx.Kind.TINT,p.position(),Vec3.ZERO,.55,0x04020e,300); p.displayClientMessage(Component.translatable("message.sableseas.comelua.dark"),false); }
        }
        if(!flag(OUT) && tickCount%20==0 && getHealth()<getMaxHealth()) heal(1.5f);
        var ship=ship(foe);
        Vec3 goal=ship!=null?Ships.centre(ship):foe.position();
        double gap=water(foe,ship),size=ship==null?0:Ships.half(ship);
        boolean mad=flag(OUT);
        switch(act()) {
            case SWIM -> {
                aim(foe.getEyePosition());
                if(mad && out<=0) { hunt(level,sea); return; }
                if(wait>0) { circle(goal,32+size,mad?.95:.6,side,sea-3.4); return; }
                if(gap>12) { swim(headingTo(foe.position()),gap<20?.4:.75,sea-3); return; }
                act(RISE);
                Fx.send(level,Fx.Kind.SPLASH,new Vec3(getX(),sea,getZ()),Vec3.ZERO,11,0xffffff,40);
                GiantSounds.play(level,position(),GiantSounds.ROAR,9,.4f);
            }
            case RISE -> {
                stand(foe,sea);
                aim(foe.getEyePosition());
                if(t<(mad?14:30)) return;
                int n=round++;
                if(mad) act(BITE);
                else if(n%5==4) { act(SOAR); GiantSounds.play(level,position(),GiantSounds.SONG,9,.5f); }
                else act(n%3==0?BEAM:n%3==1?BITE:GULP);
            }
            case BITE -> {
                stand(foe,sea);
                if(t<18) aim(foe.position().add(0,.5,0));
                if(t>=BITE_HIT-3 && t<=BITE_HIT+3) blow("head|jaw|fang|pouch",1.6,mad?15:21,1.7);
                if(t==BITE_HIT) {
                    var at=at("jaw").add(ahead().scale(8));
                    GiantSounds.play(level,at,GiantSounds.CLANG,7,.6f);
                    for(var s:Ships.near(level,new AABB(at,at).inflate(7))) for(int i=0;i<5;i++) { var p=at.lerp(Ships.centre(s),i*.13); if(Ships.smash(level,s,p,3,30,this)>0) { Ships.push(s,p,ahead().scale(3)); Fx.send(level,Fx.Kind.DEBRIS,p,new Vec3(0,1,0),2.4,0x9a7650,32); break; } }
                }
                if(t>56) next(mad?10:44);
            }
            case BEAM -> beam(level,foe,ship,sea,t);
            case GULP -> {
                stand(foe,sea);
                aim(foe.getEyePosition());
                var jaw=at("jaw").add(ahead().scale(6));
                if(t==10) GiantSounds.play(level,jaw,GiantSounds.BREATH,9,.35f);
                if(t>24 && t<110) {
                    drag(jaw,46,.10,0,0);
                    // On a deck too, for those who don't hold on.
                    for(var p:level.players()) if(fair(p) && Ships.under(p)!=null && p.distanceToSqr(jaw)<34*34 && !p.isShiftKeyDown()) { var d=jaw.subtract(p.position()).normalize(); p.setDeltaMovement(p.getDeltaMovement().add(d.x*.075,.02,d.z*.075)); p.hurtMarked=true; }
                    if(t%4==0) { var from=jaw.add(ahead().scale(26)).add(dice.nextGaussian()*9,dice.nextGaussian()*4,dice.nextGaussian()*9); Fx.send(level,Fx.Kind.SPRAY,from,jaw.subtract(from).scale(.045),2.6,0xd8d0ff,24); }
                    if(t%8==0) { blow("jaw|fang|pouch|head",1.4,12,-.4); if(t%24==0) act00(); }
                }
                if(t>132) next(50);
            }
            case SOAR -> {
                // Leaves the water altogether and swims around the masts, shedding moonlight that hits like shot.
                climb=1;
                double up=sea+(t<220?30:-4);
                circle(goal,24+size,.95,side,up);
                aim(foe.position());
                if(t>40 && t<220 && t%11==0) {
                    var from=any("wing|body");
                    var to=foe.position().add(foe.getDeltaMovement().multiply(16,0,16)).add(dice.nextGaussian()*7,0,dice.nextGaussian()*7);
                    lob(from,to,3,24,4,10,18,0xe8ecff);
                    if(t%22==0) GiantSounds.play(level,from,GiantSounds.CHIME,5,.7f);
                }
                if(t>270) { climb=.35; next(50); }
            }
            case SPIT -> {
                stand(foe,sea);
                if(t==2) GiantSounds.play(level,at("head"),GiantSounds.GROWL,9,.4f);
                if(t==32) {
                    flag(OUT,true);
                    out=900; held=0;
                    var jaw=at("jaw").add(ahead().scale(10));
                    var to=position().add(ahead().scale(34));
                    moon=new Vec3(to.x,sea,to.z);
                    GiantSounds.play(level,jaw,GiantSounds.SNEEZE,10,.5f);
                    GiantSounds.play(level,jaw,GiantSounds.CHIME,9,.4f);
                    Fx.send(level,Fx.Kind.SHOT,jaw,moon.subtract(jaw),14,0xf4f6ff,28);
                    Fx.send(level,Fx.Kind.FLASH,jaw,Vec3.ZERO,.8,0xf0f2ff,26);
                    for(var p:level.players()) if(p.distanceToSqr(this)<130*130) p.displayClientMessage(Component.translatable("message.sableseas.comelua.out"),true);
                }
                if(t>84) next(40);
            }
            default -> act(SWIM);
        }
    }
    private void act00() { for(var p:((ServerLevel)level()).players()) once(p); }
    private void next(int rest) { climb=.35; act(SWIM); wait=rest; side=dice.nextBoolean()?1:-1; }
    private void stand(ServerPlayer foe,double sea) { wantYaw=(float)headingTo(foe.position()); wantSpeed=0; speed*=.9; wantY=sea-3; }

    private void beam(ServerLevel level,ServerPlayer foe,ServerSubLevel ship,double sea,int t) {
        stand(foe,sea);
        var jaw=at("jaw").add(ahead().scale(7));
        if(t<24) { burn=foe.position().add(ahead().scale(-12)); aim(foe.getEyePosition()); }
        if(t==6) GiantSounds.play(level,jaw,GiantSounds.CHARGE,9,.6f);
        if(t<34 && t%4==0) Fx.send(level,Fx.Kind.GLOW,jaw,Vec3.ZERO,2+t*.16,0xe8ecff,9);
        if(t>=34 && t<130) {
            // Follows, but slower than somebody who runs.
            var d=foe.position().subtract(burn);
            burn=burn.add(d.scale(Math.min(1,.23/Math.max(.23,d.length()))));
            aim(burn);
            if(t%2==0) Fx.send(level,Fx.Kind.BEAM,jaw,burn.subtract(jaw),1.5,0xf0f2ff,4);
            if(t%6==0) {
                Fx.send(level,Fx.Kind.SPARKS,burn,new Vec3(0,1,0),2.4,0xe8ecff,20);
                Fx.send(level,Fx.Kind.GLOW,burn,Vec3.ZERO,5,0xe8ecff,10);
                for(var e:level.getEntitiesOfClass(LivingEntity.class,new AABB(burn,burn).inflate(2.8),this::fair)) e.hurt(wrath(),force(6));
            }
            if(t%30==4) GiantSounds.play(level,burn,GiantSounds.HUM,6,1.2f);
            if(t%14==0) for(var s:Ships.near(level,new AABB(burn,burn).inflate(3))) Ships.smash(level,s,burn,2,13,this);
        }
        if(t>154) next(46);
    }
    public Vec3 moon() { return moon; }
    /** The moon afloat. Whoever stays close to it for a while gets to keep some of the light, and the dragon goes hungry for longer. */
    private void keep(ServerLevel level) {
        out--;
        double sea=Waters.surface(level,moon.x,moon.z);
        moon=new Vec3(moon.x,sea+1.5,moon.z);
        if(tickCount%6==0) {
            Fx.send(level,Fx.Kind.GLOW,moon,Vec3.ZERO,7.5,0xf8f8ff,14);
            Fx.send(level,Fx.Kind.GLOW,moon,Vec3.ZERO,17,0x8a98e0,16);
            Fx.send(level,Fx.Kind.BEAM,moon,new Vec3(0,70,0),1.2,0xaab4f0,14);
        }
        boolean near=false;
        for(var p:level.players()) if(fair(p) && p.position().distanceTo(moon)<8) {
            near=true;
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION,60,1,true,false));
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,60,0,true,false));
            if(held==100) { p.displayClientMessage(Component.translatable("message.sableseas.comelua.keep"),true); p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,900,1)); p.addEffect(new MobEffectInstance(MobEffects.JUMP,900,2)); }
        }
        if(near && held<=100 && ++held==101) { out+=600; GiantSounds.play(level,moon,GiantSounds.CHIME,7,.6f); loot(level,"secret",moon.add(0,3,0),level.getNearestPlayer(moon.x,moon.y,moon.z,12,false)); }
    }
    /** Goes back for it. */
    private void hunt(ServerLevel level,double sea) {
        if(moon==null) { flag(OUT,false); return; }
        swim(headingTo(moon),.9,sea-2.4);
        if(flat(moon)<16) {
            Fx.send(level,Fx.Kind.SPLASH,moon,Vec3.ZERO,12,0xffffff,40);
            GiantSounds.play(level,moon,GiantSounds.GULP,9,.45f);
            moon=null;
            flag(OUT,false);
            next(60);
        }
    }
    @Override protected void fell(ServerLevel level,DamageSource by) {
        // The moon goes home.
        var c=at("moon");
        flag(OUT,true);
        moon=null;
        Fx.send(level,Fx.Kind.JET,c,new Vec3(0,120,0),4,0xe8ecff,120);
        Fx.send(level,Fx.Kind.GLOW,c,Vec3.ZERO,30,0xf0f2ff,60);
        Fx.send(level,Fx.Kind.FLASH,c,Vec3.ZERO,.7,0xf0f2ff,40);
        GiantSounds.play(level,c,GiantSounds.CHIME,10,.35f);
        for(var p:level.players()) if(p.distanceToSqr(this)<200*200) { p.displayClientMessage(Component.translatable("message.sableseas.comelua.back"),false); p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,2400,0,true,false)); }
    }
    @Override protected double born() { return 6; }
}
