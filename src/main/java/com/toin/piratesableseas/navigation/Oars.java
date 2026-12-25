package com.toin.piratesableseas.navigation;

import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import org.joml.Vector3d;
import static com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.*;

/**
 * Sweeps, the long oars that sailing ships put out in a calm or in a harbour. One player sets the stroke and every
 * sweep of the ship keeps it.
 */
final class Oars {
    private Oars() {}
    /** The speed at which the blade finds no more water to push. */
    static final double PACE=2.9;
    /**
     * Push of one sweep on a ship at rest. A bigger ship has longer sweeps with more hands on each, so four of them move
     * a sloop well and a ship of the line needs a full bank, but never an absurd one.
     */
    static double push(double mass) { return 12*Math.sqrt(Math.max(1,mass)); }
    /** Ticks for a whole stroke. */
    static final int STROKE=34;
    private static final double REACH=3.6;

    /** What each oar does for a given order: -1 backs water, 1 pulls ahead. side is 1 to port and -1 to starboard. */
    static int stroke(int ahead,int turn,int side) {
        // Turning right takes the port oars ahead and the starboard ones astern.
        return Integer.signum(2*ahead+turn*side*(ahead==0?1:2));
    }
    /** Share of the push that a blade still has at this speed through the water, counted along its own effort. */
    static double grip(double along) { return Math.clamp(1-along/PACE,0,1.35); }

    static Direction bow(Level level,RigEntity sweep) {
        var sail=Navigation.bowSail(sweep);
        var side=sweep.supportFacing();
        if(sail!=null && sail.facing().getAxis()!=side.getAxis()) return sail.facing();
        // Without canvas the rudder tells the stern and a stay tells the bow.
        for(var mark:new Rig[]{Rig.RUDDER,Rig.STAY,Rig.BOWSPRIT,Rig.FIGUREHEAD}) for(var r:Navigation.shipmates(sweep,mark)) {
            var d=side.getClockWise();
            int ahead=(sweep.getBlockPos().getX()-r.getBlockPos().getX())*d.getStepX()+(sweep.getBlockPos().getZ()-r.getBlockPos().getZ())*d.getStepZ();
            if(ahead!=0) return ahead>0==(mark==Rig.RUDDER)?d:d.getOpposite();
        }
        return side.getAxis()==Direction.Axis.X?Direction.NORTH:Direction.WEST;
    }
    /** Keys from the player at one sweep. Every sweep of the ship follows. */
    static int row(ServerLevel level,RigEntity sweep,int ahead,int turn) {
        var bow=bow(level,sweep);
        long now=level.getGameTime();
        int pulling=0;
        for(var r:Navigation.shipmates(sweep,Rig.SWEEP)) {
            if(r.damage>=4 || r.supportFacing().getAxis()==bow.getAxis()) continue;
            int side=r.supportFacing()==bow.getCounterClockWise()?1:-1;
            int stroke=stroke(ahead,turn,side);
            r.lastOperatorTick=now;
            if(r.stroke!=stroke) { r.stroke=stroke; r.angle=bow.get2DDataValue(); r.sync(); }
            if(stroke!=0) pulling++;
        }
        return pulling;
    }
    static void tick(ServerLevel level,RigEntity r) {
        if(r.stroke==0) return;
        long now=level.getGameTime();
        if(now-r.lastOperatorTick>5 || now<r.lastOperatorTick) { r.stroke=0; r.sync(); return; }
        var out=r.supportFacing();
        // The order came with the bow in it, so both sides agree on the way ahead.
        var bow=Direction.from2DDataValue(r.angle);
        var blade=localToWorld(level,r.getBlockPos().getCenter().relative(out,REACH));
        var q=getOrientationFor(level,r.getBlockPos());
        if(blade==null || q==null) return;
        double surface=floodWaterSurface(level,blade.x,blade.y-1,blade.z,now);
        double high=blade.y-surface;
        // Too high over the water, or already under it.
        if(!(high>-1 && high<5.2)) return;
        double swing=2*Math.PI*(now%STROKE)/STROKE;
        // The blade works for a little over half of the stroke.
        double effort=Math.max(0,.35+Math.sin(swing));
        var f=q.transform(new Vector3d(bow.getStepX(),0,bow.getStepZ()));
        f.y=0;
        if(f.lengthSquared()<.01) return;
        f.normalize();
        var v=getVelocityAtWorldPoint(level,r.getBlockPos(),blade);
        if(v==null) return;
        double push=push(getSubLevelMass(level,r.getBlockPos()))*1.35*effort*r.stroke*grip(v.dot(f)*r.stroke)*(4-r.damage)/4;
        // The pilot of a crewed ship already counts what the rowers do.
        if(!CrewRig.piloted(dev.ryanhcode.sable.Sable.HELPER.getContaining(level,r.getBlockPos()))) applySailForce(level,r.getBlockPos(),f.x*push,f.z*push,blade.x,blade.z,.05);
        if(now%STROKE==4) {
            level.sendParticles(ParticleTypes.SPLASH,blade.x,surface+.1,blade.z,9,.35,.05,.35,.12);
            RigSounds.play(r,SoundEvents.GENERIC_SPLASH,.22f,1.25f);
        }
    }
}
