package com.toin.piratesableseas.crew;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.api.crew.CrewedShip.Role;
import com.toin.piratesableseas.crew.CrewPose.Act;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.Vec3;

/** Knows where something lies on the bottom, sails ahead and waits when nobody follows. */
final class Guide extends Social {
    record Settings(Manner manner,List<String> structures,int reach) {
        static final MapCodec<Settings> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
                Manner.codec(64,24_000).forGetter(Settings::manner),
                Codec.STRING.listOf().optionalFieldOf("structures",List.of("#minecraft:shipwreck","#minecraft:ocean_ruin")).forGetter(Settings::structures),
                Codec.intRange(1,64).optionalFieldOf("reach_chunks",32).forGetter(Settings::reach)).apply(i,Settings::new));
    }
    private final Settings rules;
    private Vec3 goal;
    private long called,there;

    Guide(CrewedShip ship,Settings rules) { super(ship,rules.manner,"guide"); this.rules=rules; }

    @Override protected double room() { return 6; }
    @Override protected boolean stays() { return goal==null; }
    @Override protected void arrived() {
        there=0;
        goal=search();
        called=met;
        if(goal==null) crew.shout("nothing"); else crew.shout("guide");
    }
    private Vec3 search() {
        var registry=crew.level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var wanted=new ArrayList<Holder<Structure>>();
        for(var name:rules.structures) {
            var id=ResourceLocation.tryParse(name.startsWith("#")?name.substring(1):name);
            if(id==null) continue;
            if(name.startsWith("#")) registry.getTag(TagKey.create(Registries.STRUCTURE,id)).ifPresent(tag->tag.forEach(wanted::add));
            else registry.getHolder(ResourceKey.create(Registries.STRUCTURE,id)).ifPresent(wanted::add);
        }
        if(wanted.isEmpty()) return null;
        Pair<BlockPos,Holder<Structure>> found=crew.level.getChunkSource().getGenerator()
                .findNearestMapStructure(crew.level,HolderSet.direct(wanted),BlockPos.containing(crew.position()),rules.reach,false);
        if(found==null) return null;
        var at=found.getFirst();
        return new Vec3(at.getX()+8,crew.level.getSeaLevel(),at.getZ()+8);
    }
    @Override protected boolean serve(long now,double gap) {
        if(goal==null) { gesture(Role.CAPTAIN,Act.WAVE,ItemStack.EMPTY); return now-met<100; }
        double far=Math.hypot(goal.x-crew.position().x,goal.z-crew.position().z),behind=guest.position().distanceTo(crew.position());
        if(there>0 || far<26 || crew.pilot.blocked && far<70) {
            if(there==0) { there=now; crew.shout("arrived"); Goods.loot(crew.level,ResourceLocation.fromNamespaceAndPath("sableseas","chests/canoe"),crew.position()).stream().limit(1).forEach(gift->{ var mob=hand(Role.CAPTAIN,Role.HELMSMAN); if(mob!=null) Goods.toss(crew.level,mob,guest.position().add(0,1,0),gift); }); }
            crew.course(crew.heading(),0,true);
            gesture(Role.CAPTAIN,Act.POINT,ItemStack.EMPTY);
            // Bubbles over the spot, for whoever dives.
            for(int i=0;i<3;i++) crew.level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP,goal.x+crew.level.random.nextGaussian()*2,crew.level.getSeaLevel()-1-i*2,goal.z+crew.level.random.nextGaussian()*2,4,.4,.8,.4,.02);
            return now-there<900 && behind<90;
        }
        if(now-met>16_000 || behind>260) return false;
        boolean lost=behind>52;
        gesture(Role.CAPTAIN,Act.WAVE,ItemStack.EMPTY);
        if(lost && now-called>300) { called=now; crew.shout("wait"); }
        if(lost) crew.course(Seamanship.heading(goal.x-crew.position().x,goal.z-crew.position().z),0,true);
        else crew.sailTo(goal,behind<24?1:.62);
        return true;
    }
    @Override protected void gone() { goal=null; }
}
