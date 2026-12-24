package com.toin.piratesableseas.giants.creature;

import static com.toin.piratesableseas.giants.anim.JellyAnim.*;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.anim.JellyAnim;
import com.toin.piratesableseas.giants.body.Body;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** Medusa-Lanterna. From above, a trampoline full of lamps. From below, thirty metres of regret. A bell makes it sing back. */
public final class Medusa extends Giant {
    private int bounced,rung,sang;
    public Medusa(EntityType<? extends Giant> type,Level level,Kind kind) {
        super(type,level,kind,new JellyAnim());
        width=11; cruise=7.6; draft=14; turnMost=.6f; thrust=.006; climb=.1;
        bounced=0;
    }
    @Override protected double weight() { return 2500; }
    @Override protected double ram() { return 0; }
    @Override protected float pace() { return .085f; }
    @Override protected float deadRoll() { return 10; }
    @Override protected double deadDepth() { return 7.8; }
    @Override public float glow() { return carcass()?.15f:level().isNight()?1.5f:.9f; }
    @Override public int blood() { return 0xc86ae8; }
    @Override protected float soft(Body.Hunk h,DamageSource by,float amount) { return h.weak()?2.2f:by.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)?.5f:.7f; }
    @Override protected void think() {
        var level=(ServerLevel)level();
        double sea=sea();
        roam(.07);
        // Each beat lifts it a little.
        wantY=sea-cruise+JellyAnim.beat(m)*.5;
        if(tickCount%2==0) for(var e:level.getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(1),this::jumper)) {
            int h=Footing.under(solid,e.getBoundingBox());
            if(h<0 || !body.hunks[h].part.equals("bell") || e.isShiftKeyDown() || e.getDeltaMovement().y>.3) continue;
            double up=Math.min(1.9,.95+bouncing(e)*.22);
            e.setDeltaMovement(e.getDeltaMovement().x*1.15,up,e.getDeltaMovement().z*1.15);
            e.hurtMarked=true;
            e.resetFallDistance();
            phase(phase()+1);
            Fx.send(level,Fx.Kind.RING,e.position(),Vec3.ZERO,4,0xff9ae8,14);
            GiantSounds.play(level,e.position(),GiantSounds.CHIME,2,.8f+.12f*Math.min(8,streak));
        }
        if(tickCount%10==0) sting(level);
        if(act()==STING && t()>60) act(DRIFT);
        if(rung>0 && --rung==0) sing(level);
    }
    private int streak,last,who;
    /** Bounces in a row go higher. */
    private int bouncing(LivingEntity e) {
        streak=who==e.getId() && tickCount-last<70?streak+1:0;
        who=e.getId();
        last=tickCount;
        return streak;
    }
    private boolean jumper(LivingEntity e) { return !(e instanceof Giant) && e.isAlive() && !e.isSpectator(); }
    private void sting(ServerLevel level) {
        var own=part("lace|thread");
        for(var e:level.getEntitiesOfClass(LivingEntity.class,getBoundingBox(),this::fair)) {
            var c=e.getBoundingBox().getCenter();
            if(c.y>getY()-1) continue;
            for(int i=0;i<own.length;i++) if(own[i] && solid.reach(i)>0 && solid.distance(i,c.x,c.y,c.z)<.8) {
                e.hurt(wrath(),force(4));
                e.addEffect(new MobEffectInstance(MobEffects.POISON,100));
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,60,1));
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING,200));
                Fx.send(level,Fx.Kind.SPARKS,c,Vec3.ZERO,.8,0xff9ae8,14);
                GiantSounds.play(level,c,GiantSounds.ZAP,1.5f,1.6f);
                if(act()!=STING) act(STING);
                break;
            }
        }
    }
    @Override public void heard(SoundEvent sound,Vec3 at,float volume) {
        if(rung<=0 && tickCount>sang && (sound==SoundEvents.BELL_BLOCK || sound==SoundEvents.AMETHYST_BLOCK_CHIME || sound.getLocation().getPath().contains("ship_bell")) && at.distanceTo(position())<60) rung=30;
    }
    /** Three notes and a halo for everybody in reach. */
    private void sing(ServerLevel level) {
        sang=tickCount+1200;
        phase(phase()+1);
        GiantSounds.play(level,position(),GiantSounds.CHIME,6,.5f);
        GiantSounds.play(level,position(),GiantSounds.SONG,5,1.8f);
        Fx.send(level,Fx.Kind.SHOCK,position().add(0,6,0),Vec3.ZERO,34,0xffb0f0,40);
        for(var p:level.players()) if(p.distanceToSqr(this)<40*40) {
            p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,3600));
            p.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER,3600));
        }
        loot(level,"secret",position().add(0,10,0),level.getNearestPlayer(this,40));
    }
    @Override public void shimmer() {
        if(m.mem!=null && phase()!=bounced) { bounced=phase(); m.mem[1]+=.34f; }
    }
    @Override protected double born() { return 7; }
}
