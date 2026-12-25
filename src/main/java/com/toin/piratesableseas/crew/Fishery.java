package com.toin.piratesableseas.crew;

import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.api.crew.CrewedShip.Role;
import com.toin.piratesableseas.crew.CrewPose.Act;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;

/** Stops on a good spot, puts every sailor at the rail with a rod and really fills the barrels. */
final class Fishery implements ShipHabit {
    record Settings(int work,int rest,List<ResourceLocation> fish) {
        static final MapCodec<Settings> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
                Codec.intRange(100,72_000).optionalFieldOf("work_ticks",1200).forGetter(Settings::work),
                Codec.intRange(0,72_000).optionalFieldOf("rest_ticks",900).forGetter(Settings::rest),
                ResourceLocation.CODEC.listOf().optionalFieldOf("catch",List.of(ResourceLocation.withDefaultNamespace("cod"),
                        ResourceLocation.withDefaultNamespace("salmon"))).forGetter(Settings::fish)).apply(i,Settings::new));
    }
    private final CrewShip crew;
    private final Settings rules;
    private boolean fishing;
    private long turn;

    Fishery(CrewedShip ship,Settings rules) { crew=(CrewShip)ship; this.rules=rules; turn=crew.level.getGameTime()+200+crew.level.random.nextInt(400); }

    @Override public boolean think(CrewedShip ship) {
        long now=crew.level.getGameTime();
        if(crew.troubled()) { stop(now); return false; }
        if(now>=turn) {
            if(fishing) stop(now);
            else if(crew.fleet.chart.water(crew.position().x,crew.position().z,crew.draft()+1)) {
                fishing=true;
                turn=now+rules.work;
                crew.shout("nets");
            }
        }
        if(!fishing) return false;
        crew.course(crew.heading(),0,true);
        for(var s:crew.stations) if(s instanceof Station.Post p && p.role==Role.SAILOR) line(p);
        return true;
    }
    private void stop(long now) {
        if(!fishing) return;
        fishing=false;
        turn=now+rules.rest;
        for(var s:crew.stations) if(s instanceof Station.Post p && p.role==Role.SAILOR) p.rest();
        if(!crew.troubled()) crew.shout("reel");
    }
    private void line(Station.Post post) {
        var random=crew.level.random;
        // Away from the middle of the ship, over the closer rail.
        var right=Vec3.atLowerCornerOf(crew.bow.getClockWise().getNormal());
        var box=crew.ship.getPlot().getBoundingBox();
        var middle=new Vec3((box.minX()+box.maxX()+1)*.5,post.stand.y,(box.minZ()+box.maxZ()+1)*.5);
        double side=post.stand.subtract(middle).dot(right);
        var out=right.scale(side>=0?1:-1);
        post.duty(Act.FISH,new ItemStack(Items.FISHING_ROD),post.stand.add(out.scale(4)));
        if(!post.manned()) return;
        var float_=Sailor.world(crew.ship,post.stand.add(out.scale(4.5)));
        double sea=crew.fleet.surface(float_.x,float_.y,float_.z);
        if(random.nextInt(3)==0) crew.level.sendParticles(ParticleTypes.FISHING,float_.x,sea+.1,float_.z,2,.12,0,.12,0);
        if(random.nextInt(46)!=0) return;
        var item=rules.fish.isEmpty()?Items.COD:BuiltInRegistries.ITEM.get(rules.fish.get(random.nextInt(rules.fish.size())));
        var fish=new ItemStack(item);
        crew.level.sendParticles(ParticleTypes.SPLASH,float_.x,sea+.1,float_.z,24,.3,.1,.3,.2);
        crew.level.playSound(null,float_.x,sea,float_.z,SoundEvents.FISHING_BOBBER_SPLASH,SoundSource.NEUTRAL,.6f,.8f+random.nextFloat()*.4f);
        post.worker.swing();
        var near=crew.level.getNearestPlayer(post.worker.mob,9);
        // Whoever comes by gets one too.
        if(near!=null && !crew.hostile(near) && random.nextInt(2)==0) { Goods.toss(crew.level,post.worker.mob,near.position().add(0,1,0),fish); return; }
        Goods.stow(crew.level,Goods.holds(crew.level,crew.ship),fish);
    }
    @Override public void end(CrewedShip ship) { stop(crew.level.getGameTime()); }
}
