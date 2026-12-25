package com.toin.piratesableseas.navigation;

import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3d;
import static com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.*;

/** What the NPC crew may touch in the rigging. A piloted ship keeps its cloth and ropes, but not the sail forces. */
public final class CrewRig {
    private static final Set<SubLevel> piloted=Collections.newSetFromMap(new WeakHashMap<>());
    private CrewRig() {}

    public static void pilot(SubLevel ship,boolean held) { if(held) piloted.add(ship); else piloted.remove(ship); }
    public static boolean piloted(SubLevel ship) { return piloted.contains(ship); }

    /** Whether a player is holding that wheel. */
    public static boolean steered(ServerLevel level,BlockPos pos) {
        return level.getBlockEntity(pos) instanceof DeckWheel.Drive wheel && wheel.operator>=0;
    }

    public static boolean winch(BlockEntity entity) { return entity instanceof RigEntity r && r.kind==Rig.SAIL_WINCH; }
    /** The sail at the other end of a winch, or null. */
    public static BlockEntity sail(BlockEntity winch) {
        if(!(winch instanceof RigEntity r) || r.damage>=4) return null;
        var end=SheetTool.endpoint(r);
        return end!=null && end.hasSail?end:null;
    }
    public static boolean canvas(BlockEntity entity) { return entity instanceof RigEntity r && r.hasSail; }
    public static Direction front(BlockEntity sail) { return ((RigEntity)sail).facing(); }
    public static double opening(BlockEntity sail) { return ((RigEntity)sail).opening/60.; }
    public static double condition(BlockEntity sail) { return 1-((RigEntity)sail).damage/4.; }
    /** Degrees between where the yard is told to be and that. */
    public static double slack(BlockEntity sail,double degrees) { var r=(RigEntity)sail; return r.foreAft()?0:Math.abs(r.trimTarget-degrees); }
    /** Hangs from a stay or from the bowsprit, ahead of the masts. */
    public static boolean jib(BlockEntity entity) { return entity instanceof RigEntity r && r.foreAft() && r.kindOfSail().stay; }
    public static double area(BlockEntity sail) { var r=(RigEntity)sail; return r.width*(double)r.height; }

    public static void set(BlockEntity sail,double share) {
        var r=(RigEntity)sail;
        int target=r.damage>=4?0:Math.clamp(Math.round(share*60),0,60);
        if(r.target==target) return;
        r.target=target;
        r.sync();
    }
    /** Sails set along the ship find their own angle. */
    public static void brace(BlockEntity sail,double degrees) {
        var r=(RigEntity)sail;
        if(r.foreAft()) { if(!r.auto) { r.auto=true; r.sync(); } return; }
        int angle=Math.clamp(Math.round(degrees),-75,75);
        if(r.damage>=4 || Math.abs(r.trimTarget-angle)<3) return;
        r.trimTarget=angle;
        r.sync();
    }
    /** All canvas flat against the masts, to stop her and drive her astern, or full again. */
    public static void aback(ServerLevel level,BlockPos sail,boolean on) {
        if(level.getBlockEntity(sail) instanceof RigEntity r && r.hasSail && r.backing!=on) Navigation.order(level,sail,on);
    }

    // ------------------------------------------------------------ the rest of the deck
    /** Parts that somebody can put their hands on. */
    public enum Part { SWEEP, PUMP, BEAKHEAD, NEST, BINNACLE, BOLLARD, DAVIT, BELL }
    /** Which of them this is, or null. */
    public static Part part(BlockEntity entity) {
        return !(entity instanceof RigEntity r) || r.damage>=4?null:switch(r.kind) {
            case SWEEP -> Part.SWEEP;
            case BILGE_PUMP -> Part.PUMP;
            case BEAKHEAD -> Part.BEAKHEAD;
            case CROWS_NEST -> Part.NEST;
            case BINNACLE -> Part.BINNACLE;
            case BOLLARD -> Part.BOLLARD;
            case DAVIT -> Part.DAVIT;
            case SHIP_BELL -> Part.BELL;
            default -> null;
        };
    }
    /** The side it looks to: over the rail for a sweep, the spout for a pump. */
    public static Direction outward(BlockEntity entity) { return ((RigEntity)entity).supportFacing(); }
    /** One tick with hands on one sweep: ahead 1, 0 or -1, turn 1 to starboard or -1 to port. */
    public static void row(ServerLevel level,BlockPos sweep,Direction bow,int ahead,int turn) {
        if(part(level.getBlockEntity(sweep))!=Part.SWEEP) return;
        var r=(RigEntity)level.getBlockEntity(sweep);
        int stroke=Oars.stroke(ahead,turn,r.supportFacing()==bow.getCounterClockWise()?1:-1);
        r.lastOperatorTick=level.getGameTime();
        if(r.stroke==stroke && r.angle==bow.get2DDataValue()) return;
        r.stroke=stroke;
        r.angle=bow.get2DDataValue();
        r.sync();
    }
    /** One tick at the pump, for the hold of any ship its hose reaches. Returns the cells of water thrown out. */
    public static double pump(ServerLevel level,BlockPos pump,SubLevel hold) {
        return part(level.getBlockEntity(pump))!=Part.PUMP || WinchControl.occupied((RigEntity)level.getBlockEntity(pump))?0
                :Fittings.pump(level,(RigEntity)level.getBlockEntity(pump),hold.getUniqueId().toString(),Fittings.HAND,true);
    }
    /** Shows on the binnacle that the wheel looks after itself, and on which heading. */
    public static void course(ServerLevel level,BlockPos binnacle,boolean on,double heading) {
        if(part(level.getBlockEntity(binnacle))!=Part.BINNACLE) return;
        var r=(RigEntity)level.getBlockEntity(binnacle);
        if(r.getBlockState().getValue(Fittings.ON)!=on || on && Math.abs(net.minecraft.util.Mth.wrapDegrees(r.gauge-heading))>4) CourseKeeper.hold(level,r,null,on,heading);
    }
    /** A bollard with no rope on it. */
    public static boolean free(BlockEntity entity) { return part(entity)==Part.BOLLARD && ((RigEntity)entity).moor==null; }
    public static boolean moored(ServerLevel level,BlockPos bollard) { return ShipControls.moored(level,bollard); }
    public static void castOff(ServerLevel level,BlockPos bollard) { ShipControls.castOff(level,bollard); }
    /** A rope from one to the other, as long as they are apart now and a little more. */
    public static boolean moor(ServerLevel level,BlockPos own,BlockPos other) {
        return level.hasChunkAt(other) && ShipControls.moor(level,own,other,Moorings.world(level,own).distance(Moorings.world(level,other))+1);
    }
    /** Puts the boat from those davits in the water, or null when there is none. */
    public static net.minecraft.world.entity.vehicle.Boat lower(ServerLevel level,BlockPos davit) {
        return part(level.getBlockEntity(davit))==Part.DAVIT?Davits.launch(level,(RigEntity)level.getBlockEntity(davit),why->{}):null;
    }
    public static boolean ram(BlockState state) { return state.is(Rig.RAM.block.get()); }
    /** Hung outside the hull. It would carry a sailor, but nobody has any business there. */
    public static boolean outboard(BlockState state) {
        return state.is(Rig.FENDER.block.get()) || state.is(Rig.SHIP_LANTERN.block.get()) || state.is(Rig.RAM.block.get()) || state.is(Rig.FIGUREHEAD.block.get()) || state.is(Rig.CUTWATER.block.get());
    }
    public static boolean nest(BlockState state) { return state.is(Rig.CROWS_NEST.block.get()); }

