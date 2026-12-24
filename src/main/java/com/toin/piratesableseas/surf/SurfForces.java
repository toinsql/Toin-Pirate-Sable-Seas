package com.toin.piratesableseas.surf;

import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.ocean.WaveVec3;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The surf as pushes on creatures, items and boats. Hulls take theirs in {@code SeaField}. All speeds are capped. */
public final class SurfForces {
    /** Most a creature gains in one tick, in blocks per tick. */
    private static final double MOST = 0.06;
    /** What {@code BoatWaveMixin} takes from the speed of a boat in one tick. */
    private static final double DRAG = 0.065;

    private static final class Scratch {
        final SurfMotion.Sample sample = new SurfMotion.Sample();
        final SurfMotion.Film film = new SurfMotion.Film();
    }

    /** The client and the server of a single player game run side by side. */
    private static final ThreadLocal<Scratch> SCRATCH = ThreadLocal.withInitial(Scratch::new);

    private SurfForces() {}

    /**
     * Carries a swimmer or wader with the water. Vanilla water slows everything towards standing still, so giving
     * back the share it takes from the water's own speed is what makes it slow towards that speed instead. The
     * last tenth comes from the coupling that every wave already has.
     * @return whether the surf rules here, and the older shore currents have to rest
     */
    public static boolean living(LivingEntity self, boolean inWater, double surface, float partial) {
        var level = self.level();
        var s = SCRATCH.get();
        long tick = level.getGameTime();
        if (!inWater) {
            if (self.onGround()) wash(self, s.film, tick, 0.12);
            return SurfWater.activity(level, self.getX(), self.getZ()) > 0.05f;
        }
        var water = s.sample;
        if (!SurfWater.sample(level, self.getX(), self.getZ(), tick, partial, water)) return false;
        double below = surface - self.getY() - 0.6 * self.getBbHeight();
        // The tumbling part stays near the surface: dive under it and it passes over.
        double top = 1 - SurfMath.smooth(0.6, 2.2, below), deep = 1 - 0.6 * SurfMath.smooth(3, 9, below);
        double grip = self.isSwimming() || self.isSprinting() ? 0.08 : 0.18;
        if (self.onGround()) grip *= self.isShiftKeyDown() ? 0.45 : 0.8;
        double dx = (water.flowX * deep + water.boreX * top) / 20 * grip, dz = (water.flowZ * deep + water.boreZ * top) / 20 * grip;
        double push = Math.sqrt(dx * dx + dz * dz);
        if (!(push < 1e6)) return true;
        if (push > MOST) {
            dx *= MOST / push;
            dz *= MOST / push;
        }
        double down = below > -0.3 && !self.onGround() ? -0.03 * water.breaking * top : 0;
        self.setDeltaMovement(self.getDeltaMovement().add(dx, down, dz));
        return true;
    }

    /** The sheet of water on the sand: up the beach, then back. */
    private static void wash(Entity self, SurfMotion.Film film, long tick, double grip) {
        if (!SurfWater.film(self.level(), self.getX(), self.getY(), self.getZ(), tick, film)) return;
        if (HullInteriorQuery.isDryInterior(self.level(), self.getX(), self.getY() + 0.1, self.getZ())) return;
        // The sheet is thinner on its way back but lasts longer. Whoever stands there is tugged as far out as in.
        double k = grip / 20 * (film.back ? 1.15 * Math.min(1, film.thickness / 0.06) : Math.min(1, film.thickness / 0.15));
        if (self instanceof LivingEntity && self.isShiftKeyDown()) k *= 0.5;
        self.setDeltaMovement(self.getDeltaMovement().add(film.flowX * k, 0, film.flowZ * k));
        self.clearFire();
    }

    /** Things that fell in the water drift with it and end up on the beach. */
    public static boolean item(Entity self) {
        var level = self.level();
        var s = SCRATCH.get();
        long tick = level.getGameTime();
        if (!self.isInWater()) {
            if (self.onGround()) wash(self, s.film, tick, 0.35);
            return false;
        }
        if (!SurfWater.sample(level, self.getX(), self.getZ(), tick, 0, s.sample)) return false;
        // Water in a hold goes nowhere without its ship.
        if (HullInteriorQuery.isFloodInterior(level, self.getX(), self.getY() + 0.1, self.getZ())) return true;
        var v = self.getDeltaMovement();
        double x = (s.sample.flowX + s.sample.boreX) / 20 - v.x, z = (s.sample.flowZ + s.sample.boreZ) / 20 - v.z;
        self.setDeltaMovement(v.add(Mth.clamp(x * 0.12, -MOST, MOST), 0, Mth.clamp(z * 0.12, -MOST, MOST)));
        return true;
    }

    /**
     * A small boat goes with the water, and one that lies broadside to a breaking wave throws everybody out.
     * @param afloat whether it rides the waves right now
     */
    public static void boat(Boat boat, boolean afloat) {
        var s = SCRATCH.get();
        long tick = boat.level().getGameTime();
        if (!afloat) {
            if (boat.onGround()) wash(boat, s.film, tick, 0.12);
            return;
        }
        if (!SurfWater.sample(boat.level(), boat.getX(), boat.getZ(), tick, 0, s.sample)) return;
        var water = s.sample;
        // The hull brakes towards standing still. In water that moves, that means moving along with it.
        if (boat.isControlledByLocalInstance()) {
            double dx = (water.flowX + water.boreX) / 20 * DRAG, dz = (water.flowZ + water.boreZ) / 20 * DRAG;
            boat.setDeltaMovement(boat.getDeltaMovement().add(Mth.clamp(dx, -MOST, MOST), 0, Mth.clamp(dz, -MOST, MOST)));
        }
        if (!(boat.level() instanceof ServerLevel level) || boat.getPassengers().isEmpty() || !SurfConfig.capsize()) return;
        if (water.breaking < 0.5 || water.crest < 0.9) return;
        float yaw = boat.getYRot() * Mth.DEG_TO_RAD;
        double headOn = Math.abs(-Mth.sin(yaw) * water.toX + Mth.cos(yaw) * water.toZ);
        if (headOn > 0.6) return;
        boat.ejectPassengers();
        level.playSound(null, boat.getX(), boat.getY(), boat.getZ(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.NEUTRAL, 1.2f, 0.8f);
        level.sendParticles(ParticleTypes.SPLASH, boat.getX(), boat.getY() + 0.6, boat.getZ(), 40, 0.9, 0.4, 0.9, 0.2);
    }

    /** Speed of the water at the surface with the surf in it, in blocks per second. */
    public static WaveVec3 flow(Level level, double x, double z, long tick, float partial, WaveVec3 sea) {
        var water = SCRATCH.get().sample;
        return SurfWater.sample(level, x, z, tick, partial, water)
                ? new WaveVec3(sea.x() + water.flowX + water.boreX, sea.y() + water.rise, sea.z() + water.flowZ + water.boreZ) : sea;
    }

    public static WaveVec3 normal(Level level, double x, double z, long tick, float partial, WaveVec3 sea) {
        var water = SCRATCH.get().sample;
        if (!SurfWater.sample(level, x, z, tick, partial, water)) return sea;
        double nx = sea.x() / Math.max(0.2, sea.y()) - water.slopeX, nz = sea.z() / Math.max(0.2, sea.y()) - water.slopeZ;
        double length = Math.sqrt(1 + nx * nx + nz * nz);
        return new WaveVec3(nx / length, 1 / length, nz / length);
    }
}
