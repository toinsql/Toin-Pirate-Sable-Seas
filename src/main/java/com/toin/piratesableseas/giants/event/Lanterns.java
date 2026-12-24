package com.toin.piratesableseas.giants.event;

import com.toin.piratesableseas.giants.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;

/** Paper lanterns in a line on the water, for those who didn't come back. They go somewhere. Set one of yours among them. */
final class Lanterns extends SeaEvent {
    private Vec3 goal;
    private boolean given,found;
    Lanterns(ServerLevel level,ServerPlayer p) { super(level,p,5200); radius=200; }
    @Override protected SeaMood.Kind mood() { return SeaMood.Kind.LANTERNS; }
    @Override protected boolean begin() {
        goal=place(110,160,10);
        if(goal==null) return false;
        way=goal.subtract(centre).multiply(1,0,1);
        say("lanternas.start");
        return true;
    }
    @Override protected void tick() {
        power=(float)Math.clamp(Math.min(t/160.,(life-t)/160.),0,1);
        if(t%90==0) for(var p:crowd()) GiantSounds.play(level,p.position().add(dice.nextGaussian()*9,1,dice.nextGaussian()*9),GiantSounds.WHISPER,.9f,1.2f);
        if(t%10!=0) return;
        // A light offered to them is never forgotten.
        if(!given) for(var p:crowd()) for(var i:level.getEntitiesOfClass(ItemEntity.class,p.getBoundingBox().inflate(12),i->i.isInWater() && (i.getItem().is(Items.LANTERN) || i.getItem().is(Items.SOUL_LANTERN) || i.getItem().is(net.minecraft.tags.ItemTags.CANDLES)))) {
            given=true;
            i.discard();
            GiantSounds.play(level,i.position(),GiantSounds.CHIME,3,.9f);
            Fx.send(level,Fx.Kind.GLOW,i.position(),Vec3.ZERO,7,0xffd890,60);
            for(var q:crowd()) q.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.sableseas.lanternas.given"),false);
            break;
        }
        if(found) return;
        for(var p:level.players()) if(!p.isSpectator() && Math.hypot(p.getX()-goal.x,p.getZ()-goal.z)<15) {
            found=true;
            life=t+260;
            var at=on(goal.x,goal.z);
            GiantSounds.play(level,at,GiantSounds.SONG,5,1.2f);
            GiantSounds.play(level,at,GiantSounds.CHIME,5,.7f);
            Fx.send(level,Fx.Kind.BEAM,at.add(0,-3,0),new Vec3(0,46,0),4,0xffe2a8,120);
            Fx.send(level,Fx.Kind.RING,at,Vec3.ZERO,26,0xffe2a8,80);
            loot("lanternas",at.add(0,1,0),new Vec3(0,.45,0),.12);
            if(given) loot("lanternas_oferta",at.add(0,1.4,0),new Vec3(0,.5,0),.1);
            for(var q:crowd()) { q.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.sableseas.lanternas.end"),false); q.giveExperiencePoints(90); Feats.give(q,"lanternas"); }
            break;
        }
    }
}