    public static void dye(BlockEntity sail,int color,int fabric) {
        var r=(RigEntity)sail;
        r.color=color;
        r.material=fabric;
        r.sync();
    }
    public static void mend(BlockEntity entity) {
        if(!(entity instanceof RigEntity r) || r.damage<=0) return;
        r.damage--;
        RigSounds.play(r,net.minecraft.sounds.SoundEvents.WOOL_PLACE,.86f,1.3f);
        r.sync();
    }
    /** A winch or a cleat that lost its line, with both ends of it back in place. */
    public static boolean loose(BlockEntity entity,net.minecraft.nbt.CompoundTag plan) {
        if(!(entity instanceof RigEntity r) || r.offset!=null || !plan.contains("Line")) return false;
        var end=r.getLevel().getBlockEntity(r.getBlockPos().offset(BlockPos.of(plan.getLong("Line"))));
        return end instanceof RigEntity e && (e.kind.carrier() || e.kind==Rig.MAST_BAND);
    }
    public static int damage(BlockEntity entity) { return entity instanceof RigEntity r?r.damage:0; }

    public static boolean rudder(BlockState state) { return state.is(Rig.RUDDER.block.get()); }
    public static Vector3d wind(Level level,BlockPos pos) {
        var w=Navigation.wind(level,pos);
        return new Vector3d(w.x(),0,w.z());
    }
    /** Planks and logs lost in this battle, for the carpenter. */
    public static Map<BlockPos,BlockState> wreckage(ServerLevel level,SubLevel ship) { return NavalCombat.wreckage(level,ship.getUniqueId()); }

    /** Combat mode, the same that a duel between players starts, and its end. False when somebody else keeps the fight going. */
    public static void engage(ServerLevel level,SubLevel ship) { NavalCombat.engage(level,ship.getUniqueId()); }
    public static boolean settle(ServerLevel level,SubLevel ship) { return NavalCombat.settle(level,ship.getUniqueId()); }
    /** What the rigging tool reads at the wheel: combat, repairs or neither. */
    public static String battle(ServerLevel level,SubLevel ship) { return NavalCombat.watch(level,ship.getUniqueId()); }
    /** Game time of the last hit on that ship, or Long.MIN_VALUE. */
    public static long struck(ServerLevel level,SubLevel ship) { return NavalCombat.struck(level,ship.getUniqueId()); }

    /** Fills the cloth with the wind the crew is making use of. Purely visual, plus the load on the ropes. */
    static void fill(ServerLevel level,List<RigEntity> parts) {
        long now=level.getGameTime();
        if(now%5!=0) return;
        for(var r:parts) {
            if(!r.hasSail) continue;
            var pos=r.getBlockPos();
            var q=getOrientationFor(level,pos);
            var point=localToWorld(level,pos.getCenter());
            if(q==null || point==null) continue;
            var way=getVelocityAtWorldPoint(level,pos,point);
            var dir=r.facing();
            var ahead=q.transform(new Vector3d(dir.getStepX(),0,dir.getStepZ()));
            var flow=wind(level,pos);
            double drive=flow.dot(ahead)*.55-(way==null?0:way.dot(ahead)*.25);
            // Even close to the wind a well braced yard keeps its belly forward.
            float pressure=(float)(Math.clamp(3.2+drive,1.6,9)*r.set());
            r.speed=way==null?0:way.dot(ahead);
            if(Math.abs(pressure-r.pressure)>.5) { r.pressure=pressure; r.sync(); }
        }
    }
}
