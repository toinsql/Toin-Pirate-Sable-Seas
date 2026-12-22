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

    public static void tick(MechanicalBearingBlockEntity bearing) {
        if (!(bearing.getLevel() instanceof ServerLevel level) || !bearing.isRunning()) return;
        var rotor = bearing.getMovedContraption();
        if (rotor==null || !rotor.isAlive() || rotor.getRotationAxis()!=Direction.Axis.Y
                || rotor.getContraption()==null) return;
        var blades = CACHE.computeIfAbsent(rotor.getContraption(), RudderDrive::blades);
        if (blades.isEmpty()) return;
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
        if (yaw!=0) applyYawMoment(level,block,mass*yaw/Math.sqrt(blades.size()),.05);
    }
}
