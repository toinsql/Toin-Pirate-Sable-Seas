package com.toin.piratesableseas.giants.event;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.creature.Creatures;
import net.minecraft.server.level.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;

/** The whole sea lights up from below, from one horizon to the other. Sailors wrote about it for centuries. It heals. */
final class MilkySea extends SeaEvent {
    MilkySea(ServerLevel level,ServerPlayer p) { super(level,p,4200); radius=260; }
    @Override protected SeaMood.Kind mood() { return SeaMood.Kind.MILK; }
    @Override protected boolean begin() { say("leite.start"); return true; }
    @Override protected void tick() {
        follow(2);
        power=(float)Math.clamp(Math.min(t/200.,(life-t)/200.),0,1);
        if(level.isDay()) stop();
        if(t%30==0) for(var p:crowd()) if(p.isInWater()) {
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION,70,0,true,true));
            p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,260,0,true,false));
            p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,100,0,true,false));
        }
        // Whatever moves in it draws light behind.
        if(t%3==0) for(var e:level.getEntitiesOfClass(Entity.class,new AABB(centre,centre).inflate(80,20,80),e->e.isInWater() && e.getDeltaMovement().horizontalDistanceSqr()>.002)) Fx.send(level,Fx.Kind.GLOW,on(e.getX(),e.getZ()),Vec3.ZERO,1.6,0x9ffff0,26);
        // They come up to feed.
        if(t==260 && Giants.in(level).size()<GiantsConfig.get(GiantsConfig.limit)) for(int i=0;i<2;i++) { var at=place(45,80,16); if(at!=null) Giants.spawn(level,Creatures.MEDUSA,at,dice.nextFloat()*360,false); }
        if(t==200 || t==1400) for(int i=0;i<6;i++) { var at=place(8,26,6); if(at==null) continue; var q=EntityType.GLOW_SQUID.create(level); q.moveTo(at.x,at.y-3,at.z,0,0); level.addFreshEntity(q); }
        if(t%240==120) GiantSounds.play(level,centre,GiantSounds.SONG,3,1.5f);
    }
}
