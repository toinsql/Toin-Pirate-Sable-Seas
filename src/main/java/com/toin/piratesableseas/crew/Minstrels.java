package com.toin.piratesableseas.crew;

import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.api.crew.CrewedShip.Role;
import com.toin.piratesableseas.crew.CrewPose.Act;
import java.util.*;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.*;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.*;

/** Plays beside a ship for a while: a band, dancers, fireworks after dark and good spirits for everybody in earshot. */
final class Minstrels extends Social {
    record Settings(Manner manner,int play,List<ResourceLocation> effects,boolean fireworks) {
        static final MapCodec<Settings> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
                Manner.codec(110,18_000).forGetter(Settings::manner),
                Codec.intRange(100,72_000).optionalFieldOf("play_ticks",1500).forGetter(Settings::play),
                ResourceLocation.CODEC.listOf().optionalFieldOf("effects",List.of()).forGetter(Settings::effects),
                Codec.BOOL.optionalFieldOf("fireworks",true).forGetter(Settings::fireworks)).apply(i,Settings::new));
    }
    private static final int QUAVER=3;
    private final Settings rules;
    private boolean ended;

    Minstrels(CrewedShip ship,Settings rules) { super(ship,rules.manner,"perform"); this.rules=rules; }

    @Override protected double room() { return 5; }
    @Override protected void arrived() { ended=false; }
    @Override protected boolean serve(long now,double gap) {
        gesture(Role.MARINE,Act.PLAY,ItemStack.EMPTY);
        gesture(Role.SAILOR,Act.CHEER,ItemStack.EMPTY);
        gesture(Role.CAPTAIN,Act.CHEER,ItemStack.EMPTY);
        for(var s:crew.sailors) if(s.role==Role.SAILOR && s.post instanceof Station.Post && s.arrived()) s.facing+=18;
        if((now-met)%80<5) {
            for(var p:crew.level.players()) if(!p.isSpectator() && !crew.hostile(p) && p.distanceToSqr(crew.position())<30*30)
                for(var id:rules.effects) BuiltInRegistries.MOB_EFFECT.getHolder(id).ifPresent(e->p.addEffect(new MobEffectInstance((Holder<net.minecraft.world.effect.MobEffect>)e,240,0,true,false,true)));
            if(rules.fireworks && crew.level.isNight()) {
                var at=Sailor.world(crew.ship,crew.sailors.getFirst().local);
                Fireworks.party(crew.level,at.add(0,3,0));
            }
        }
        if(now-met>=rules.play && !ended) { ended=true; crew.shout("encore"); }
        return now-met<rules.play+80 && gap<60;
    }
    /** The band keeps time by the tick. */
    @Override public void tick(CrewedShip ship) {
        if(guest==null || met==0 || ended) return;
        long t=crew.level.getGameTime()-met;
        if(t<20 || t%QUAVER!=0) return;
        int q=(int)((t-20)/QUAVER);
        var band=new ArrayList<Mob>();
        for(var s:crew.sailors) if(s.role==Role.MARINE && s.mob!=null && s.ready()) band.add(s.mob);
        if(band.isEmpty()) return;
        float tune=Shanty.tune(q),low=Shanty.bass(q);
        int round=q/Shanty.LENGTH;
        if(tune>0) note(band.getFirst(),round%2==0?SoundEvents.NOTE_BLOCK_FLUTE:SoundEvents.NOTE_BLOCK_BANJO,tune,1.6f,true);
        if(low>0 && band.size()>1) note(band.get(1),SoundEvents.NOTE_BLOCK_BASS,low,1.6f,true);
        if(band.size()>2) {
            int beat=Shanty.beat(q);
            if(beat==2) note(band.get(2),SoundEvents.NOTE_BLOCK_BASEDRUM,1,1.3f,false);
            else if(beat==1) note(band.get(2),SoundEvents.NOTE_BLOCK_SNARE,1.1f,.7f,false);
            else note(band.get(2),SoundEvents.NOTE_BLOCK_HAT,1.3f,.35f,false);
        }
    }
    private void note(Mob from,Holder.Reference<SoundEvent> sound,float pitch,float volume,boolean show) {
        crew.level.playSound(null,from.getX(),from.getY(),from.getZ(),sound.value(),SoundSource.RECORDS,volume,pitch);
        if(show) crew.level.sendParticles(ParticleTypes.NOTE,from.getX(),from.getY()+from.getBbHeight()+.3,from.getZ(),0,pitch/2.,0,0,1);
    }
}
