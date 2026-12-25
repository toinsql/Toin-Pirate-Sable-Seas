package com.toin.piratesableseas.crew;

import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.api.crew.CrewedShip.Role;
import com.toin.piratesableseas.crew.CrewPose.Act;
import com.toin.piratesableseas.giants.Giant;
import java.util.Comparator;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/** Looks for the biggest thing in the sea and picks a fight with it. The captain does the fighting. */
final class MonsterHunt implements ShipHabit {
    record Settings(double range) {
        static final MapCodec<Settings> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
                Codec.doubleRange(16,512).optionalFieldOf("range",180.).forGetter(Settings::range)).apply(i,Settings::new));
    }
    private final CrewShip crew;
    private final Settings rules;
    private Giant prey;
    private long party;

    MonsterHunt(CrewedShip ship,Settings rules) { crew=(CrewShip)ship; this.rules=rules; }

    @Override public boolean think(CrewedShip ship) {
        long now=crew.level.getGameTime();
        if(prey!=null && (prey.isRemoved() || prey.carcass())) {
            if(prey.carcass()) { party=now+220; crew.shout("trophy"); }
            if(crew.quarry!=null && crew.quarry.body==prey) crew.quarry=null;
            prey=null;
        }
        if(now<party && crew.quarry==null) {
            for(var s:crew.stations) if(s instanceof Station.Post p && p.role!=Role.LOOKOUT) p.duty(Act.CHEER,ItemStack.EMPTY,null);
            return false;
        }
        if(party>0) { party=0; for(var s:crew.stations) if(s instanceof Station.Post p) p.rest(); }
        if(crew.quarry!=null) { if(prey!=null && crew.quarry.body==prey) crew.quarry.seen=now; return false; }
        if(now%40>=5) return false;
        prey=crew.level.getEntitiesOfClass(Giant.class,new AABB(crew.position(),crew.position()).inflate(rules.range,60,rules.range),g->g.kind.monster() && !g.carcass())
                .stream().min(Comparator.comparingDouble(g->g.position().distanceToSqr(crew.position()))).orElse(null);
        if(prey==null) return false;
        crew.quarry=new Quarry(crew,null,prey);
        crew.shout("monster");
        return false;
    }
}
