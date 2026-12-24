package com.toin.piratesableseas.crew;

import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.api.crew.CrewedShip.Role;
import com.toin.piratesableseas.crew.CrewPose.Act;
import java.util.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;

/** A shop that comes to its customers, lies still while they look around and leaves when they have gone. */
final class Stall extends Social {
    record Settings(Manner manner,int stay,List<MerchantOffer> trades) {
        static final MapCodec<Settings> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
                Manner.codec(80,12_000).forGetter(Settings::manner),
                Codec.intRange(100,72_000).optionalFieldOf("stay_ticks",2000).forGetter(Settings::stay),
                MerchantOffer.CODEC.listOf().optionalFieldOf("trades",List.of()).forGetter(Settings::trades)).apply(i,Settings::new));
    }
    private final Settings rules;
    private final Set<UUID> ready=new HashSet<>();
    private long stocked;

    Stall(CrewedShip ship,Settings rules) { super(ship,rules.manner,"trade"); this.rules=rules; }

    @Override protected double room() { return 1.8; }
    @Override public boolean think(CrewedShip ship) {
        stock();
        return super.think(ship);
    }
    /** Every trader aboard sells the same goods, fresh once a day. */
    private void stock() {
        long now=crew.level.getGameTime();
        boolean fresh=now-stocked>24_000 || now<stocked;
        if(fresh) stocked=now;
        if(rules.trades.isEmpty()) return;
        for(var s:crew.sailors) if(s.mob instanceof AbstractVillager trader && (s.role==Role.CAPTAIN || s.role==Role.MARINE)
                && trader.getTradingPlayer()==null && (ready.add(s.id) || fresh)) {
            var offers=trader.getOffers();
            offers.clear();
            for(var offer:rules.trades) offers.add(offer.copy());
        }
    }
    private boolean customers() {
        for(var s:crew.sailors) if(s.mob instanceof AbstractVillager trader && trader.getTradingPlayer()!=null) return true;
        return under(guest)==crew.ship;
    }
    @Override protected boolean serve(long now,double gap) {
        boolean busy=customers();
        double far=guest.position().distanceTo(crew.position());
        gesture(Role.CAPTAIN,far<9 || busy?Act.NONE:Act.WAVE,ItemStack.EMPTY);
        return busy || far<44 && now-met<rules.stay;
    }
    @Override public boolean talk(CrewedShip ship,Mob mob,Player player,InteractionHand hand) { stock(); return false; }
}
