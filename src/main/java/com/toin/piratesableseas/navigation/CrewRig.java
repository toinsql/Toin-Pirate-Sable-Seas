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
    public static double angle(BlockEntity sail) { return ((RigEntity)sail).trimTarget; }
    public static double area(BlockEntity sail) { var r=(RigEntity)sail; return r.width*(double)r.height; }

    public static void set(BlockEntity sail,double share) {
        var r=(RigEntity)sail;
        int target=r.damage>=4?0:Math.clamp(Math.round(share*60),0,60);
        if(r.target==target) return;
        r.target=target;
        r.sync();
    }
    public static void brace(BlockEntity sail,double degrees) {
        var r=(RigEntity)sail;
        int angle=Math.clamp(Math.round(degrees),-75,75);
        if(r.damage>=4 || Math.abs(r.trimTarget-angle)<3) return;
        r.trimTarget=angle;
        r.sync();
    }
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
            float pressure=(float)Math.clamp(3.2+drive,1.6,9);
            r.speed=way==null?0:way.dot(ahead);
            if(Math.abs(pressure-r.pressure)>.5) { r.pressure=pressure; r.sync(); }
        }
    }
}
