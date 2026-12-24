package com.toin.piratesableseas.crew;

import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.toin.piratesableseas.api.crew.*;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import com.toin.piratesableseas.crew.CrewPose.Act;

/** A ship that comes over to a player, does its thing beside them and goes its way. */
abstract class Social implements ShipHabit {
    /** What every visit has in common: how far they notice somebody, how long until the same guest gets another one, and the first words. */
    record Manner(double range,int cooldown,Optional<Component> words) {
        static MapCodec<Manner> codec(double range,int cooldown) {
            return RecordCodecBuilder.mapCodec(i->i.group(
                    Codec.doubleRange(8,512).optionalFieldOf("range",range).forGetter(Manner::range),
                    Codec.intRange(0,10_000_000).optionalFieldOf("cooldown_ticks",cooldown).forGetter(Manner::cooldown),
                    ComponentSerialization.CODEC.optionalFieldOf("shout").forGetter(Manner::words)).apply(i,Manner::new));
        }
    }
    protected final CrewShip crew;
    protected final Manner manner;
    private final String kind;
    protected ServerPlayer guest;
    private long since,rest;
    /** Game time when they came within reach, 0 on the way there. */
    protected long met;

    protected Social(CrewedShip ship,Manner manner,String kind) { crew=(CrewShip)ship; this.manner=manner; this.kind=kind+"/"+crew.id; }

    /** Blocks of water to leave between the hulls, and how close counts as being there. */
    protected double room() { return 5; }
    protected double reach() { return room()+6; }
    protected boolean wants(ServerPlayer player,ServerSubLevel under) { return true; }
    /** The first moment beside them. */
    protected void arrived() {}
    /** Every five ticks beside them. False when there is nothing left to do. */
    protected abstract boolean serve(long now,double gap);
    /** Whether the ship keeps lying beside the guest by itself. */
    protected boolean stays() { return true; }
    protected void gone() {}

    @Override public boolean think(CrewedShip ship) {
        long now=crew.level.getGameTime();
        if(guest==null) {
            if(now<rest || now%20>=5 || crew.troubled()) return false;
            guest=find(now);
            if(guest==null) return false;
            since=now;
            met=0;
        }
        if(crew.troubled() || guest.isRemoved() || !guest.isAlive() || guest.level()!=crew.level || crew.hostile(guest) || met==0 && now-since>1800) { leave(now); return false; }
        double gap=stays() || met==0?approach():guest.position().distanceTo(crew.position());
        if(met==0 && gap<reach()) { manner.words.ifPresent(crew::say); meet(guest); }
        if(met>0 && !serve(now,gap)) { leave(now); return false; }
        return true;
    }
    /** Beside that player from now on, also when they called over from farther away. */
    protected final void meet(ServerPlayer who) {
        if(guest==who && met>0) return;
        guest=who;
        met=crew.level.getGameTime();
        SeaLedger.of(crew.level).date(kind,who.getUUID(),met);
        arrived();
    }
    private void leave(long now) {
        rest=now+(met>0?400:900);
        gone();
        for(var s:crew.stations) if(s instanceof Station.Post p) p.rest();
        for(var s:crew.sailors) if(s.lent && !s.visiting()) { s.lent=false; s.show(Act.NONE,BlockPos.ZERO); }
        guest=null;
        met=0;
    }
    @Override public void end(CrewedShip ship) { if(guest!=null) leave(crew.level.getGameTime()); }

    private ServerPlayer find(long now) {
        ServerPlayer best=null;
        double close=manner.range;
        var ledger=SeaLedger.of(crew.level);
        for(var player:crew.level.players()) {
            if(player.isSpectator() || !player.isAlive() || crew.hostile(player)) continue;
            double far=Math.hypot(player.getX()-crew.position().x,player.getZ()-crew.position().z);
            if(far>=close || Math.abs(player.getY()-crew.position().y)>40) continue;
            if(ledger.since(kind,player.getUUID(),now)<manner.cooldown*CrewConfig.visits.get()) continue;
            var under=under(player);
            if(under==null && !crew.fleet.chart.water(player.getX(),player.getZ(),1) || !wants(player,under)) continue;
            best=player;
            close=far;
        }
        return best;
    }
    static ServerSubLevel under(ServerPlayer player) { return Sable.HELPER.getTrackingOrVehicleSubLevel(player) instanceof ServerSubLevel s?s:null; }

    /** Beside the guest's ship, or as near as the water allows to somebody who swims, rows or stands on a beach. */
    protected double approach() {
        var under=under(guest);
        if(under==crew.ship) { crew.course(crew.heading(),0,true); return 0; }
        if(under!=null) return crew.alongside(under,room());
        var at=guest.position();
        double back=Seamanship.heading(crew.position().x-at.x,crew.position().z-at.z),half=crew.length()*.5;
        double off=half*.5+room();
        var spot=new Vec3(at.x+Seamanship.x(back)*off,0,at.z+Seamanship.z(back)*off);
        double far=Math.hypot(at.x-crew.position().x,at.z-crew.position().z);
        if(!crew.fleet.chart.water(spot.x,spot.z,crew.draft())) { if(far>40) crew.sailTo(at,.6); else crew.course(crew.heading(),0,true); }
        else crew.pilot.moor(spot,Vec3.ZERO,Seamanship.wrap(back+90),null);
        return Math.max(0,far-half*.5);
    }
    /** Somebody of the crew with free hands, near the guest. */
    protected Mob hand(CrewedShip.Role... roles) {
        for(var role:roles) for(var s:crew.sailors) if(s.role==role && s.ready()) return s.mob;
        return null;
    }
    /** A gesture at every post of that role, towards the guest. */
    protected void gesture(CrewedShip.Role role,Act act,ItemStack tool) {
        for(var s:crew.stations) if(s instanceof Station.Post p && p.role==role) {
            if(act==Act.NONE) p.rest(); else p.duty(act,tool,toward(guest.position()));
        }
    }
    /** A point of the world in the grid of this ship. */
    protected Vec3 toward(Vec3 world) {
        var p=crew.ship.logicalPose().transformPositionInverse(new org.joml.Vector3d(world.x,world.y,world.z));
        return new Vec3(p.x,p.y,p.z);
    }
}
