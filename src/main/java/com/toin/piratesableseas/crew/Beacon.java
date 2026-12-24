package com.toin.piratesableseas.crew;

import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.giants.Giants;
import com.toin.piratesableseas.ocean.SeaSwell;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Lies at anchor on a shoal, turns its light at night and warns everybody around of what comes. */
final class Beacon implements ShipHabit {
    record Settings(double range,double depth,Set<String> foes,ResourceLocation supper,int cooldown) {
        static final MapCodec<Settings> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
                Codec.doubleRange(16,512).optionalFieldOf("range",170.).forGetter(Settings::range),
                Codec.doubleRange(4,40).optionalFieldOf("deepest",32.).forGetter(Settings::depth),
                Codec.STRING.listOf().xmap(Set::copyOf,java.util.List::copyOf).optionalFieldOf("foes",Set.of("pirates","thieves","raiders","ghosts")).forGetter(Settings::foes),
                ResourceLocation.CODEC.optionalFieldOf("supper",ResourceLocation.fromNamespaceAndPath("sableseas","chests/lightship_supper")).forGetter(Settings::supper),
                Codec.intRange(0,1_000_000).optionalFieldOf("supper_ticks",24_000).forGetter(Settings::cooldown)).apply(i,Settings::new));
    }
    private final CrewShip crew;
    private final Settings rules;
    private Vec3 shoal;
    private long looked,warned=-10_000;
    private double top=8;

    Beacon(CrewedShip ship,Settings rules) { crew=(CrewShip)ship; this.rules=rules; }

    @Override public boolean think(CrewedShip ship) {
        long now=crew.level.getGameTime();
        if(now%40<5) warn(now);
        if(crew.troubled()) { shoal=null; return false; }
        double depth=crew.fleet.chart.depth(crew.position().x,crew.position().z);
        if(depth>=crew.draft()+2 && depth<=rules.depth) { shoal=null; crew.course(crew.heading(),0,true); return true; }
        if(now-looked>300 || now<looked) { looked=now; shoal=search(); }
        if(shoal==null) return false;
        crew.sailTo(shoal,.6);
        return true;
    }
    /** The closest water where the anchor reaches the ground. */
    private Vec3 search() {
        var at=crew.position();
        for(double far=16;far<=200;far+=16) for(int i=0;i<16;i++) {
            double x=at.x+Seamanship.x(i*22.5)*far,z=at.z+Seamanship.z(i*22.5)*far;
            int d=crew.fleet.chart.depth(x,z);
            if(d>=crew.draft()+4 && d<=rules.depth-4) return new Vec3(x,0,z);
        }
        return null;
    }

    private void warn(long now) {
        if(now-warned<900 && now>=warned) return;
        String what=null;
        Vec3 where=null;
        double close=rules.range;
        for(var g:Giants.in(crew.level)) {
            double far=g.position().distanceTo(crew.position());
            if(!g.kind.monster() || g.carcass() || far>=close) continue;
            close=far; what="monster"; where=g.position();
        }
        if(what==null) for(var s:SeaSwell.in(crew.level)) {
            double far=Math.hypot(s.x()-crew.position().x,s.z()-crew.position().z);
            if(s.wall() || Math.abs(s.height())<1.5 || far>=close || now>=s.start()+s.life()) continue;
            close=far; what="whirl"; where=new Vec3(s.x(),0,s.z());
        }
        if(what==null) for(var other:crew.fleet.ships()) {
            double far=other.position().distanceTo(crew.position());
            if(other==crew || !other.active() || other.resting() || !rules.foes.contains(other.faction()) || far>=close) continue;
            close=far; what="pirates"; where=other.position();
        }
        if(what==null || crew.level.getNearestPlayer(crew.position().x,crew.position().y,crew.position().z,rules.range,false)==null) return;
        warned=now;
        crew.house.toll();
        Fireworks.flare(crew.level,crew.position().add(0,8,0),what.equals("pirates")?0xff3020:0xffc020);
        crew.say(Component.translatable("message.sableseas.beacon."+what,Goods.toward(crew.position(),where),Math.round(close)));
    }

    /** One arm of light that goes round, from the lantern at the top of the mast. */
    @Override public void tick(CrewedShip ship) {
        long now=crew.level.getGameTime();
        if(now%2!=0 || !crew.level.isNight() && !crew.level.isThundering() || crew.resting() || crew.sailors.isEmpty()) return;
        if(now%200==0 || lamp==null) lamp=lamp();
        if(lamp==null) return;
        var from=Sailor.world(crew.ship,lamp.getCenter());
        var glow=new DustParticleOptions(new org.joml.Vector3f(1,.93f,.7f),3.2f);
        double turn=now*2.6;
        for(var p:crew.level.players()) {
            if(p.distanceToSqr(from)>260*260) continue;
            for(int i=2;i<=13;i++) {
                double far=i*3.4;
                crew.level.sendParticles(p,glow,true,from.x+Seamanship.x(turn)*far,from.y-far*.05,from.z+Seamanship.z(turn)*far,1,.05*i*.6,.04*i,.05*i*.6,0);
            }
        }
    }
    private BlockPos lamp;
    /** The highest light aboard. */
    private BlockPos lamp() {
        BlockPos best=null;
        for(var entity:crew.machines()) {
            var state=entity.getBlockState();
            if(state.getLightEmission(crew.level,entity.getBlockPos())>=12 && (best==null || entity.getBlockPos().getY()>best.getY())) best=entity.getBlockPos().immutable();
        }
        return best;
    }

    /** Something hot for whoever knocks. */
    @Override public boolean talk(CrewedShip ship,Mob mob,Player player,InteractionHand hand) {
        if(!(player instanceof ServerPlayer who) || crew.troubled()) return false;
        var ledger=SeaLedger.of(crew.level);
        long now=crew.level.getGameTime();
        if(ledger.since("beacon/"+crew.id,who.getUUID(),now)<rules.cooldown) { crew.say(Component.translatable("message.sableseas.beacon.calm")); return true; }
        ledger.date("beacon/"+crew.id,who.getUUID(),now);
        crew.say(Component.translatable("message.sableseas.beacon.supper"));
        for(var stack:Goods.loot(crew.level,rules.supper,who.position())) Goods.toss(crew.level,mob,who.position().add(0,1,0),stack);
        return true;
    }
    @Override public String toString() { return shoal==null?"parado":"indo pro raso"; }
}
