package com.toin.piratesableseas.navigation;

import com.toin.piratesableseas.flood.ShipFloodManager;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.*;

/**
 * Every sail and every fitting of a ship by code, with no player, camera or keyboard. NPC crews work through this.
 * All of it runs on the server thread, with block positions in plot coordinates. The forces are the same as for a player,
 * so a ship under {@link CrewRig#pilot} keeps her cloth moving but takes no push from it.
 */
public final class ShipControls {
    /** One sail as the crew sees it. */
    public record Sail(BlockPos pos,String name,boolean along,boolean head,int width,int height,double open,double angle,boolean aback,double condition) {}
    /** Kinds of fittings by the id of their block, for {@link #find}. */
    public static final String PUMP="bilge_pump",BELL="ship_bell",NEST="crows_nest",BINNACLE="binnacle",BOLLARD="bollard",DAVIT="davit",SWEEP="sweep",BEAKHEAD="beakhead";
    private ShipControls() {}

    private static List<RigEntity> all(ServerLevel level,SubLevel ship,java.util.function.Predicate<RigEntity> want) {
        var found=new ArrayList<RigEntity>();
        for(var kind:Rig.values()) if(!kind.passive()) for(var r:Navigation.parts(level,kind))
            if(want.test(r) && Sable.HELPER.getContaining(level,r.getBlockPos())==ship) found.add(r);
        found.sort(Comparator.comparing(BlockEntity::getBlockPos));
        return found;
    }
    private static RigEntity rig(ServerLevel level,BlockPos pos) { return level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof RigEntity r?r:null; }
    /** Where the ship has a part of that kind, in plot coordinates. */
    public static List<BlockPos> find(ServerLevel level,SubLevel ship,String kind) {
        return all(level,ship,r->r.kind.name().equalsIgnoreCase(kind)).stream().map(BlockEntity::getBlockPos).toList();
    }

    // Sails

