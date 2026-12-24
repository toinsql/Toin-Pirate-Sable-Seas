package com.toin.piratesableseas.navigation;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.joml.Vector3d;
import static com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.*;

/** The compass on deck, and the hand that keeps the deck wheel on a course while nobody holds it. */
final class CourseKeeper {
    private static final int NEAR=5;
    private static final String[] POINTS={"norte","nordeste","leste","sudeste","sul","sudoeste","oeste","noroeste"};
    private CourseKeeper() {}

    /** Degrees from north, clockwise, of a direction of the ship. */
    static double heading(Level level,BlockPos pos,Direction ahead) {
        var v=new Vector3d(ahead.getStepX(),0,ahead.getStepZ());
        var q=getOrientationFor(level,pos);
        if(q!=null) q.transform(v);
        return Mth.positiveModulo(Math.toDegrees(Math.atan2(v.x,-v.z)),360);
    }
    static String name(double heading) { return String.format("%03d° ",Math.floorMod(Math.round(heading),360L))+POINTS[(int)Math.floorMod(Math.round(heading/45),8L)]; }
    /** Rudder that brings the bow back: positive to starboard. It eases off before the ship swings past. */
    static double rudder(double error,double rate) { return Math.clamp(1.25*error-8.5*rate,-40,40); }
    /**
     * Weather helm: the rudder that a steady wind asks for. The hand at the wheel expects a swing of 0.15 degrees per second for each degree
     * off the course, and what the ship does more or less than that is the wind. So a long turn teaches nothing false.
     */
    static double lean(double lean,double error,double rate) { return Math.abs(error)<50?Math.clamp(lean+.06*(Math.clamp(.15*error,-3,3)-rate),-25,25):lean; }

    static DeckWheel.Drive wheel(Level level,BlockPos pos) {
        DeckWheel.Drive best=null;
        for(var q:BlockPos.betweenClosed(pos.offset(-NEAR,-2,-NEAR),pos.offset(NEAR,2,NEAR))) {
            if(!level.hasChunk(q.getX()>>4,q.getZ()>>4) || !level.getBlockState(q).is(Rig.WHEEL.get())) continue;
            if(level.getBlockEntity(q) instanceof DeckWheel.Drive w && (best==null || q.distSqr(pos)<best.getBlockPos().distSqr(pos))) best=w;
        }
        return best;
    }
    static Direction ahead(DeckWheel.Drive wheel) { return wheel.getBlockState().getValue(DeckWheel.FACING).getOpposite(); }

    static void toggle(ServerLevel level,RigEntity r,Player p) {
        var wheel=wheel(level,r.getBlockPos());
        if(getOrientationFor(level,r.getBlockPos())==null) { RigEntity.tell(p,"Rumo "+name(heading(level,r.getBlockPos(),r.supportFacing()))); return; }
        if(wheel==null) { RigEntity.tell(p,"Rumo "+name(heading(level,r.getBlockPos(),r.supportFacing()))+" • para manter o rumo, ponha a até 5 blocos do timão de convés"); return; }
        hold(level,r,wheel,!r.getBlockState().getValue(Fittings.ON),heading(level,r.getBlockPos(),ahead(wheel)));
        RigSounds.play(r,net.minecraft.sounds.SoundEvents.WOODEN_BUTTON_CLICK_ON,.6f,r.getBlockState().getValue(Fittings.ON)?1.3f:.8f);
        RigEntity.tell(p,r.getBlockState().getValue(Fittings.ON)?"Rumo "+name(r.gauge)+" • o timão segura sozinho":"Rumo solto • timão livre");
    }
    static void hold(ServerLevel level,RigEntity r,DeckWheel.Drive wheel,boolean on,double heading) {
        if(!on && wheel!=null) wheel.steer(0);
        r.gauge=(float)Mth.positiveModulo(heading,360);
        r.wheel=wheel;
        if(r.getBlockState().getValue(Fittings.ON)!=on) level.setBlock(r.getBlockPos(),r.getBlockState().setValue(Fittings.ON,on),3);
        r.sync();
    }
    static void tick(ServerLevel level,RigEntity r) {
        if(!r.getBlockState().getValue(Fittings.ON) || r.damage>=4) return;
        if(r.wheel!=null && r.wheel.isRemoved() || level.getGameTime()%40==0) r.wheel=wheel(level,r.getBlockPos());
        var wheel=r.wheel;
        if(wheel==null || getOrientationFor(level,r.getBlockPos())==null) return;
        double now=heading(level,r.getBlockPos(),ahead(wheel));
        if(wheel.manned()) {
            // The helmsman sets the new course by letting go of the wheel.
            if(Math.abs(Mth.wrapDegrees(now-r.gauge))>.5) { r.gauge=(float)now; if(level.getGameTime()%10==0) r.sync(); }
            return;
        }
        keep(level,wheel,r.gauge);
    }
    /** What the hand at the wheel remembers from one tick to the next. */
    static final class Feel { long last=-1000; double heading,rate,lean; }
    /** One tick at the wheel. Returns the heading now. */
    static double keep(ServerLevel level,DeckWheel.Drive wheel,double course) {
        var ahead=ahead(wheel);
        var feel=wheel.feel;
        double now=heading(level,wheel.getBlockPos(),ahead);
        long time=level.getGameTime();
        if(time==feel.last) return now;
        if(time-feel.last>20 || time<feel.last) { feel.rate=feel.lean=0; feel.heading=now; }
        // Waves shake the bow each few ticks. Only the swing that lasts counts.
        feel.rate+=(Mth.wrapDegrees(now-feel.heading)*20-feel.rate)*.15;
        feel.heading=now;
        feel.last=time;
        double error=Mth.wrapDegrees(course-now);
        feel.lean=lean(feel.lean,error,feel.rate);
        double want=Math.clamp(rudder(error,feel.rate)+feel.lean,-40,40);
        var at=localToWorld(level,wheel.getBlockPos().getCenter());
        var v=at==null?null:getVelocityAtWorldPoint(level,wheel.getBlockPos(),at);
        double yaw=Math.toRadians(now);
        // Going astern the rudder works the other way round.
        if(v!=null && v.x*Math.sin(yaw)-v.z*Math.cos(yaw)<-.25) want=-want;
        wheel.steer(want);
        return now;
    }
}
