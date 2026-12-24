package com.toin.piratesableseas.giants.creature;

import static com.toin.piratesableseas.giants.anim.RayAnim.*;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.anim.RayAnim;
import com.toin.piratesableseas.giants.body.*;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

/** Arraia-Véu. It leaps for joy and stays up longer than it should. Whoever is on its back flies along, and steers. */
public final class Arraia extends Giant {
    private int rest=900,air,called;
    public Arraia(EntityType<? extends Giant> type,Level level,Kind kind) {
        super(type,level,kind,new RayAnim());
        width=16; cruise=3.4; draft=13; turnMost=1.5f; thrust=.02; climb=.3;
    }
    @Override protected double weight() { return 9000; }
    @Override protected double ram() { return .3; }
    @Override protected float pace() { return .05f+m.speed*.2f; }
    @Override protected float deadRoll() { return 12; }
    @Override public int blood() { return 0x5a2a6a; }
    @Override protected float soft(Body.Hunk h,DamageSource by,float amount) { return h.weak()?1.8f:h.part.startsWith("veil")?.4f:1; }
    @Override protected void think() {
        var level=(ServerLevel)level();
        double sea=sea();
        int t=t();
        rest--;
        if(called>0) called--;
        var p=rider();
        switch(act()) {
            case SWIM -> {
                if(p!=null) swim(p.getYRot(),p.isShiftKeyDown()?.12:.55,sea-1.6); else { roam(.32); if(rest<60) wantY=sea-9; }
                if(pain>18) { pain=0; rest=0; wantYaw+=90+dice.nextInt(180); }
                if(called>0 && called<180) rest=Math.min(rest,0);
                if(rest<=0 && speed>.28 && Waters.depth(level,getX(),getZ())>=draft) {
                    act(LEAP);
                    GiantSounds.play(level,position(),GiantSounds.SONG,7,1.5f);
                    Fx.send(level,Fx.Kind.SPLASH,new Vec3(getX(),sea,getZ()),Vec3.ZERO,13,0xffffff,44);
                    Fx.send(level,Fx.Kind.RING,new Vec3(getX(),sea,getZ()),Vec3.ZERO,34,0xffffff,60);
                }
            }
            case LEAP -> { wantSpeed=1.05; speed=Math.max(speed,.6); climb=.95; wantY=sea+30; if(t>34) { act(GLIDE); air=called>0?520:p!=null?380:190; } }
            case GLIDE -> {
                // Comes down a little at a time, and turns where the rider looks.
                air--;
                climb=.2;
                double high=sea+4+Math.max(0,air)*.075;
                swim(p!=null?p.getYRot():wantYaw,.95,p!=null?Math.min(high+8,high-p.getXRot()*.14):high);
                wantRoll=Rig.clamp(m.bend*-16,-24,24);
                if(t%40==0) GiantSounds.play(level,position(),GiantSounds.WIND,4,.8f);
                if(p==null && t%60==20 && called>0) act(LOOP);
                if(air<=0 || getY()<sea+3) {
                    act(SWIM); climb=.3; rest=1300+dice.nextInt(900); wantRoll=0; called=0;
                    Fx.send(level,Fx.Kind.SPLASH,new Vec3(getX(),sea,getZ()),Vec3.ZERO,12,0xffffff,44);
                    GiantSounds.play(level,position(),GiantSounds.SPLASH,7,.6f);
                    for(var r:riders()) r.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,60));
                }
            }
            case LOOP -> { wantRoll=t*9; if(t>40) { wantRoll=0; m.roll=0; act(GLIDE); } }
            default -> act(SWIM);
        }
        // Whoever jumps off in the air floats down.
        if(act()==GLIDE && tickCount%5==0) for(var r:riders()) r.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,120,0,true,false));
    }
    /** A goat horn is an invitation. */
    @Override protected void sensed(Holder<GameEvent> what,Vec3 at) {
        if(!what.is(GameEvent.INSTRUMENT_PLAY) || called>0 || act()!=SWIM) return;
        called=240; rest=0;
        for(var p:riders()) p.displayClientMessage(Component.translatable("message.sableseas.arraia.horn"),true);
    }
}
