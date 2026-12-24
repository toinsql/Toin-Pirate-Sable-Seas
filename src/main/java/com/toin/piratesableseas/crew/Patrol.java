package com.toin.piratesableseas.crew;

import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.toin.piratesableseas.api.crew.*;

/** Answers red flares: sails there with everything set and deals with whoever is to blame. */
final class Patrol implements ShipHabit {
    record Settings(double range) {
        static final MapCodec<Settings> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
                Codec.doubleRange(16,2048).optionalFieldOf("range",400.).forGetter(Settings::range)).apply(i,Settings::new));
    }
    private final CrewShip crew;
    private final Settings rules;
    private CrewFleet.Call answered;

    Patrol(CrewedShip ship,Settings rules) { crew=(CrewShip)ship; this.rules=rules; }

    @Override public boolean think(CrewedShip ship) {
        var call=crew.fleet.call;
        long now=crew.level.getGameTime();
        if(call==null || crew.quarry!=null || now-call.time()>1600 || now<call.time()) { answered=null; return false; }
        double far=call.at().distanceTo(crew.position());
        if(far>rules.range) return false;
        if(answered==null) crew.shout("coming");
        if(answered==null || !answered.foe().equals(call.foe())) crew.remember(call.foe());
        answered=call;
        if(far<34) return false;
        crew.sailTo(call.at(),1);
        return true;
    }
}
