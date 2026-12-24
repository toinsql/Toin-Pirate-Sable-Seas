package com.toin.piratesableseas.giants.event;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.creature.Creatures;
import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;

/** A shoal that shines like coins. Fish in it, swim through it, or just stand under what jumps aboard. Hungry things follow it. */
final class Shoal extends SeaEvent {
    private final Map<UUID,Integer> touched=new HashMap<>();
    private final List<Entity> fish=new ArrayList<>();
    private int left=26;
    private Vec3 drift=Vec3.ZERO;
    Shoal(ServerLevel level,ServerPlayer p) { super(level,p,2600); radius=24; }
    @Override protected SeaMood.Kind mood() { return SeaMood.Kind.SHOAL; }
    @Override protected boolean begin() {
        var at=place(26,44,7);
        if(at==null) return false;
        centre=at;
        for(int i=0;i<14;i++) {
            var f=dice.nextInt(3)==0?EntityType.SALMON.create(level):EntityType.TROPICAL_FISH.create(level);
            f.moveTo(at.x+dice.nextGaussian()*7,at.y-2-dice.nextDouble()*3,at.z+dice.nextGaussian()*7,0,0);
            if(f instanceof TropicalFish q) { var gold=new net.minecraft.nbt.CompoundTag(); gold.putInt(TropicalFish.BUCKET_VARIANT_TAG,0x04040000|1<<8); q.loadFromBucketTag(gold); q.setFromBucket(false); }
            level.addFreshEntity(f);
            fish.add(f);
        }
        for(var p:level.players()) if(p.distanceToSqr(at)<100*100) p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.sableseas.cardume.start"),true);
        return true;
    }
    @Override protected void tick() {
        if(t%80==0) { double a=dice.nextDouble()*6.28; drift=new Vec3(Math.cos(a),0,Math.sin(a)).scale(.05); var p=target(); if(p!=null && p.position().distanceTo(centre)>38) drift=p.position().subtract(centre).multiply(1,0,1).normalize().scale(.12); }
        var next=centre.add(drift);
        if(Waters.depth(level,next.x,next.z)>4) centre=on(next.x,next.z);
        if(t%8==0) for(var f:fish) if(f.isAlive()) { var d=centre.subtract(f.position()); if(d.horizontalDistance()>10) f.setDeltaMovement(f.getDeltaMovement().add(d.multiply(1,0,1).normalize().scale(.10))); }
        // Swimming through it.
        for(var p:level.players()) if(p.isInWater() && p.position().distanceTo(centre)<13 && p.getDeltaMovement().horizontalDistance()>.03 && t-touched.getOrDefault(p.getUUID(),-99)>26 && left>0) {
            touched.put(p.getUUID(),t);
            left--;
            loot("cardume_toque",p.position().add(p.getLookAngle().scale(1.6)).add(0,.4,0),Vec3.ZERO,.04);
            Fx.send(level,Fx.Kind.SPARKS,p.position().add(0,1,0),Vec3.ZERO,1.4,0xffd24a,20);
            GiantSounds.play(level,p.position(),GiantSounds.CHIME,1.2f,1.6f);
        }
        // Some overshoot and land on deck.
        if(t%46==0) for(var s:Ships.near(level,new AABB(centre,centre).inflate(26,20,26))) {
            var pos=Ships.crown(level,s,dice);
            if(pos==null || left<=0) continue;
            left--;
            var to=Ships.out(s,pos,1.2);
            var from=on(centre.x+dice.nextGaussian()*6,centre.z+dice.nextGaussian()*6);
            var d=to.subtract(from);
            double time=30;
            loot("cardume",from.add(0,.6,0),new Vec3(d.x/time*1.25,.02*time+d.y/time,d.z/time*1.25),.01);
            Fx.send(level,Fx.Kind.SPRAY,from,new Vec3(0,.7,0),1.6,0xffe9a0,20);
        }
        if(t==1100 && dice.nextInt(100)<45 && Giants.in(level).size()<GiantsConfig.get(GiantsConfig.limit)) { var at=place(50,80,16); if(at!=null) Giants.spawn(level,Creatures.TUBARAO,at,(float)(dice.nextDouble()*360),false); }
        if(left<=0) life=Math.min(life,t+100);
    }
    /** A line in the water over the shoal brings up more than fish. */
    static void fished(ItemFishedEvent event) {
        if(!(event.getEntity().level() instanceof ServerLevel level)) return;
        for(var e:SeaEvents.in(level)) if(e instanceof Shoal s && event.getHookEntity().position().distanceTo(s.centre)<18) {
            var at=event.getHookEntity().position();
            s.loot("cardume_linha",at.add(0,.4,0),event.getEntity().position().subtract(at).scale(.1).add(0,.25,0),.02);
            Fx.send(level,Fx.Kind.SPARKS,at,Vec3.ZERO,1.6,0xffd24a,20);
        }
    }
    @Override protected void end() { for(var f:fish) if(f.isAlive()) f.discard(); }
}
