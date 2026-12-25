package com.toin.piratesableseas.crew;

import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.api.crew.CrewedShip.Role;
import com.toin.piratesableseas.crew.CrewPose.Act;
import com.toin.piratesableseas.navigation.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;

/** Hangs its pump hose in a sinking ship, plugs the holes and, when asked, tows her toward home. */
final class Salvage extends Medics {
    record Settings(Manner manner,double pace) {
        static final MapCodec<Settings> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
                Manner.codec(150,3_000).forGetter(Settings::manner),
                Codec.doubleRange(.1,1).optionalFieldOf("towing_speed",.7).forGetter(Settings::pace)).apply(i,Settings::new));
    }
    private final Settings rules;
    private boolean asked,gift;
    private long waiting;
    /** The last thing they said. */
    private String word="";
    /** On the way with a ship in tow. */
    private Vec3 goal;
    private BlockPos own;
    private long since;

    Salvage(CrewedShip ship,Settings rules) {
        super(ship,new Medics.Settings(rules.manner,ResourceLocation.withDefaultNamespace("healing"),true),"salvage");
        this.rules=rules;
    }
    @Override protected boolean nurse(long now) { return false; }
    @Override protected boolean stays() { return goal==null; }
    @Override protected boolean wants(ServerPlayer player,ServerSubLevel under) { return under!=null && under!=crew.ship && (!leaks(under).isEmpty() || water(under)>.04); }
    @Override protected void arrived() { super.arrived(); asked=gift=false; waiting=0; }

    @Override protected boolean serve(long now,double gap) {
        var pump=crew.pump();
        if(goal!=null) return tow(now);
        // The hose reaches as soon as she lies alongside.
        if(pump!=null) pump.hose=patient!=null && !patient.isRemoved() && gap<9 && water(patient)>.0005?patient:null;
        return super.serve(now,gap);
    }
    @Override protected boolean after(long now) {
        if(patient==null || patient.isRemoved()) return false;
        if(waiting==0) { waiting=now; say("dry"); }
        gesture(Role.CAPTAIN,Act.WAVE,ItemStack.EMPTY);
        if(asked) { asked=false; begin(now); }
        return goal!=null || now-waiting<700;
    }
    private void say(String order) { word=order; crew.say(Component.translatable("message.sableseas.crew.order."+order)); }

    // ------------------------------------------------------------ towing
    @Override public boolean talk(CrewedShip ship,Mob mob,Player player,InteractionHand hand) {
        if(!(player instanceof ServerPlayer who) || crew.troubled()) return false;
        var under=Social.under(who);
        if(goal!=null) { if(who==guest) finish("harbour"); return true; }
        if(guest!=null && guest!=who) return false;
        // Called over without a leak: everybody may ask for a tow.
        if(guest==null && (under==null || under==crew.ship)) return false;
        meet(who);
        if(patient==null && under!=null && under!=crew.ship) patient=under;
        asked=true;
        return true;
    }
    private static BlockPos bollard(CrewShip crew,ServerSubLevel ship,Vec3 toward) {
        BlockPos best=null;
        double close=Double.MAX_VALUE;
        for(var holder:ship.getPlot().getLoadedChunks()) for(var entity:holder.getChunk().getBlockEntities().values()) {
            if(!CrewRig.free(entity)) continue;
            double far=Sailor.world(ship,entity.getBlockPos().getCenter()).distanceToSqr(toward);
            if(far<close) { close=far; best=entity.getBlockPos().immutable(); }
        }
        return best;
    }
    private void begin(long now) {
        var home=guest.getRespawnPosition()!=null && guest.getRespawnDimension()==crew.level.dimension()?guest.getRespawnPosition():crew.level.getSharedSpawnPos();
        var to=new Vec3(home.getX()+.5,crew.level.getSeaLevel(),home.getZ()+.5);
        if(Math.hypot(to.x-crew.position().x,to.z-crew.position().z)<70) { say("home"); return; }
        crew.towing(true);
        if(bollard(crew,patient,crew.position())==null) {
            var mob=hand(Role.CAPTAIN,Role.HELMSMAN,Role.SAILOR);
            if(!gift && mob!=null) { gift=true; Goods.toss(crew.level,mob,guest.position().add(0,1,0),new ItemStack(Rig.BOLLARD.block.get())); }
            waiting=now;
            crew.towing(false);
            say("nocleat");
            return;
        }
        goal=to;
        since=now;
        own=null;
        say("tow");
    }
    private boolean tow(long now) {
        if(patient==null || patient.isRemoved()) { finish(null); return false; }
        var p=patient.logicalPose().position();
        var her=new Vec3(p.x(),p.y(),p.z());
        gesture(Role.CAPTAIN,Act.POINT,ItemStack.EMPTY);
        if(own==null) {
            // Stern to the end where her bollard is, then the rope goes across.
            var hers=bollard(crew,patient,her.add((goal.x-her.x)*9,0,(goal.z-her.z)*9));
            if(hers==null || now-since>1800) { finish("ropegone"); return false; }
            var ring=Sailor.world(patient,hers.getCenter());
            double out=Math.hypot(ring.x-her.x,ring.z-her.z);
            double way=out>2?Seamanship.heading(ring.x-her.x,ring.z-her.z):Seamanship.heading(goal.x-her.x,goal.z-her.z);
            double fx=Seamanship.x(way),fz=Seamanship.z(way),half=crew.length()*.5,off=Math.max(out+half+4,reach(patient)*.5+half+2);
            double dx=crew.position().x-her.x,dz=crew.position().z-her.z,along=dx*fx+dz*fz,side=dz*fx-dx*fz;
            // Around her, not through her.
            boolean clear=along>off-6;
            double aside=clear?0:Math.copySign(Math.max(13,Math.abs(side)),side),ahead=clear?off:Math.min(off,along+14);
            crew.pilot.moor(new Vec3(her.x+fx*ahead-fz*aside,0,her.z+fz*ahead+fx*aside),Vec3.ZERO,way,null);
            if(now%10>=5 || Math.hypot(dx-fx*off,dz-fz*off)>7) return true;
            var mine=bollard(crew,crew.ship,ring);
            if(mine==null || !CrewRig.moor(crew.level,mine,hers)) return true;
            own=mine;
            since=now;
            return true;
        }
        if(!CrewRig.moored(crew.level,own)) { own=null; finish("ropegone"); return false; }
        double far=Math.hypot(goal.x-crew.position().x,goal.z-crew.position().z);
        boolean shoal=crew.fleet.chart.known(crew.position().x,crew.position().z) && !crew.fleet.chart.water(crew.position().x+Seamanship.x(crew.heading())*24,crew.position().z+Seamanship.z(crew.heading())*24,crew.draft()+2);
        if(far<45 || far<220 && (shoal || crew.pilot.blocked) || now-since>24_000) { finish("harbour"); return false; }
        crew.sailTo(goal,rules.pace);
        return true;
    }
    private static double reach(ServerSubLevel ship) {
        var box=ship.getPlot().getBoundingBox();
        return Math.max(box.maxX()-box.minX(),box.maxZ()-box.minZ())+1;
    }
    private void finish(String word) {
        if(word!=null) say(word);
        if(own!=null) CrewRig.castOff(crew.level,own);
        own=null;
        goal=null;
        crew.towing(false);
    }
    @Override protected void gone() {
        var pump=crew.pump();
        if(pump!=null) pump.hose=null;
        if(goal!=null) finish(null);
        super.gone();
    }
    @Override public String toString() { return (goal==null?patient==null?"procurando":"socorrendo":own==null?"passando o cabo":"rebocando")+" "+word; }
}
