package com.toin.piratesableseas.crew;

import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.giants.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.Vec3;

/** Steers straight into whoever the captain hates and goes up with everything aboard. */
final class FireShip implements ShipHabit {
    record Settings(double power,double fuse) {
        static final MapCodec<Settings> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
                Codec.doubleRange(0,12).optionalFieldOf("power",3.).forGetter(Settings::power),
                Codec.doubleRange(0,32).optionalFieldOf("fuse_range",5.).forGetter(Settings::fuse)).apply(i,Settings::new));
    }
    private final CrewShip crew;
    private final Settings rules;
    private long lit;

    FireShip(CrewedShip ship,Settings rules) { crew=(CrewShip)ship; this.rules=rules; }

    @Override public boolean think(CrewedShip ship) {
        var q=crew.quarry;
        long now=crew.level.getGameTime();
        if(lit>0) {
            if(q!=null) crew.course(Seamanship.heading(q.at.x-crew.position().x,q.at.z-crew.position().z),1,false);
            if(now-lit>=30) blow();
            return true;
        }
        if(q==null || !CrewConfig.ramming.get()) return false;
        crew.mood(CrewedShip.Mood.CHASE);
        double range=q.range(),dx=q.at.x-crew.position().x,dz=q.at.z-crew.position().z;
        double t=Seamanship.intercept(dx,dz,q.way.x,q.way.z,Math.max(3,crew.speedLimit()));
        double lead=Double.isFinite(t)?Math.min(t,14):4;
        double heading=Seamanship.heading(dx+q.way.x*lead,dz+q.way.z*lead);
        // The last stretch is taken without a thought for the hull.
        if(range>70) crew.sailTo(new Vec3(q.at.x+q.way.x*lead,0,q.at.z+q.way.z*lead),1); else crew.course(heading,1,range>34);
        double touch=crew.length()*.5+rules.fuse+(q.ship==null?0:half(q));
        if(range<touch) {
            lit=now;
            crew.shout("ram");
            crew.level.playSound(null,crew.position().x,crew.position().y,crew.position().z,SoundEvents.TNT_PRIMED,SoundSource.HOSTILE,3,.7f);
            for(var s:crew.sailors) if(s.mob instanceof Creeper c) c.ignite();
        }
        return true;
    }
    private static double half(Quarry q) { var b=q.ship.boundingBox(); return Math.min(b.maxX()-b.minX(),b.maxZ()-b.minZ())*.5; }
    @Override public void tick(CrewedShip ship) {
        if(crew.quarry==null && lit==0 || crew.level.getGameTime()%(lit>0?1:4)!=0) return;
        var at=Sailor.world(crew.ship,new Vec3(crew.anchor.getX()+.5,crew.anchor.getY()+2,crew.anchor.getZ()+.5));
        crew.level.sendParticles(lit>0?ParticleTypes.LAVA:ParticleTypes.CAMPFIRE_COSY_SMOKE,at.x,at.y+1,at.z,lit>0?6:1,1.6,.6,1.6,.02);
        if(lit>0) crew.level.sendParticles(ParticleTypes.FLAME,at.x,at.y+1,at.z,14,2,.7,2,.05);
    }
    private void blow() {
        lit=0;
        var q=crew.quarry;
        var at=crew.position().add(Seamanship.x(crew.heading())*crew.length()*.4,1,Seamanship.z(crew.heading())*crew.length()*.4);
        var by=crew.sailors.isEmpty()?null:crew.sailors.getFirst().mob;
        // The blow lands on the first planks of theirs on the way to the middle of the ship, a little under water.
        if(q!=null && q.ship!=null && !q.ship.isRemoved()) {
            var heart=new Vec3(q.at.x,crew.fleet.surface(q.at.x,q.at.y,q.at.z)-.6,q.at.z);
            var side=new Vec3(at.x,heart.y,at.z);
            for(double t=0;t<=.85;t+=.07) {
                var p=side.lerp(heart,t);
                if(p.distanceTo(side)>rules.power*3) break;
                if(Ships.smash(crew.level,q.ship,p,Math.min(3.4,rules.power),rules.power*9,by)==0) continue;
                Ships.push(q.ship,p,heart.subtract(side).normalize().scale(rules.power*.8).add(0,.8,0));
                Fx.send(crew.level,Fx.Kind.DEBRIS,p,new Vec3(0,1,0),2.8,0x9a7650,40);
                break;
            }
        }
        crew.level.explode(by,at.x,at.y,at.z,(float)rules.power,false,Level.ExplosionInteraction.MOB);
        crew.level.explode(by,crew.position().x,crew.position().y+1,crew.position().z,(float)rules.power,crew.level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING),Level.ExplosionInteraction.MOB);
        Ships.smash(crew.level,crew.ship,crew.position(),rules.power+2,1.6,null);
    }
}