    public static List<Sail> sails(ServerLevel level,SubLevel ship) {
        return all(level,ship,r->r.hasSail).stream().map(r->new Sail(r.getBlockPos(),RigEntity.title(r.cut),r.foreAft(),r.foreAft() && r.kindOfSail().stay,
                r.width,r.height,r.opening/60.,r.angle,r.backing,1-r.damage/4.)).toList();
    }
    /** Share of the canvas to set, from 0 furled to 1 full. The sail runs out or in by itself. */
    public static void canvas(ServerLevel level,BlockPos sail,double share) {
        var r=rig(level,sail);
        if(r==null || !r.hasSail || r.damage>=4) return;
        int target=Math.clamp(Math.round(share*60),0,60);
        if(r.target!=target) { r.target=target; r.sync(); }
    }
    public static void canvas(ServerLevel level,SubLevel ship,double share) { for(var s:sails(level,ship)) canvas(level,s.pos,share); }
    /** Degrees of yard for a square sail, -75 to 75. For a sail set along the ship, how far the sheet lets the boom out, 6 to 80. */
    public static void trim(ServerLevel level,BlockPos sail,double degrees) {
        var r=rig(level,sail);
        if(r==null || !r.hasSail || r.damage>=4) return;
        int angle=(int)Math.round(r.foreAft()?Math.clamp(Math.abs(degrees),ForeAft.CLOSE,ForeAft.LOOSE):Math.clamp(degrees,-75,75));
        if(!r.auto && r.trimTarget==angle || !r.foreAft() && r.trimTarget==angle) return;
        if(r.foreAft()) r.auto=false;
        r.trimTarget=angle;
        r.sync();
    }
    /** Trims every sail for the wind of this moment. Sails set along the ship mind themselves from then on. Once a second is plenty. */
    public static void trimAll(ServerLevel level,SubLevel ship) {
        for(var r:all(level,ship,r->r.hasSail && r.damage<4)) {
            if(r.foreAft()) { if(!r.auto) { r.auto=true; r.sync(); } continue; }
            var w=RigFit.wind(level,r);
            if(Math.hypot(w.x,w.z)<.05) continue;
            double a=Math.toDegrees(Math.atan2(-w.x,w.z));
            if(a>90) a-=180; else if(a<-90) a+=180;
            if(Math.abs(a-r.trimTarget)>3) trim(level,r.getBlockPos(),a);
        }
    }
    /** True lays all canvas aback: the ship stops and then goes astern. False fills it again. Returns how many sails obeyed. */
    public static int astern(ServerLevel level,SubLevel ship,boolean astern) {
        var any=all(level,ship,r->r.hasSail);
        return any.isEmpty()?0:Navigation.order(level,any.getFirst().getBlockPos(),astern);
    }
    /**
     * Hangs a new sail on a yard, mast hoop, stay or bowsprit without a player. cut is the number the Sail Loft writes:
     * 0 square, 1 triangular, 2 buja, 3 trapezoid, 4 free, 5 to 13 the sails set along the ship in the order of {@link ForeAft}, 14 a studding sail.
     * Returns why it does not fit, or null when it hangs.
     */
    public static String hang(ServerLevel level,BlockPos carrier,int cut,int width,int height,int color,net.minecraft.core.Direction bow) {
        var r=rig(level,carrier);
        if(r==null || !r.kind.carrier()) return "Nenhuma verga, aro, estai ou gurupés aqui";
        var stack=new ItemStack(Rig.SAIL.get());
        var t=new net.minecraft.nbt.CompoundTag();
        t.putInt("Cut",cut); t.putInt("Width",width); t.putInt("Height",height); t.putInt("Color",color);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,CustomData.of(t));
        var hand=net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        // Square sails are hung from ahead of the yard, the others from the stern side of their mast.
        var side=ForeAft.is(cut)?bow.getOpposite():bow;
        var local=carrier.getCenter().relative(side,1.5);
        var world=com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.localToWorld(level,local);
        hand.setPos(world==null?local.x:world.x,(world==null?local.y:world.y)-hand.getEyeHeight(),world==null?local.z:world.z);
        int studs=r.stud;
        boolean had=r.hasSail;
        r.interact(hand,stack,new BlockHitResult(carrier.getCenter().relative(side,.5),side,carrier,false));
        return cut==SailingMath.STUD?(r.stud>studs?null:"O cutelo pede uma verga que já tenha vela redonda"):!had && r.hasSail?null:"A vela não coube aqui";
    }

    // Steering

    /** Degrees from north, clockwise, that the wind blows from at that place. A sail pulls best 60 to 130 degrees off it and hardly at all within 35. */
    public static double windFrom(ServerLevel level,BlockPos pos) {
        var w=Navigation.wind(level,pos);
        return net.minecraft.util.Mth.positiveModulo(Math.toDegrees(Math.atan2(-w.x(),w.z())),360);
    }
    /** Degrees from north, clockwise, that the ship points to. Needs a deck wheel, which tells the bow. */
    public static double heading(ServerLevel level,BlockPos deckWheel) {
        return level.getBlockEntity(deckWheel) instanceof DeckWheel.Drive w?CourseKeeper.heading(level,deckWheel,CourseKeeper.ahead(w)):Double.NaN;
    }
    /** One tick at the deck wheel toward a course. Call it every tick. Returns the heading, or NaN while a player holds the wheel. */
    public static double steer(ServerLevel level,BlockPos deckWheel,double course) {
        if(!(level.getBlockEntity(deckWheel) instanceof DeckWheel.Drive w) || w.manned()) return Double.NaN;
        return CourseKeeper.keep(level,w,course);
    }
    /** Leaves the course to the binnacle, which then steers by itself. NaN lets go. */
    public static boolean hold(ServerLevel level,BlockPos binnacle,double course) {
        var r=rig(level,binnacle);
        if(r==null || r.kind!=Rig.BINNACLE) return false;
        var wheel=CourseKeeper.wheel(level,binnacle);
        if(wheel==null) return false;
        CourseKeeper.hold(level,r,wheel,!Double.isNaN(course),Double.isNaN(course)?0:course);
        return true;
    }
    /** One tick at the sweeps: ahead 1, 0 or -1, turn 1 to starboard or -1 to port. Call it every tick while they row. Returns how many pull. */
    public static int row(ServerLevel level,BlockPos sweep,int ahead,int turn) {
        var r=rig(level,sweep);
        return r==null || r.kind!=Rig.SWEEP?0:Oars.row(level,r,Integer.signum(ahead),Integer.signum(turn));
    }

    // Water in the hold

    /** Share of the hold that is under water, 0 to 1. */
    public static double flooded(ServerLevel level,SubLevel ship) { return ShipFloodManager.share(level,ship.getUniqueId().toString()); }
    /** One tick at a bilge pump, as strong as a player's. Call it every tick while the crew pumps. Returns the cells of water thrown out. */
    public static double pump(ServerLevel level,BlockPos pump) {
        var r=rig(level,pump);
        return r==null || r.kind!=Rig.BILGE_PUMP || WinchControl.occupied(r)?0:Fittings.pump(level,r,Fittings.HAND,true);
    }

    // The rest of the deck

    public static void ring(ServerLevel level,BlockPos bell) { var r=rig(level,bell); if(r!=null && r.kind==Rig.SHIP_BELL) Fittings.ring(level,r,true); }
    /** Ties two free bollards together, one of them on another ship or ashore. */
    public static boolean moor(ServerLevel level,BlockPos a,BlockPos b,double length) {
        var from=rig(level,a);
        var to=rig(level,b);
        if(from==null || to==null || from==to || from.kind!=Rig.BOLLARD || to.kind!=Rig.BOLLARD || from.moor!=null || to.moor!=null
                || Sable.HELPER.getContaining(level,a)==Sable.HELPER.getContaining(level,b)
                || Moorings.world(level,a).distance(Moorings.world(level,b))>Moorings.LONGEST) return false;
        Moorings.tie(from,to,(float)length);
        return true;
    }
    public static boolean moored(ServerLevel level,BlockPos bollard) { var r=rig(level,bollard); return r!=null && r.moor!=null; }
    /** Hauls the ship in by that many blocks of rope, or pays rope out with a negative number. */
    public static boolean haul(ServerLevel level,BlockPos bollard,double blocks) { var r=rig(level,bollard); return r!=null && r.moor!=null && Moorings.haul(r,blocks); }
    public static void castOff(ServerLevel level,BlockPos bollard) { var r=rig(level,bollard); if(r!=null && r.moor!=null) Moorings.cast(level,r,false); }
}
