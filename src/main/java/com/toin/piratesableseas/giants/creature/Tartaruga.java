package com.toin.piratesableseas.giants.creature;

import static com.toin.piratesableseas.giants.anim.TurtleAnim.*;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.anim.TurtleAnim;
import com.toin.piratesableseas.giants.body.Body;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** Tartaruga-Ilha. An island with opinions. Feed it and it takes you where you look; wake it up with a sword and it dives. */
public final class Tartaruga extends Giant {
    private int friend,sulk,offered;
    public Tartaruga(EntityType<? extends Giant> type,Level level,Kind kind) {
        super(type,level,kind,new TurtleAnim());
        width=28; cruise=-1.2; draft=14; turnMost=.7f; thrust=.01; climb=.1;
    }
    @Override protected double weight() { return 90000; }
    @Override protected double ram() { return .35; }
    @Override protected float pace() { return .035f+m.speed*.22f; }
    @Override protected float deadRoll() { return 7; }
    @Override protected double deadDepth() { return .5; }
    @Override public float shine() { return .35f; }
    @Override protected float soft(Body.Hunk h,DamageSource by,float amount) { return h.armor() || h.part.startsWith("shell")?act()==TUCK?.08f:.25f:h.weak()?1.7f:act()==TUCK?.4f:1; }
    @Override protected InteractionResult touched(Player player,InteractionHand hand,Body.Hunk h,Vec3 at) {
        var stack=player.getItemInHand(hand);
        boolean food=stack.is(Items.KELP) || stack.is(Items.SEAGRASS) || stack.is(Items.MELON_SLICE) || stack.is(Items.SEA_PICKLE);
        boolean altar=h.part.startsWith("ruin") && (stack.is(Items.GOLD_INGOT) || stack.is(Items.EMERALD));
        if(!food && !altar) return InteractionResult.PASS;
        if(level() instanceof ServerLevel level) {
            if(food) {
                stack.consume(1,player);
                friend=Math.min(24000,friend+(stack.is(Items.MELON_SLICE)?6000:2400));
                sulk=0;
                if(act()!=CALL) act(CALL);
                GiantSounds.play(level,at("head"),GiantSounds.SONG,6,.55f);
                for(var p:riders()) { p.displayClientMessage(Component.translatable("message.sableseas.tartaruga.friend"),true); com.toin.piratesableseas.giants.Feats.give(p,"amigo_tartaruga"); }
                player.displayClientMessage(Component.translatable("message.sableseas.tartaruga.friend"),true);
            } else if(tickCount>=offered) {
                // The stones on its back are older than any map.
                stack.consume(1,player);
                offered=tickCount+24000;
                loot(level,"secret",at,player);
                for(var p:riders()) { p.addEffect(new MobEffectInstance(MobEffects.LUCK,12000,1)); p.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE,6000)); p.addEffect(new MobEffectInstance(MobEffects.REGENERATION,400)); }
                Fx.send(level,Fx.Kind.GLOW,at,Vec3.ZERO,7,0x7dffb0,60);
                Fx.send(level,Fx.Kind.JET,at,new Vec3(0,40,0),1.4,0x9dffc8,60);
                GiantSounds.play(level,at,GiantSounds.CHIME,5,.7f);
            } else return InteractionResult.PASS;
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    @Override protected void think() {
        var level=(ServerLevel)level();
        double sea=sea();
        int t=t();
        if(friend>0) friend--;
        if(sulk>0) sulk--;
        switch(act()) {
            case SWIM -> {
                var p=rider();
                if(friend>0 && p!=null) {
                    swim(p.getYRot(),p.isShiftKeyDown()?0:.46,Double.NaN);
                    if(tickCount%200==0) GiantSounds.play(level,position(),GiantSounds.SPLASH,3,.6f);
                } else roam(.13);
                if(pain>24) { pain=0; friend=0; act(riders().isEmpty()?TUCK:SHAKE); GiantSounds.play(level,at("head"),GiantSounds.GROWL,7,.45f); return; }
                if(tickCount%20==0) for(var e:level.getEntitiesOfClass(LivingEntity.class,new AABB(at("head"),at("head")).inflate(11),x->x instanceof Enemy && !(x instanceof Giant) && x.isAlive())) { setTarget(e); act(CHOMP); return; }
                if(dice.nextInt(3000)==0) { act(CALL); GiantSounds.play(level,at("head"),GiantSounds.SONG,7,.5f); }
            }
            case CALL -> { wantSpeed=.05; if(t>140) act(SWIM); }
            case CHOMP -> {
                var e=getTarget();
                if(e!=null && t<10) wantYaw=(float)headingTo(e.position());
                if(t==13) { GiantSounds.play(level,at("head"),GiantSounds.CLANG,5,.5f); burst(at("jaw"),7,30,.8); setTarget(null); }
                if(t>34) act(SWIM);
            }
            case SHAKE -> {
                wantSpeed=0;
                if(t==14) { GiantSounds.play(level,position(),GiantSounds.CRASH,6,.6f); Fx.send(level,Fx.Kind.SHAKE,position(),1.2); }
                if(t>10 && t<48 && t%9==0) for(var p:riders()) if(!p.isShiftKeyDown()) fling(p,new Vec3(dice.nextGaussian()*.4,.8,dice.nextGaussian()*.4),.8);
                if(t>64) { act(DIVE); sulk=700; }
            }
            case DIVE -> {
                wantSpeed=.3; wantY=sea-26; climb=.16;
                if(t%12==0) Fx.send(level,Fx.Kind.BUBBLES,position().add(0,8,0),new Vec3(0,.2,0),12,0xffffff,50);
                if(sulk<=0) { climb=.1; act(SWIM); }
            }
            case TUCK -> { wantSpeed=0; if(pain>50) { act(DIVE); sulk=700; } else if(t>200) act(SWIM); }
            default -> act(SWIM);
        }
    }
    @Override public void heard(net.minecraft.sounds.SoundEvent sound,Vec3 at,float volume) {}
    @Override protected double born() { return -1; }
}
