package com.toin.piratesableseas.navigation;

import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import static com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.*;

/** Only blades actually captured by a vertical Create bearing can steer. */
public final class RudderDrive {
    private record Blade(BlockPos offset, Vec3 normal, double health) {}
    private static final java.util.Map<Contraption,List<Blade>> CACHE = java.util.Collections.synchronizedMap(new WeakHashMap<>());

    private static List<Blade> blades(Contraption assembly) {
        List<Blade> blades = new ArrayList<>();
        for (var part : assembly.getBlocks().values()) {
            if (!part.state().is(Rig.RUDDER.block.get())) continue;
            Direction side = part.state().getValue(BlockStateProperties.HORIZONTAL_FACING).getClockWise();
            double health = part.nbt()==null ? 1 : 1-part.nbt().getInt("Damage")/4.;
            blades.add(new Blade(part.pos(), Vec3.atLowerCornerOf(side.getNormal()), health));
        }
        return blades;
    }

    public static boolean geared(MechanicalBearingBlockEntity bearing) {
        var rotor=bearing.getMovedContraption();
        if (rotor==null || rotor.getRotationAxis()!=Direction.Axis.Y || rotor.getContraption()==null
                || CACHE.computeIfAbsent(rotor.getContraption(),RudderDrive::blades).isEmpty()) return false;
        var level=bearing.getLevel();
        com.simibubi.create.content.kinetics.base.KineticBlockEntity current=bearing;
        for(int i=0;i<64 && current.source!=null;i++) {
            if (!level.hasChunkAt(current.source)
                    || !(level.getBlockEntity(current.source) instanceof com.simibubi.create.content.kinetics.base.KineticBlockEntity parent)) return false;
            if(parent instanceof DeckWheel.Drive) return false;
            if(parent instanceof dev.simulated_team.simulated.content.blocks.steering_wheel.SteeringWheelBlockEntity) return true;
            current=parent;
        }
        return false;
    }

    /** The deck wheel at the other end of the shafts, and the degrees that the blade turns for each degree of the wheel. */
    private record Link(java.lang.ref.WeakReference<DeckWheel.Drive> wheel,float ratio) {}
    private static final java.util.Map<MechanicalBearingBlockEntity,Link> LINKS=java.util.Collections.synchronizedMap(new WeakHashMap<>());
    private static DeckWheel.Drive wheel(MechanicalBearingBlockEntity bearing) {
        com.simibubi.create.content.kinetics.base.KineticBlockEntity current=bearing;
        for(int i=0;i<64 && current.source!=null;i++) {
            if(!bearing.getLevel().hasChunkAt(current.source)
                    || !(bearing.getLevel().getBlockEntity(current.source) instanceof com.simibubi.create.content.kinetics.base.KineticBlockEntity parent)) return null;
            if(parent instanceof DeckWheel.Drive w) return w;
            current=parent;
        }
        return null;
    }
    private static boolean steers(MechanicalBearingBlockEntity bearing) {
        var rotor=bearing.getMovedContraption();
        return rotor!=null && rotor.getRotationAxis()==Direction.Axis.Y && rotor.getContraption()!=null
                && !CACHE.computeIfAbsent(rotor.getContraption(),RudderDrive::blades).isEmpty();
    }
    /**
     * Create puts a contraption back as blocks as soon as it stops within 22.5 degrees of its place, and a blade put back like that
     * forgets the small angle it was given. A rudder keeps it, and only comes home amidships. Null leaves the answer to Create.
     */
    public static Boolean home(MechanicalBearingBlockEntity bearing,float angle) {
        if(!steers(bearing)) return null;
        var link=LINKS.get(bearing);
        var wheel=link==null?null:link.wheel.get();
        return wheel!=null && !wheel.isRemoved()?Math.abs(wheel.getAngle())<.05f && Math.abs(angle)<8:Math.abs(angle)<1;
    }
    /** Each reversal rounds the angle of a bearing. When the wheel rests, the blade goes back to exactly where the wheel says. */
    private static void align(MechanicalBearingBlockEntity bearing,float angle) {
        if(bearing.getSpeed()!=0) {
            var wheel=wheel(bearing);
            if(wheel!=null && wheel.step()!=0) LINKS.put(bearing,new Link(new java.lang.ref.WeakReference<>(wheel),
                    com.simibubi.create.content.kinetics.base.KineticBlockEntity.convertToAngular(bearing.getSpeed())/wheel.step()));
            return;
        }
        var link=LINKS.get(bearing);
        var wheel=link==null?null:link.wheel.get();
        if(wheel==null || wheel.isRemoved()) return;
        float want=link.ratio*wheel.getAngle();
        if(Math.abs(want-angle)>.01f && Math.abs(want-angle)<8) bearing.setAngle(want);
    }

    public static void tick(MechanicalBearingBlockEntity bearing,float angle) {
        if (!(bearing.getLevel() instanceof ServerLevel level) || !bearing.isRunning()) return;
        var rotor = bearing.getMovedContraption();
        if (rotor==null || !rotor.isAlive() || rotor.getRotationAxis()!=Direction.Axis.Y
                || rotor.getContraption()==null) return;
        var blades = CACHE.computeIfAbsent(rotor.getContraption(), RudderDrive::blades);
        if (blades.isEmpty()) return;
        align(bearing,angle);
        var block = bearing.getBlockPos();
        double mass = getSubLevelMass(level,block);
        if (mass<=0) return;
        var q = getOrientationFor(level,block);
        var center = shipCenter(level,block);
        if (q==null || center==null || q.transform(new Vector3d(0,1,0)).y<.26) return;
        var pivot = block.relative(bearing.getBlockState().getValue(BlockStateProperties.FACING)).getCenter();
        double yaw = 0;
        for (var blade : blades) {
            var local = pivot.add(rotor.applyRotation(Vec3.atLowerCornerOf(blade.offset),1));
            var point = localToWorld(level,local);
            if (point==null) continue;
            double depth = floodWaterSurface(level,point.x,point.y,point.z,level.getGameTime())-point.y+.5;
            if (!(depth>0)) continue;
            var velocity = getVelocityAtWorldPoint(level,block,point);
            if (velocity==null) continue;
            var side = rotor.applyRotation(blade.normal,1);
            var normal = q.transform(new Vector3d(side.x,0,side.z));
            normal.y=0;
            normal.normalize();
            double load = SailingMath.rudderLoad(velocity.dot(normal),depth,blade.health);
            yaw += ((point.z-center.z)*normal.x-(point.x-center.x)*normal.z)*load;
        }
        // The hull resists side motion at its centre. Transfer the moment alone,
        // keeping the steering load horizontal even when the ship is heeling.
        Navigation.TRACE.computeIfAbsent(dev.ryanhcode.sable.Sable.HELPER.getContaining(level,block),x->new double[8])[3]+=yaw/Math.sqrt(blades.size());
        if (yaw!=0) applyYawMoment(level,block,mass*yaw/Math.sqrt(blades.size()),.05);
    }
}
