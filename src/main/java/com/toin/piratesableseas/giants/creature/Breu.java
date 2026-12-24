package com.toin.piratesableseas.giants.creature;

import static com.toin.piratesableseas.giants.anim.MonkAnim.*;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.anim.MonkAnim;
import com.toin.piratesableseas.giants.body.Body;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/**
 * Breu, o Monge do Mar. Made of dark: a sword finds nothing to cut unless something lights it up. It asks for a bucket to
 * drown the ship with. Sailors know what to answer: hand it one without a bottom.
 */
public final class Breu extends Giant {
    private int lit,asked,round,pours;
    private boolean fooled;
    @Override protected float[] wear() { return new float[]{fooled?1:0,asked}; }
    @Override protected void wear(float[] kept) { fooled=kept[0]>0; asked=(int)kept[1]; }
    public Breu(EntityType<? extends Giant> type,Level level,Kind kind) {
        super(type,level,kind,new MonkAnim());
        width=14; cruise=58; draft=18; turnMost=.9f; thrust=.015; climb=.34;
    }
    @Override protected double weight() { return 40000; }
    @Override protected double ram() { return 0; }
    @Override protected BossEvent.BossBarColor colour() { return BossEvent.BossBarColor.PURPLE; }
    @Override protected String title() { return "entity.sableseas.breu"; }
    @Override public int blood() { return 0x05060c; }
    @Override public float shine() { return .9f; }
    @Override protected float deadRoll() { return 70; }
    @Override protected double deadDepth() { return 7; }
    @Override public float glow() { return carcass()?0:flag(0)?2.6f:1; }
    @Override protected float soft(Body.Hunk h,DamageSource by,float amount) {
        boolean bright=by.is(DamageTypeTags.IS_FIRE) || by.is(DamageTypeTags.IS_LIGHTNING) || by.is(DamageTypeTags.IS_EXPLOSION) || by.getDirectEntity()!=null && by.getDirectEntity().isOnFire()
                || by.getEntity() instanceof LivingEntity e && e.getMainHandItem().getEnchantments().entrySet().stream().anyMatch(x->x.getKey().is(net.minecraft.world.item.enchantment.Enchantments.FIRE_ASPECT) || x.getKey().is(net.minecraft.world.item.enchantment.Enchantments.FLAME));
        if(bright) shine(240);
        return (h.weak()?2:1)*(lit>0?1.15f:h.weak()?.8f:.12f);
    }
    private void shine(int ticks) {
        if(lit<=0) { var level=(ServerLevel)level(); GiantSounds.play(level,at("head"),GiantSounds.SCREECH,6,.45f); Fx.send(level,Fx.Kind.SHOCK,at("torso"),Vec3.ZERO,30,0xffd890,20); flag(0,true); }
        lit=Math.max(lit,ticks);
    }
    @Override protected InteractionResult touched(Player player,InteractionHand hand,Body.Hunk h,Vec3 at) {
        var stack=player.getItemInHand(hand);
        boolean light=stack.is(Items.TORCH) || stack.is(Items.LANTERN) || stack.is(Items.SOUL_LANTERN) || stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.GLOWSTONE);
        if(light) { if(!level().isClientSide) shine(300); return InteractionResult.sidedSuccess(level().isClientSide); }
        if(act()!=ASK) return InteractionResult.PASS;
        boolean hopper=stack.is(Items.HOPPER) || stack.is(Trophies.LADLE.get()),bucket=stack.is(Items.BUCKET);
        if(!hopper && !bucket) return InteractionResult.PASS;
        if(level() instanceof ServerLevel level) {
            if(!stack.is(Trophies.LADLE.get())) stack.consume(1,player);
            if(hopper) {
                fooled=true;
                act(SCOOP);
                tell(level,"message.sableseas.breu.scoop");
            } else {
                // You gave it what it wanted.
                tell(level,"message.sableseas.breu.bucket");
                pours=4;
                act(POUR);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    private void tell(ServerLevel level,String key) { for(var p:level.players()) if(p.distanceToSqr(this)<70*70) p.displayClientMessage(Component.translatable(key),true); }

    @Override protected void think() {
        var level=(ServerLevel)level();
        double sea=sea();
        int t=t();
        wait--;
        if(lit>0 && --lit==0) flag(0,false);
        if(level.isDay() && !level.isRaining()) {
            // Morning is what kills it.
            if(tickCount%20==0) { shine(60); hurt(level.damageSources().magic(),1); setHealth(Math.max(1,getHealth()-9)); }
            if(getHealth()<20 || act()==LURK) { if(act()!=LURK) act(LURK); wantY=sea-90; climb=.3; if(t>300) discard(); return; }
        }
        var foe=prey(80);
        if(foe==null || fooled && act()==LURK) {
            if(act()!=LURK) act(LURK);
            roam(.05); wantY=sea-58;
            if(fooled && t>200) discard();
            return;
        }
        var ship=ship(foe);
        Vec3 goal=ship!=null?Ships.centre(ship):foe.position();
        double gap=water(foe,ship);
        boolean rage=getHealth()<getMaxHealth()*.45;
        if(act()!=LURK && act()!=BOW) {
            wantY=sea-1.5;
            wantYaw=(float)headingTo(foe.position());
            wantSpeed=gap>17?.16:0;
            if(act()!=SLAP && act()!=POUR || t<22) aim(foe.position());
            if(tickCount%140==0) GiantSounds.play(level,position(),GiantSounds.DRONE,7,.45f);
        }
        switch(act()) {
            case LURK -> {
                swim(headingTo(foe.position()),gap>24?.4:.05,sea-58);
                if(gap<30 && wait<=0) {
                    act(RISE);
                    climb=.34;
                    GiantSounds.play(level,position(),GiantSounds.DRONE,9,.35f);
                    for(var p:level.players()) if(p.distanceToSqr(foe)<70*70) Fx.send(level,Fx.Kind.TINT,p.position(),Vec3.ZERO,.35,0x02030a,260);
                }
            }
            case RISE -> {
                // Without a wave, without a drop. It is simply taller every time you look.
                if(t%24==0) Fx.send(level,Fx.Kind.RING,new Vec3(getX(),sea,getZ()),Vec3.ZERO,30,0x203040,60);
                if(getY()>sea-4 && t>60 || t>330) {
                    if(asked++==0) { act(ASK); tell(level,"message.sableseas.breu.ask"); GiantSounds.play(level,at("head"),GiantSounds.WHISPER,7,.45f); }
                    else choose(ship,rage);
                }
            }
            case ASK -> {
                if(pain>12 || t>380) { choose(ship,rage); GiantSounds.play(level,at("head"),GiantSounds.ROAR,8,.35f); }
                if(t%120==60) GiantSounds.play(level,at("head"),GiantSounds.WHISPER,6,.5f);
            }
            case SLAP -> {
                if(t==20) GiantSounds.play(level,aim(),GiantSounds.WIND,5,.6f);
                if(t>=SLAP_HIT-2 && t<=SLAP_HIT+1) blow("palm|finger|arm",1.6,16,1.6);
                if(t==SLAP_HIT) crash(level,at("palm"),7,14,26,sea,new Vec3(0,-4,0));
                if(t>66) rest(rage);
            }
            case CLAP -> {
                if(t==CLAP_HIT) {
                    var c=at("palm").lerp(position().add(ahead().scale(16)),.5);
                    GiantSounds.play(level,c,GiantSounds.BOOM,9,.6f);
                    Fx.send(level,Fx.Kind.SHOCK,c,Vec3.ZERO,34,0xbfd0e8,18);
                    Fx.send(level,Fx.Kind.SHAKE,c,1.5);
                    Fx.send(level,Fx.Kind.RING,new Vec3(c.x,sea,c.z),Vec3.ZERO,50,0xffffff,50);
                    burst(c,24,10,3.2);
                    for(var s:Ships.near(level,new AABB(c,c).inflate(28))) Ships.push(s,Ships.centre(s).add(0,3,0),Ships.centre(s).subtract(position()).multiply(1,0,1).normalize().scale(6).add(0,1,0));
                }
                if(t>70) rest(rage);
            }
            case POUR -> {
                if(t==34) GiantSounds.play(level,at("water"),GiantSounds.BREATH,6,.5f);
                if(t==POUR_HIT) {
                    var from=at("water");
                    var to=ship!=null?foe.position().lerp(goal,.4):foe.position();
                    Fx.send(level,Fx.Kind.JET,from,to.subtract(from),3.4,0x3a6a9a,34);
                    GiantSounds.play(level,to,GiantSounds.SPLASH,7,.5f);
                    Fx.send(level,Fx.Kind.SPLASH,to,Vec3.ZERO,7,0xbfe0ff,34);
                    burst(to,8,7,1.5);
                    for(var e:level.getEntitiesOfClass(LivingEntity.class,new AABB(to,to).inflate(9))) e.clearFire();
                    if(ship!=null) { Ships.pour(level,ship,pours>0?.16:.10); Ships.push(ship,to,new Vec3(0,-2.4,0)); }
                }
                if(t>92) { if(--pours>0) act(POUR); else rest(rage); }
            }
            case STARE -> {
                if(t==20) { GiantSounds.play(level,at("head"),GiantSounds.HUM,8,.4f); }
                if(t>24 && t%10==0) for(var p:level.players()) {
                    if(!fair(p) || p.distanceToSqr(this)>70*70) continue;
                    p.addEffect(new MobEffectInstance(MobEffects.DARKNESS,80,0,true,false));
                    var to=at("eye").subtract(p.getEyePosition()).normalize();
                    if(to.dot(p.getLookAngle())>.9) { p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,30,3,true,false)); p.hurt(wrath(),force(3)); }
                }
                if(t>110) rest(rage);
            }
            case SCOOP -> {
                // Water in, water out, water in.
                if(t%18==0) { var p=at("water"); Fx.send(level,Fx.Kind.SPRAY,p,new Vec3(0,-.3,0),2.4,0xbfe0ff,20); GiantSounds.play(level,p,GiantSounds.SPLASH,3,.8f); }
                if(t>240) { act(BOW); tell(level,"message.sableseas.breu.bow"); }
            }
            case BOW -> {
                wantSpeed=0;
                if(t==70) { loot(level,"secret",foe.position().add(0,6,0),foe); GiantSounds.play(level,at("head"),GiantSounds.BELL,7,.5f); }
                if(t>130) { wantY=sea-90; climb=.3; }
                if(t>420) discard();
            }
            default -> act(LURK);
        }
    }
    private void crash(ServerLevel level,Vec3 at,double r,double damage,double hull,double sea,Vec3 push) {
        GiantSounds.play(level,at,GiantSounds.CRASH,8,.5f);
        Fx.send(level,Fx.Kind.SHAKE,at,1.4);
        if(at.y<sea+5) { Fx.send(level,Fx.Kind.SPLASH,new Vec3(at.x,sea,at.z),Vec3.ZERO,r*1.5,0xffffff,42); Fx.send(level,Fx.Kind.RING,new Vec3(at.x,sea,at.z),Vec3.ZERO,r*5,0xffffff,60); }
        wash(at,Math.min(13,r*1.4));
        burst(at,r,damage,1.8);
        for(var s:Ships.near(level,new AABB(at,at).inflate(r))) if(Ships.smash(level,s,at,3.2,hull,this)>0) { Ships.push(s,at,push); Fx.send(level,Fx.Kind.DEBRIS,at,new Vec3(0,1,0),2.6,0x9a7650,34); }
    }
    private void choose(ServerSubLevel ship,boolean rage) {
        int n=round++;
        act(n%5==4?STARE:n%4==2?CLAP:ship!=null && n%2==1?POUR:SLAP);
    }
    private void rest(boolean rage) { act(RISE); }
    @Override protected double born() { return 58; }
}
