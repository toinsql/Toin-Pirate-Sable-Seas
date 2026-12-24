package com.toin.piratesableseas.giants.creature;

import static com.toin.piratesableseas.giants.anim.PufferAnim.*;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.anim.PufferAnim;
import com.toin.piratesableseas.giants.body.*;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Baiacu-Balão. Scare it and it fills up and floats away with whoever is on its back. Prick it and it leaves like a rocket. */
public final class Baiacu extends Giant {
    private int nerves;
    private double drift;
    public Baiacu(EntityType<? extends Giant> type,Level level,Kind kind) {
        super(type,level,kind,new PufferAnim());
        width=15; cruise=4; draft=12; turnMost=2; thrust=.02; climb=.14;
    }
    @Override protected double weight() { return 3500; }
    @Override protected double ram() { return .5; }
    @Override protected float pace() { return .09f+m.speed*.5f; }
    @Override protected float deadRoll() { return 0; }
    @Override protected float soft(Body.Hunk h,DamageSource by,float amount) { return h.weak()?1.6f:h.armor()?.4f:act()==FLOAT || act()==PUFF?1.4f:.9f; }
    @Override protected void hurtAt(Body.Hunk h,Vec3 at,DamageSource by,float took) {
        if((act()==FLOAT || act()==PUFF && t()>40) && by.getDirectEntity() instanceof AbstractArrow) prick();
        else if(act()==SWIM) nerves=0;
    }
    @Override protected void battered(Strike.Found hit,Vec3 shot,double mass) { if(act()==FLOAT) prick(); }
    private void prick() {
        var level=(ServerLevel)level();
        act(BLOW);
        thrown=true;
        way=ahead().scale(1.2).add(0,.35,0);
        GiantSounds.play(level,position(),GiantSounds.SNEEZE,7,1.6f);
    }
    @Override protected void think() {
        var level=(ServerLevel)level();
        double sea=sea();
        int t=t();
        switch(act()) {
            case SWIM -> {
                roam(.2);
                if(nerves>0) nerves--;
                if(tickCount%5==0 && nerves<=0) {
                    boolean scare=pain>0 || !riders().isEmpty() && riders().stream().anyMatch(p->!p.isShiftKeyDown());
                    if(scare) { act(PUFF); GiantSounds.play(level,position(),GiantSounds.GULP,6,1.5f); }
                }
            }
            case PUFF -> {
                wantSpeed=.04; wantY=sea+2;
                if(t==20 || t==40) GiantSounds.play(level,position(),GiantSounds.BREATH,5,1.6f);
                if(t>10) prickle();
                if(t>58) { act(FLOAT); drift=dice.nextDouble()*360; Fx.send(level,Fx.Kind.SPLASH,new Vec3(getX(),sea,getZ()),Vec3.ZERO,12,0xffffff,40); }
            }
            case FLOAT -> {
                climb=.12;
                drift+=Math.sin(tickCount*.01)*.4;
                swim(drift,.14,sea+34);
                prickle();
                if(t>(riders().isEmpty()?420:900)) prick();
            }
            case BLOW -> {
                // Out of control, all over the sky.
                if(t<70) {
                    double a=Math.toRadians(m.yaw);
                    m.yaw=Rig.wrap(m.yaw+(float)Math.sin(t*.35+getId())*14);
                    way=way.scale(.96).add(-Math.sin(a)*.07,.045+Math.sin(t*.5)*.05,Math.cos(a)*.07);
                    if(t%2==0) Fx.send(level,Fx.Kind.SPRAY,position().add(ahead().scale(-9)),ahead().scale(-.8),2.4,0xffffff,14);
                    if(t%12==0) GiantSounds.play(level,position(),GiantSounds.SNEEZE,4,1.9f);
                }
                if(getY()<sea-1 && way.y<0 && t>20) {
                    thrown=false; climb=.14; nerves=1200; speed=.2; act(SWIM);
                    Fx.send(level,Fx.Kind.SPLASH,new Vec3(getX(),sea,getZ()),Vec3.ZERO,13,0xffffff,44);
                    GiantSounds.play(level,position(),GiantSounds.CRASH,6,1.1f);
                    burst(position(),10,6,1.5);
                }
            }
            default -> act(SWIM);
        }
    }
    private void prickle() {
        if(tickCount%12!=0) return;
        var own=part("spine");
        for(var e:level().getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(.5),this::fair)) {
            var c=e.getBoundingBox().getCenter();
            for(int i=0;i<own.length;i++) if(own[i] && solid.reach(i)>0 && solid.distance(i,c.x,c.y,c.z)<.55) {
                e.hurt(wrath(),force(3));
                e.addEffect(new MobEffectInstance(MobEffects.POISON,60));
                break;
            }
        }
    }
    @Override protected void fell(ServerLevel level,DamageSource by) {
        if(m.mem==null || m.mem[0]<.5) return;
        Fx.send(level,Fx.Kind.SHOCK,position(),Vec3.ZERO,18,0xfff0b8,16);
        GiantSounds.play(level,position(),GiantSounds.BOOM,7,1.5f);
        burst(position(),12,10,2.4);
    }
}
