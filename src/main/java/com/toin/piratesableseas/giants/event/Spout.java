package com.toin.piratesableseas.giants.event;

import com.toin.piratesableseas.giants.*;
import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.*;

/** Waterspout. It wanders towards ships and tears at what it touches. Sailors used to fire a cannon through it, and here that works. */
final class Spout extends SeaEvent implements SeaEvents.Ears {
    private float will=3;
    private Vec3 drift=Vec3.ZERO;
    private int fading=-1;
    private final Set<Integer> shots=new HashSet<>();
    Spout(ServerLevel level,ServerPlayer p) { super(level,p,1700); radius=150; }
    @Override protected SeaMood.Kind mood() { return SeaMood.Kind.SPOUT; }
    @Override protected boolean begin() {
        var at=place(80,110,8);
        if(at==null) return false;
        centre=at;
        for(var p:level.players()) if(p.distanceToSqr(at)<160*160) p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.sableseas.tromba.start"),true);
        return true;
    }
    @Override protected void tick() {
        power=fading>=0?Math.max(0,1-(t-fading)/60f):Math.min(1,t/140f)*Math.min(1,(life-t)/80f);
        if(fading>=0 && t-fading>60) { stop(); return; }
        // Curves about, but it always ends up where people are.
        var p=target();
        if(t%50==0) {
            var to=p==null?Vec3.ZERO:p.position().subtract(centre).multiply(1,0,1);
            double a=dice.nextDouble()*Math.PI*2;
            drift=new Vec3(Math.cos(a),0,Math.sin(a)).scale(.9).add(to.lengthSqr()<1?Vec3.ZERO:to.normalize()).normalize().scale(.17+.08*dice.nextDouble());
        }
        way=way.lerp(drift,.04);
        var next=centre.add(way);
        if(Waters.depth(level,next.x,next.z)>4) centre=next; else drift=drift.scale(-1);
        centre=new Vec3(centre.x,sea(centre.x,centre.z),centre.z);
        if(t%45==0) GiantSounds.play(level,centre,GiantSounds.WIND,8*power+.1f,.5f);
        if(t%5==0) { double a=dice.nextDouble()*6.28; Fx.send(level,Fx.Kind.SPRAY,centre.add(Math.cos(a)*7,.4,Math.sin(a)*7),new Vec3(-Math.sin(a)*.8,.7,Math.cos(a)*.8),2.6,0xffffff,24); }
        if(t%14==0) Fx.send(level,Fx.Kind.RING,centre,Vec3.ZERO,24,0xffffff,30);
        if(power<.3f) return;
        double reach=34;
        for(var e:level.getEntitiesOfClass(Entity.class,new AABB(centre,centre).inflate(reach,60,reach),e->!(e instanceof Giant) && !e.isPassenger() && !(e instanceof Projectile) && (!(e instanceof LivingEntity l) || fair(l)))) {
            var ship=Ships.under(e);
            if(ship!=null && Ships.covered(level,ship,e)) continue;
            double dx=centre.x-e.getX(),dz=centre.z-e.getZ(),r=Math.max(1,Math.hypot(dx,dz)),h=e.getY()-centre.y;
            if(r>reach || h>62) continue;
            double k=(1-r/reach)*power*(e.onGround() || ship!=null?.5:1)*(e.isShiftKeyDown() && (e.onGround() || ship!=null)?.25:1);
            // In towards the wall of it, round, and up. At the top it lets go.
            double pull=r<5?-.05:.11;
            e.setDeltaMovement(e.getDeltaMovement().scale(.96).add((dx*pull-dz*.16)/r*k,h<48?(r<12?.17:.05)*k:-.02,(dz*pull+dx*.16)/r*k));
            e.hurtMarked=true;
            e.fallDistance=0;
            if(t%20==0 && r<9 && e instanceof LivingEntity l) l.hurt(harm(),force(2));
        }
        if(t%4==0) for(var s:Ships.near(level,new AABB(centre,centre).inflate(reach,30,reach))) {
            var c=Ships.centre(s);
            double dx=centre.x-c.x,dz=centre.z-c.z,r=Math.max(3,Math.hypot(dx,dz)),k=Math.max(0,1-Ships.gap(s,centre)/reach)*power;
            Ships.push(s,c.lerp(centre,.2),new Vec3((dx*.4-dz)/r,.2,(dz*.4+dx)/r).scale(k*1.1));
            if(t%12==0 && Ships.gap(s,centre)<6) {
                var pos=Ships.crown(level,s,dice);
                if(pos==null) continue;
                var at=Ships.out(s,pos,.5);
                var state=level.getBlockState(pos);
                if(at.distanceTo(centre.add(0,at.y-centre.y,0))<16 && GiantsConfig.get(GiantsConfig.hurtShips) && !state.hasBlockEntity() && state.getDestroySpeed(level,pos)>=0 && state.getDestroySpeed(level,pos)<=2.5) {
                    level.destroyBlock(pos,true);
                    Fx.send(level,Fx.Kind.DEBRIS,at,new Vec3(0,1.4,0),1.4,0x9a7650,40);
                    GiantSounds.play(level,at,GiantSounds.CRACK,2,.9f);
                }
            }
        }
        // Cannon balls, fire charges, anything heavy that goes through the column.
        for(var e:level.getEntitiesOfClass(Entity.class,new AABB(centre,centre).inflate(10,70,10),e->e.getClass().getName().startsWith("rbasamoyai.createbigcannons") || e instanceof net.minecraft.world.entity.projectile.AbstractHurtingProjectile || e instanceof net.minecraft.world.entity.projectile.FireworkRocketEntity)) if(shots.add(e.getId())) wound(e instanceof net.minecraft.world.entity.projectile.FireworkRocketEntity?.8f:1.6f,e.position());
    }
    @Override public void blast(Vec3 at,double much) { if(Math.hypot(at.x-centre.x,at.z-centre.z)<12+much) wound((float)(much*.45),at); }
    private void wound(float by,Vec3 at) {
        if(fading>=0) return;
        will-=by;
        Fx.send(level,Fx.Kind.SHOCK,at,Vec3.ZERO,10,0xe8f6ff,16);
        GiantSounds.play(level,at,GiantSounds.TEAR,6,.5f);
        if(will>0) { for(var p:crowd()) p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.sableseas.tromba.hit"),true); return; }
        fading=t;
        GiantSounds.play(level,centre,GiantSounds.CRASH,10,.5f);
        Fx.send(level,Fx.Kind.SPLASH,centre,Vec3.ZERO,24,0xffffff,60);
        for(var p:crowd()) { p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.sableseas.tromba.gone"),true); p.giveExperiencePoints(70); Feats.give(p,"tromba"); }
        // Everything it had picked up comes down.
        for(int i=0;i<10;i++) { double a=dice.nextDouble()*6.28,r=dice.nextDouble()*22; loot("tromba",centre.add(Math.cos(a)*r,38+dice.nextDouble()*20,Math.sin(a)*r),Vec3.ZERO,.2); }
    }
}
