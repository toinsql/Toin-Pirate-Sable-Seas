package com.toin.piratesableseas.crew;

import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.api.crew.CrewedShip.Role;
import com.toin.piratesableseas.crew.CrewPose.Act;
import com.toin.piratesableseas.navigation.CrewRig;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.particles.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Dares whoever sails by to a race to a buoy. Use any of the crew to accept. */
final class Regatta extends Social {
    record Settings(Manner manner,double distance,double mercy,ResourceLocation prize) {
        static final MapCodec<Settings> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
                Manner.codec(90,12_000).forGetter(Settings::manner),
                Codec.doubleRange(60,1000).optionalFieldOf("distance",190.).forGetter(Settings::distance),
                Codec.doubleRange(0,1).optionalFieldOf("mercy",.5).forGetter(Settings::mercy),
                ResourceLocation.CODEC.optionalFieldOf("prize",ResourceLocation.fromNamespaceAndPath("sableseas","chests/regatta_prize")).forGetter(Settings::prize)).apply(i,Settings::new));
    }
    private static final int COUNT=100;
    private final Settings rules;
    private Vec3 buoy;
    private long begun,dared;
    private double length;

    Regatta(CrewedShip ship,Settings rules) { super(ship,rules.manner,"race"); this.rules=rules; }

    @Override protected double room() { return 7; }
    @Override protected boolean stays() { return buoy==null; }
    @Override protected boolean wants(ServerPlayer player,ServerSubLevel under) { return under!=null && under!=crew.ship && crew.fleet.at(under)==null; }
    @Override protected void arrived() { buoy=null; dared=0; }
    private void say(String order,Object... with) { crew.say(Component.translatable("message.sableseas.crew.order."+order,with)); }

    @Override public boolean talk(CrewedShip ship,Mob mob,Player player,InteractionHand hand) {
        if(!(player instanceof ServerPlayer who) || crew.troubled()) return false;
        if(buoy!=null) return true;
        var under=Social.under(who);
        if(under==null || under==crew.ship) return false;
        if(guest!=who) { if(guest!=null) return false; guest=who; met=crew.level.getGameTime(); arrived(); }
        buoy=course();
        if(buoy==null) { say("noroom"); return true; }
        begun=crew.level.getGameTime()+COUNT;
        length=Math.hypot(buoy.x-crew.position().x,buoy.z-crew.position().z);
        say("ready",Math.round(length),Goods.toward(guest.position(),buoy));
        return true;
    }
    /** Open water all the way for both, and a wind that suits a sailor. */
    private Vec3 course() {
        var from=crew.position();
        var wind=CrewRig.wind(crew.level,crew.anchor);
        double down=Seamanship.heading(wind.x,wind.z),best=-1;
        Vec3 found=null;
        for(double far:new double[]{rules.distance,rules.distance*.7,60}) {
            for(int i=0;i<24;i++) {
                double h=i*15;
                if(crew.fleet.chart.clear(from.x,from.z,h,far+24,Math.max(5,crew.draft()+1))!=Double.POSITIVE_INFINITY) continue;
                double value=Seamanship.sail(h-down)+crew.level.random.nextDouble()*.1;
                if(value<=best) continue;
                best=value;
                found=new Vec3(from.x+Seamanship.x(h)*far,crew.level.getSeaLevel(),from.z+Seamanship.z(h)*far);
            }
            if(found!=null) return found;
        }
        return null;
    }
    private double left(Vec3 at) { return Math.hypot(buoy.x-at.x,buoy.z-at.z); }

    @Override protected boolean serve(long now,double gap) {
        if(buoy==null) {
            gesture(Role.CAPTAIN,Act.WAVE,ItemStack.EMPTY);
            if(dared==0) { dared=now; say("race"); }
            return now-met<900 && guest.position().distanceTo(crew.position())<70;
        }
        mark();
        if(now<begun) {
            // Bows on the buoy, sails shaking.
            crew.course(crew.bearing(buoy),.06,true);
            gesture(Role.CAPTAIN,Act.POINT,ItemStack.EMPTY);
            if((begun-now)%20<5) { tell(Component.literal(String.valueOf((begun-now+19)/20))); note(SoundEvents.NOTE_BLOCK_HAT.value(),1); }
            return true;
        }
        if(now-begun<5) { say("go"); note(SoundEvents.BELL_BLOCK,1.2f); Fireworks.flare(crew.level,crew.position().add(0,6,0),0x40ff60); }
        double mine=left(crew.position()),theirs=left(guest.position());
        if(theirs<13 || mine<13) { finish(theirs<=mine); return false; }
        if(theirs>length+140 || now-begun>6000) { say("quit"); return false; }
        // A captain with manners does not run away from a guest who fell behind.
        double ahead=theirs-mine;
        crew.sailTo(buoy,Math.clamp(1-Math.max(0,ahead-8)*.02*rules.mercy,.35,1));
        if(now%10<5) tell(Component.translatable("message.sableseas.race",Math.round(theirs),
                Component.translatable(ahead>4?"message.sableseas.race.behind":ahead<-4?"message.sableseas.race.ahead":"message.sableseas.race.level",Math.round(Math.abs(ahead)))));
        return true;
    }
    private void tell(Component words) { guest.displayClientMessage(words,true); }
    private void note(SoundEvent sound,float pitch) { crew.level.playSound(null,guest.getX(),guest.getY(),guest.getZ(),sound,SoundSource.NEUTRAL,1.4f,pitch); }
    /** A pillar of colour over the buoy that shows from far away. */
    private void mark() {
        double sea=crew.fleet.surface(buoy.x,buoy.y,buoy.z);
        var red=new DustParticleOptions(new org.joml.Vector3f(1,.25f,.2f),4);
        var white=new DustParticleOptions(new org.joml.Vector3f(1,1,1),4);
        for(var p:crew.level.players()) {
            if(p.distanceToSqr(buoy)>400*400) continue;
            for(int i=0;i<9;i++) crew.level.sendParticles(p,i%2==0?red:white,true,buoy.x,sea+i*1.4,buoy.z,2,.25,.3,.25,0);
            crew.level.sendParticles(p,ParticleTypes.SPLASH,true,buoy.x,sea,buoy.z,8,1.2,.1,1.2,.1);
        }
    }
    private void finish(boolean won) {
        Fireworks.party(crew.level,buoy.add(0,3,0));
        if(!won) { say("lostrace"); note(SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(),.6f); return; }
        say("wonrace");
        for(int i=0;i<3;i++) Fireworks.party(crew.level,guest.position().add(crew.level.random.nextGaussian()*4,4,crew.level.random.nextGaussian()*4));
        note(SoundEvents.PLAYER_LEVELUP,1);
        var prize=Goods.loot(crew.level,rules.prize,guest.position());
        guest.displayClientMessage(Component.translatable("message.sableseas.race.prize",Goods.list(prize)).withStyle(net.minecraft.ChatFormatting.GOLD),false);
        for(var stack:prize) guest.getInventory().placeItemBackInInventory(stack);
    }
    @Override protected void gone() { buoy=null; }
    Vec3 buoy() { return buoy; }
    @Override public String toString() { return buoy==null?guest==null?"procurando":"desafiando":"corrida"; }
}
