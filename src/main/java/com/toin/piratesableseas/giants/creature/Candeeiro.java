package com.toin.piratesableseas.giants.creature;

import static com.toin.piratesableseas.giants.anim.LampAnim.*;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.anim.LampAnim;
import com.toin.piratesableseas.giants.body.Body;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;

/**
 * Candeeiro do Abismo. A lighthouse on the horizon, where no map has one. Shoot the lamp and it goes mad in the dark;
 * put the lamp out with water and it simply falls asleep.
 */
public final class Candeeiro extends Giant {
    private float lamp;
    private int round,side=1;
    private boolean looted;
    @Override protected float[] wear() { return new float[]{lamp,looted?1:0}; }
    @Override protected void wear(float[] kept) { lamp=kept[0]; looted=kept[1]>0; }
    public Candeeiro(EntityType<? extends Giant> type,Level level,Kind kind) {
        super(type,level,kind,new LampAnim());
        width=15; cruise=12; draft=20; turnMost=1.5f; thrust=.03; climb=.3;
        act(LURE);
    }
    private boolean broken() { return (gone()&1L<<5)!=0; }
    @Override protected double weight() { return 24000; }
    @Override protected double ram() { return 1.2; }
    @Override protected BossEvent.BossBarColor colour() { return BossEvent.BossBarColor.YELLOW; }
    @Override public float glow() { return carcass()?.1f:act()==SLEEP?.15f:act()==FLASH?1+1.5f*(float)Math.sin(Math.min(20,m.t)*.15):1; }
    @Override protected float soft(Body.Hunk h,DamageSource by,float amount) {
        if(h.part.equals("lamp") || h.part.equals("cage")) return 1;
        if(act()==SLEEP) return 2.5f;
        return (h.weak()?2:.7f)*(broken()?1.5f:1);
    }
    @Override protected void hurtAt(Body.Hunk h,Vec3 at,DamageSource by,float took) {
        if(act()==SLEEP && t()>20) { act(PANIC); GiantSounds.play((ServerLevel)level(),position(),GiantSounds.SCREECH,8,.6f); }
        if(broken() || !h.part.equals("lamp") && !h.part.equals("cage") || (lamp+=took)<44) return;
        var level=(ServerLevel)level();
        lose(5);
        Fx.send(level,Fx.Kind.BLAST,at,Vec3.ZERO,5,0xffe08a,30);
        Fx.send(level,Fx.Kind.FLASH,at,Vec3.ZERO,.7,0xfff4c8,16);
        GiantSounds.play(level,at,GiantSounds.CRACK,7,1.5f);
        GiantSounds.play(level,position(),GiantSounds.SCREECH,9,.55f);
        loot(level,"lamp",at,by.getEntity());
        act(PANIC);
    }
    @Override protected InteractionResult touched(Player player,InteractionHand hand,Body.Hunk h,Vec3 at) {
        var stack=player.getItemInHand(hand);
        if(stack.is(Items.WATER_BUCKET) && !broken() && (h.part.equals("lamp") || h.part.equals("cage") || h.part.equals("rod"))) {
            if(level() instanceof ServerLevel level) {
                if(!player.isCreative()) player.setItemInHand(hand,new ItemStack(Items.BUCKET));
                Fx.send(level,Fx.Kind.MIST,at,Vec3.ZERO,5,0xf0f4f8,70);
                GiantSounds.play(level,at,GiantSounds.HISS,5,1.6f);
                for(var p:level.players()) if(p.distanceToSqr(this)<70*70) p.displayClientMessage(Component.translatable("message.sableseas.candeeiro.sleep"),true);
                act(SLEEP);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        // Asleep, its mouth is a cellar.
        if(act()==SLEEP && !looted && (h.part.equals("fang") || h.part.equals("jaw") || h.part.equals("head"))) {
            if(level() instanceof ServerLevel level) { looted=true; loot(level,"secret",at,player); GiantSounds.play(level,at,GiantSounds.CHIP,3,.8f); }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override protected void think() {
        var level=(ServerLevel)level();
        double sea=sea();
        int t=t();
        wait--;
        if(act()==SLEEP) { wantSpeed=0; wantY=sea-4; if(t%60==0) GiantSounds.play(level,position(),GiantSounds.BREATH,4,.5f); if(t>900) act(LURE); return; }
        var foe=prey(act()==LURE?170:90);
        if(foe==null) { if(act()!=LURE && !broken()) act(LURE); shineBeam(level); roam(.05); wantY=sea-14; return; }
        var ship=ship(foe);
        Vec3 goal=ship!=null?Ships.centre(ship):foe.position();
        double gap=water(foe,ship),size=ship==null?0:Ships.half(ship);
        boolean rage=getHealth()<getMaxHealth()*.5 || broken();
        switch(act()) {
            case LURE -> {
                shineBeam(level);
                wantSpeed=.04; wantY=sea-14;
                wantYaw=(float)headingTo(goal);
                aim(foe.position());
                if(gap<15 || pain>0) { act(GULP); GiantSounds.play(level,position(),GiantSounds.GROWL,8,.4f); }
            }
            case GULP -> {
                if(t<14) { swim(headingTo(foe.position()),.8,sea-20); climb=.8; aim(foe.position()); }
                else if(t<GULP_HIT+6) { climb=1.1; wantY=sea+4; wantSpeed=.5; wantYaw=(float)headingTo(foe.position()); }
                else { climb=.3; wantY=sea-6; wantSpeed=.1; }
                if(t==16) { Fx.send(level,Fx.Kind.SPLASH,new Vec3(getX(),sea,getZ()),Vec3.ZERO,12,0xffffff,40); GiantSounds.play(level,position(),GiantSounds.ROAR,9,.5f); }
                if(t>=GULP_HIT-3 && t<=GULP_HIT+5) blow("head|jaw|fang",1.4,20,1.6);
                if(t==GULP_HIT) snap(level,at("jaw"),3.2,34,new Vec3(0,5,0));
                if(t>62) next(50);
            }
            case SWIM -> {
                aim(foe.getEyePosition());
                if(wait>0) { circle(goal,20+size,.5,side,sea-8); return; }
                if(gap>12) { swim(headingTo(foe.position()),.6,sea-6); return; }
                int n=round++;
                act(!broken() && n%3==2?FLASH:n%4==3?GULP:BITE);
            }
            case BITE -> {
                wantYaw=(float)headingTo(foe.position());
                wantY=sea-5+Math.clamp((foe.getY()-sea)*.4,0,3);
                if(t<14) wantSpeed=.05; else if(t<24) { wantSpeed=1.1; speed=Math.max(speed,.8); } else wantSpeed=.1;
                if(t==12) GiantSounds.play(level,position(),GiantSounds.GROWL,6,.8f);
                if(t>=BITE_HIT-3 && t<=BITE_HIT+2) blow("head|jaw|fang",1.2,18,1.6);
                if(t==BITE_HIT) snap(level,at("jaw").add(ahead().scale(9)).add(0,3,0),2.8,30,ahead().scale(3));
                if(t>46) next(rage?18:40);
            }
            case FLASH -> {
                wantYaw=(float)headingTo(foe.position()); wantSpeed=0;
                if(t==2) GiantSounds.play(level,at("lamp"),GiantSounds.CHARGE,7,1.4f);
                if(t==20) {
                    var l=at("lamp");
                    Fx.send(level,Fx.Kind.GLOW,l,Vec3.ZERO,40,0xfffbe0,16);
                    GiantSounds.play(level,l,GiantSounds.CHIME,8,.4f);
                    for(var p:level.players()) {
                        if(!fair(p) || p.distanceToSqr(l)>60*60) continue;
                        // Turn your back or hide behind the mast.
                        if(l.subtract(p.getEyePosition()).normalize().dot(p.getLookAngle())<.25) continue;
                        if(level.clip(new ClipContext(p.getEyePosition(),l,ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,p)).getType()!=HitResult.Type.MISS) continue;
                        Fx.send(level,Fx.Kind.FLASH,p.position(),Vec3.ZERO,1,0xfffbe8,60);
                        p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,110,0,true,false));
                        p.hurt(wrath(),force(3));
                    }
                }
                if(t>36) { round++; act(BITE); }
            }
            case PANIC -> {
                if(t%20==0) wantYaw+=(dice.nextFloat()-.5f)*200;
                wantSpeed=.9; wantY=sea-4-3*Math.sin(t*.2);
                if(t%9==0) blow("head|jaw|fang",1.2,9,1.4);
                if(t%30==0) GiantSounds.play(level,position(),GiantSounds.SCREECH,6,.7f);
                if(t>170) next(10);
            }
            default -> act(SWIM);
        }
    }
    /** The false lighthouse: two arms of light that go around, slow enough to be believed. */
    private void shineBeam(ServerLevel level) {
        if(tickCount%2!=0 || broken() || level.isDay() && !level.isRaining()) return;
        var l=at("lamp");
        double a=tickCount*.045;
        for(int i=0;i<2;i++) Fx.send(level,Fx.Kind.BEAM,l,new Vec3(Math.cos(a+i*Math.PI)*64,-3,Math.sin(a+i*Math.PI)*64),1.6,0xffe9a8,3);
        if(tickCount%20==0) Fx.send(level,Fx.Kind.GLOW,l,Vec3.ZERO,9,0xffe08a,24);
    }
    private void snap(ServerLevel level,Vec3 at,double wide,double hull,Vec3 push) {
        GiantSounds.play(level,at,GiantSounds.CLANG,6,.5f);
        Fx.send(level,Fx.Kind.SHAKE,at,1.1);
        for(var s:Ships.near(level,new AABB(at,at).inflate(7))) {
            for(int i=0;i<5;i++) { var p=at.lerp(Ships.centre(s),i*.14); if(Ships.smash(level,s,p,wide,hull,this)>0) { Fx.send(level,Fx.Kind.DEBRIS,p,new Vec3(0,1,0),2.4,0x9a7650,32); Ships.push(s,p,push); break; } }
        }
    }
    private void next(int rest) { act(SWIM); climb=.3; wait=rest; side=dice.nextBoolean()?1:-1; }
    @Override protected double born() { return 14; }
}
