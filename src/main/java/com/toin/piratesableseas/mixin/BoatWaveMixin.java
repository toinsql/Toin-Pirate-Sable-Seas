package com.toin.piratesableseas.mixin;

import com.toin.piratesableseas.SableSeasConfig;
import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.ocean.BoatTiltMath;
import com.toin.piratesableseas.ocean.CoastalRefractionMath;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.OceanConfig;
import com.toin.piratesableseas.ocean.OceanCurrents;
import com.toin.piratesableseas.ocean.OceanEnvironment;
import com.toin.piratesableseas.ocean.ReturnCurrentMath;
import com.toin.piratesableseas.ocean.WaveBoatAccess;
import com.toin.piratesableseas.ocean.WaveSurgeMath;
import com.toin.piratesableseas.ocean.WaveVec3;
import com.toin.piratesableseas.surf.SurfForces;
import com.toin.piratesableseas.surf.SurfWater;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import com.toin.piratesableseas.water.LiveWater;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hydrodynamic wave integration mixin for vanilla Boat entities in NeoForge 1.21.1.
 * <p>
 * Replicates Physics Mod Ocean boat dynamics:
 * <ul>
 *   <li><b>Wave Ride & Detachment:</b> When cresting over waves or riding down steep faces,
 *       the boat detaches into ballistic flight and re-attaches upon touching the wave surface.</li>
 *   <li><b>Glued when in Contact:</b> Physical position and hitbox track wave elevation directly.</li>
 *   <li><b>Always Tilt:</b> Responsive pitch and roll matching wave slope when attached,
 *       and flight trajectory when airborne.</li>
 *   <li><b>Elevated Hull:</b> Draft lifted slightly above wave surface so water never clips into boat.</li>
 *   <li><b>Rider Seat Alignment:</b> Passenger attachment points rotate with hull pitch and roll.</li>
 * </ul>
 */
@Mixin(Boat.class)
public abstract class BoatWaveMixin extends Entity implements WaveBoatAccess {

    @Shadow private Boat.Status status;
    @Shadow private double waterLevel;
    @Shadow private float outOfControlTicks;
    @Shadow private float invFriction;
    @Shadow private float deltaRotation;
    @Shadow private boolean inputUp;
    @Shadow private boolean inputDown;
    @Shadow public abstract float getGroundFriction();
    @Shadow protected abstract float getSinglePassengerXOffset();
    @Shadow public abstract Boat.Type getVariant();

    @Unique private float sableSeas$currentRoll = 0.0f;
    @Unique private float sableSeas$prevRoll = 0.0f;
    @Unique private float sableSeas$currentPitch = 0.0f;
    @Unique private float sableSeas$prevPitch = 0.0f;
    @Unique private double sableSeas$targetWaveY = 63.0;
    @Unique private boolean sableSeas$inWaves = false;
    @Unique private boolean sableSeas$isAirborne = false;
    @Unique private boolean sableSeas$tiltHeld = false;
    @Unique private int sableSeas$ticksSinceContact = 0;
    @Unique private float sableSeas$heldPitch = 0.0f;
    @Unique private float sableSeas$heldRoll = 0.0f;
    @Unique private double sableSeas$velocityY = 0.0;
    @Unique private double sableSeas$velocityRoll = 0.0;
    @Unique private double sableSeas$velocityPitch = 0.0;
    @Unique private long sableSeas$lastSampleTick = -1L;
    @Unique private float sableSeas$cachedTargetPitch = 0.0f;
    @Unique private float sableSeas$cachedTargetRoll = 0.0f;
    @Unique private double sableSeas$cachedTargetWaterY = 63.0;

    // Physical hull dimensions (meters/blocks)
    @Unique private static final double HULL_HALF_LENGTH = 0.85;  // Bow / Stern offset
    @Unique private static final double HULL_HALF_WIDTH = 0.55;   // Port / Starboard offset
    @Unique private static final double EQUILIBRIUM_DRAFT = -0.06; // Lifted slightly above wave surface
    @Unique private static final double WAVE_DRIFT_FACTOR = 0.15; // Horizontal flow current coupling

    public BoatWaveMixin(EntityType<?> entityType, Level level) {
        super(entityType, level);
    }

    /* =========================================================================
     * WaveBoatAccess Interface Implementation
     * ========================================================================= */

    @Override
    public float sableSeas$getWaveRoll() {
        return sableSeas$currentRoll;
    }

    @Override
    public void sableSeas$setWaveRoll(float roll) {
        this.sableSeas$currentRoll = roll;
    }

    @Override
    public float sableSeas$getPrevWaveRoll() {
        return sableSeas$prevRoll;
    }

    @Override
    public void sableSeas$setPrevWaveRoll(float prevRoll) {
        this.sableSeas$prevRoll = prevRoll;
    }

    @Override
    public float sableSeas$getWavePitch() {
        return sableSeas$currentPitch;
    }

    @Override
    public void sableSeas$setWavePitch(float pitch) {
        this.sableSeas$currentPitch = pitch;
    }

    @Override
    public float sableSeas$getPrevWavePitch() {
        return sableSeas$prevPitch;
    }

    @Override
    public void sableSeas$setPrevWavePitch(float prevPitch) {
        this.sableSeas$prevPitch = prevPitch;
    }

    @Override
    public boolean sableSeas$isInOceanWaves() {
        return sableSeas$inWaves;
    }

    @Override
    public void sableSeas$setInOceanWaves(boolean inWaves) {
        this.sableSeas$inWaves = inWaves;
    }

    @Override
    public double sableSeas$getTargetWaveY() {
        return sableSeas$targetWaveY;
    }

    @Override
    public void sableSeas$setTargetWaveY(double y) {
        this.sableSeas$targetWaveY = y;
    }

    @Override
    public boolean sableSeas$isAirborne() {
        return sableSeas$isAirborne;
    }

    @Override
    public void sableSeas$setAirborne(boolean airborne) {
        if (airborne && !this.sableSeas$isAirborne) {
            this.sableSeas$heldPitch = this.sableSeas$currentPitch;
            this.sableSeas$heldRoll = this.sableSeas$currentRoll;
            this.sableSeas$tiltHeld = true;
        } else if (!airborne && this.sableSeas$isAirborne) {
            this.sableSeas$ticksSinceContact = 0;
            this.sableSeas$tiltHeld = false;
        }
        this.sableSeas$isAirborne = airborne;
    }

    @Override
    public int sableSeas$getTicksSinceContact() {
        return this.sableSeas$ticksSinceContact;
    }

    @Override
    public void sableSeas$setTicksSinceContact(int ticks) {
        this.sableSeas$ticksSinceContact = ticks;
    }

    @Override
    public boolean sableSeas$isTiltHeld() {
        return this.sableSeas$tiltHeld;
    }

    @Override
    public void sableSeas$setTiltHeld(boolean held) {
        this.sableSeas$tiltHeld = held;
    }

    /* =========================================================================
     * Ocean Water Column Verification
     * ========================================================================= */

    @Unique
    private boolean sableSeas$isInsideOceanWaterColumn() {
        Level world = this.level();
        if (HullInteriorQuery.isDryInterior(world, this.getX(), this.getY() + 0.1, this.getZ())) return false;
        if (world == null || world.dimension() != Level.OVERWORLD) {
            return false;
        }
        if (!GerstnerOcean.isWaveColumn(world, this.getX(), this.getZ())) {
            return false;
        }
        double boatY = this.getY();
        double seaLevel = GerstnerOcean.getSeaLevel();
        if (boatY > seaLevel + 35.0 || boatY < seaLevel - 40.0) {
            return false;
        }
        BlockPos checkPos = BlockPos.containing(this.getX(), seaLevel - 1.0, this.getZ());
        if (!world.hasChunk(checkPos.getX() >> 4, checkPos.getZ() >> 4)) {
            return false;
        }
        return world.getFluidState(checkPos).is(FluidTags.WATER);
    }

    /* =========================================================================
     * Status, Interaction & Water Submersion Overrides
     * ========================================================================= */

    /**
     * Prevents outOfControlTicks from blocking mounting or causing passenger ejection.
     */
    @Inject(method = "interact", at = @At("HEAD"))
    private void injectWaveBoatInteract(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        if (this.sableSeas$inWaves || this.sableSeas$tiltHeld) {
            this.outOfControlTicks = 0.0F;
        }
    }

    /**
     * Replaces vanilla flat block checks with analytical Gerstner wave elevation.
     * Prevents the boat from being erroneously marked as IN_AIR on wave peaks or
     * UNDER_WATER in wave troughs.
     */
    @Inject(method = "getStatus", at = @At("HEAD"), cancellable = true)
    private void injectWaveBoatStatus(CallbackInfoReturnable<Boat.Status> cir) {
        if (HullInteriorQuery.isDryInterior(this.level(), this.getX(), this.getY() + 0.1, this.getZ())) {
            this.sableSeas$inWaves = false;
            return;
        }
        if (!sableSeas$isInsideOceanWaterColumn()) {
            this.sableSeas$inWaves = false;
            return;
        }

        Level world = this.level();
        long worldTime = world.getGameTime();
        double boatX = this.getX();
        double boatY = this.getY();
        double boatZ = this.getZ();

        float waveHeight = GerstnerOcean.getVisualSurfaceHeight(this.level(), boatX, boatZ, worldTime, 0.0f);

        // Ground check: if supported by solid land/dock above the wave surface
        float groundFriction = this.getGroundFriction();
        if (groundFriction > 0.0F && boatY >= waveHeight - 0.05) {
            this.sableSeas$inWaves = false;
            return; // Let vanilla handle ON_LAND
        }

        // Air check: if in free fall high above the waves (e.g. falling from a cliff)
        if (boatY > waveHeight + 0.35 && this.status == Boat.Status.IN_AIR && !this.sableSeas$inWaves) {
            return; // Let vanilla apply air gravity until touching wave
        }

        // Floating / Riding on ocean waves:
        this.sableSeas$inWaves = true;
        this.waterLevel = waveHeight;
        this.outOfControlTicks = 0.0F; // Guarantee player can mount
        cir.setReturnValue(Boat.Status.IN_WATER);
    }

    /**
     * Prevents vanilla checkInWater from failing when boat is lifted above Y=63 by a wave.
     */
    @Inject(method = "checkInWater", at = @At("HEAD"), cancellable = true)
    private void injectWaveCheckInWater(CallbackInfoReturnable<Boolean> cir) {
        if (HullInteriorQuery.isDryInterior(this.level(), this.getX(), this.getY() + 0.1, this.getZ())) {
            cir.setReturnValue(false);
            return;
        }
        if (sableSeas$isInsideOceanWaterColumn()) {
            float waveHeight = GerstnerOcean.getVisualSurfaceHeight(this.level(), this.getX(), this.getZ(), this.level().getGameTime(), 0.0f);
            if (this.getY() <= waveHeight + 0.35) {
                this.waterLevel = waveHeight;
                cir.setReturnValue(true);
            }
        }
    }

    /**
     * Ensures isUnderwater returns null while riding wave troughs, preventing player ejection.
     */
    @Inject(method = "isUnderwater", at = @At("HEAD"), cancellable = true)
    private void injectWaveIsUnderwater(CallbackInfoReturnable<Boat.Status> cir) {
        if (HullInteriorQuery.isDryInterior(this.level(), this.getX(), this.getY() + 0.1, this.getZ())) {
            cir.setReturnValue(null);
            return;
        }
        if (sableSeas$isInsideOceanWaterColumn()) {
            float waveHeight = GerstnerOcean.getVisualSurfaceHeight(this.level(), this.getX(), this.getZ(), this.level().getGameTime(), 0.0f);
            if (this.getBoundingBox().maxY >= waveHeight - 0.2) {
                cir.setReturnValue(null);
            }
        }
    }

    /* =========================================================================
     * Glued Wave Heave & Ballistic Detachment Physics (Overrides floatBoat)
     * ========================================================================= */

    /**
     * Overrides vanilla floatBoat():
     * Detaches into airborne free fall when launching over crests or riding down steep faces,
     * and attaches back to the wave surface upon touch with water splash effects.
     */
    @Inject(method = "floatBoat", at = @At("HEAD"), cancellable = true)
    private void injectWaveFloatBoat(CallbackInfo ci) {
        if (HullInteriorQuery.isDryInterior(this.level(), this.getX(), this.getY() + 0.1, this.getZ())) {
            this.sableSeas$inWaves = false;
            return;
        }
        if (!this.sableSeas$inWaves || this.status != Boat.Status.IN_WATER) {
            return;
        }

        Level world = this.level();
        long worldTime = world.getGameTime();
        double boatX = this.getX();
        double boatY = this.getY();
        double boatZ = this.getZ();
        float yawRadians = (float) Math.toRadians(this.getYRot());

        double forwardX = -Math.sin(yawRadians);
        double forwardZ = Math.cos(yawRadians);
        double starboardX = Math.cos(yawRadians);
        double starboardZ = Math.sin(yawRadians);

        // Speed boost: higher forward momentum retention (0.935 in water, 0.98 in air)
        float invFric = this.sableSeas$isAirborne ? 0.98F : 0.935F;
        this.invFriction = invFric;
        this.deltaRotation = this.deltaRotation * 0.92F;
        Vec3 motion = this.getDeltaMovement();

        // 1. Water flow velocity & horizontal current drift
        WaveVec3 flowVel = GerstnerOcean.getWaterFlowVelocity(this.level(), boatX, boatZ, worldTime, 0.0f);
        double flowTickX = flowVel.x() / GerstnerOcean.TICKS_PER_SECOND;
        double flowTickZ = flowVel.z() / GerstnerOcean.TICKS_PER_SECOND;

        double driftDeltaX = (flowTickX - motion.x) * WAVE_DRIFT_FACTOR;
        double driftDeltaZ = (flowTickZ - motion.z) * WAVE_DRIFT_FACTOR;
        double newMotionX = motion.x * invFric + driftDeltaX;
        double newMotionZ = motion.z * invFric + driftDeltaZ;

        boolean surf = SurfWater.activity(world, boatX, boatZ) > 0.05f;
        // Macro ocean current drift (when in ocean waves and not airborne)
        if (!this.sableSeas$isAirborne) {
            OceanConfig cfg = com.toin.piratesableseas.ocean.RegionalSea.config(boatX,boatZ);
            long seed = cfg.seed();
            float waveFactor = OceanEnvironment.getWaveFactor(world, boatX, boatZ);
            OceanCurrents.Current current = OceanCurrents.sampleWithShore(seed, boatX, boatZ, worldTime, waveFactor);
            if (current.speed() > 0.0) {
                double playerThrust = (this.inputUp ? 0.055 : 0.0) + (this.inputDown ? 0.015 : 0.0);
                if (playerThrust <= current.speed()) {
                    double currentDvX = (current.vx() - motion.x) * 0.04;
                    double currentDvZ = (current.vz() - motion.z) * 0.04;
                    newMotionX += currentDvX;
                    newMotionZ += currentDvZ;
                }
            }

            CoastalRefractionMath.RefractedDirection wave = OceanEnvironment.getRefractedWaveDirection(world, boatX, boatZ);
            if (wave.shoreWeight() > 0.0 && !surf) {
                // Refracted waves wash drifting boats onto the beach
                double m17 = ReturnCurrentMath.m17Scale(ReturnCurrentMath.sample(world, boatX, boatZ, worldTime, 0.0f));
                newMotionX += wave.dirX() * wave.shoreWeight() * 0.004 * m17;
                newMotionZ += wave.dirZ() * wave.shoreWeight() * 0.004 * m17;
            }

            if (SableSeasConfig.Resolved.enableWaveSurge() && !surf) {
                // Only the ocean's own waves run that way. The water that moves by itself carries the boat on its own.
                double aheadX = boatX - wave.dirX() * WaveSurgeMath.SAMPLE_DISTANCE_AHEAD, aheadZ = boatZ - wave.dirZ() * WaveSurgeMath.SAMPLE_DISTANCE_AHEAD;
                float waveHeight = GerstnerOcean.getVisualSurfaceHeight(world, boatX, boatZ, worldTime, 0.0f) - LiveWater.added(world, boatX, boatZ, worldTime);
                float waveHeightAhead = GerstnerOcean.getVisualSurfaceHeight(
                        world,
                        aheadX,
                        aheadZ,
                        worldTime,
                        0.0f
                ) - LiveWater.added(world, aheadX, aheadZ, worldTime);
                WaveSurgeMath.SurgeVelocity surge = WaveSurgeMath.computeSurge(
                        waveHeight,
                        waveHeightAhead,
                        GerstnerOcean.getSeaLevel(),
                        wave.dirX(), // refracted wave travel direction (opposite the wind vector in open ocean)
                        wave.dirZ(),
                        waveFactor,
                        SableSeasConfig.Resolved.waveSurgeMultiplier()
                );
                newMotionX += surge.vx() * 0.75;
                newMotionZ += surge.vz() * 0.75;
            }
        }

        // Player forward propulsion boost on ocean waves
        if (this.inputUp) {
            double thrust = 0.055;
            newMotionX += forwardX * thrust;
            newMotionZ += forwardZ * thrust;
        }
        if (this.inputDown) {
            double reverseThrust = 0.015;
            newMotionX -= forwardX * reverseThrust;
            newMotionZ -= forwardZ * reverseThrust;
        }

        // 2. Wave height at next tick T + 1:
        double nextX = boatX + newMotionX;
        double nextZ = boatZ + newMotionZ;
        long nextTime = worldTime + 1L;

        double bowX = nextX + forwardX * HULL_HALF_LENGTH;
        double bowZ = nextZ + forwardZ * HULL_HALF_LENGTH;
        double sternX = nextX - forwardX * HULL_HALF_LENGTH;
        double sternZ = nextZ - forwardZ * HULL_HALF_LENGTH;
        double stbdX = nextX + starboardX * HULL_HALF_WIDTH;
        double stbdZ = nextZ + starboardZ * HULL_HALF_WIDTH;
        double portX = nextX - starboardX * HULL_HALF_WIDTH;
        double portZ = nextZ - starboardZ * HULL_HALF_WIDTH;

        float yBow = GerstnerOcean.getVisualSurfaceHeightFast(this.level(), bowX, bowZ, nextTime, 0.0f);
        float yStern = GerstnerOcean.getVisualSurfaceHeightFast(this.level(), sternX, sternZ, nextTime, 0.0f);
        float yStbd = GerstnerOcean.getVisualSurfaceHeightFast(this.level(), stbdX, stbdZ, nextTime, 0.0f);
        float yPort = GerstnerOcean.getVisualSurfaceHeightFast(this.level(), portX, portZ, nextTime, 0.0f);

        double targetWaterLevel = (yBow + yStern + yStbd + yPort) * 0.25;
        double targetY = targetWaterLevel - EQUILIBRIUM_DRAFT;
        this.sableSeas$targetWaveY = targetY;

        // Compute and cache target pitch and roll
        double deltaYPitch = yBow - yStern;
        float targetPitchDegrees = (float) Math.toDegrees(Math.atan2(deltaYPitch, HULL_HALF_LENGTH * 2.0));
        double deltaYRoll = yPort - yStbd;
        float targetRollDegrees = (float) Math.toDegrees(Math.atan2(deltaYRoll, HULL_HALF_WIDTH * 2.0));

        this.sableSeas$cachedTargetPitch = targetPitchDegrees;
        this.sableSeas$cachedTargetRoll = targetRollDegrees;
        this.sableSeas$cachedTargetWaterY = targetY;
        this.sableSeas$lastSampleTick = worldTime;

        double currentY = this.getY();
        double heightAboveWater = currentY - targetY;

        // Air detachment threshold: requires genuine upward heave launch or being high above water,
        // with hysteresis to prevent fluttering on touchdown
        boolean launchCondition = (heightAboveWater > 0.15 && this.sableSeas$velocityY > 0.08) || (heightAboveWater > 0.35);
        if (launchCondition && this.sableSeas$ticksSinceContact >= 6) {
            if (!this.sableSeas$isAirborne) {
                this.sableSeas$heldPitch = this.sableSeas$currentPitch;
                this.sableSeas$heldRoll = this.sableSeas$currentRoll;
                this.sableSeas$tiltHeld = true;
            }
            this.sableSeas$isAirborne = true;
        }

        double nextY;
        if (this.sableSeas$isAirborne) {
            // Ballistic flight under gravity
            double gravity = 0.04;
            this.sableSeas$velocityY -= gravity;
            nextY = currentY + this.sableSeas$velocityY;

            // Touchdown when meeting wave surface
            if (nextY <= targetY) {
                this.sableSeas$ticksSinceContact = 0;
                this.sableSeas$isAirborne = false;
                this.sableSeas$tiltHeld = false;
                nextY = targetY;
                if (this.sableSeas$velocityY < -0.11) {
                    sableSeas$spawnTouchdownEffects(nextX, targetY, nextZ);
                }
                this.sableSeas$velocityY = 0.0;
            }
        } else {
            double absDistance = Math.abs(targetY - currentY);
            double dynamicDamping = Math.min(1.0, absDistance / 0.5);

            // Physics Mod spring-damper vertical heave model:
            if (targetY >= currentY) {
                this.sableSeas$velocityY += 0.241 * dynamicDamping;
                this.sableSeas$velocityY *= 0.6;
            } else {
                this.sableSeas$velocityY += -0.041 * dynamicDamping;
                this.sableSeas$velocityY *= 0.95;
            }

            nextY = currentY + this.sableSeas$velocityY;
            // Bound hull safely above trough clipping and runaway cresting
            if (nextY < targetY - 0.10) {
                nextY = targetY - 0.10;
                if (this.sableSeas$velocityY < 0.0) {
                    this.sableSeas$velocityY = 0.0;
                }
            } else if (nextY > targetY + 0.25) {
                nextY = targetY + 0.25;
            }
        }

        // Apply movement velocity smoothly to deltaMovement without double teleportation
        double moveVy = nextY - currentY;
        this.setDeltaMovement(newMotionX, moveVy, newMotionZ);
        this.resetFallDistance();
        ci.cancel();
    }

    /* =========================================================================
     * Dynamic Wave Pitch & Roll Computation & Hitbox Synchronization
     * ========================================================================= */

    @Inject(method = "tick", at = @At("HEAD"))
    private void injectOceanWaveBoatTick(CallbackInfo ci) {
        this.sableSeas$prevRoll = this.sableSeas$currentRoll;
        this.sableSeas$prevPitch = this.sableSeas$currentPitch;

        Level world = this.level();
        if (world != null) SurfForces.boat((Boat) (Object) this, this.sableSeas$inWaves && !this.sableSeas$isAirborne);
        if (world != null && !world.isClientSide() && world.dimension() == Level.OVERWORLD
                && SurfWater.activity(world, this.getX(), this.getZ()) <= 0.05f
                && !this.sableSeas$isAirborne && this.isInWater()
                && this.getY() >= GerstnerOcean.getSeaLevel() - 3.0) {
            double[] coastal = ReturnCurrentMath.sample(world, this.getX(), this.getZ(), world.getGameTime(), 0.0f);
            double speed = ReturnCurrentMath.speed(coastal);
            if (speed > 0.0) this.setDeltaMovement(this.getDeltaMovement().add(-coastal[5] * speed, 0.0, -coastal[6] * speed));
        }
        float waveFactor = (world != null && world.dimension() == Level.OVERWORLD)
                ? GerstnerOcean.getSurfaceActivity(world, this.getX(), this.getZ())
                : 0.0f;
        boolean onSolidGround = this.onGround() && this.status != Boat.Status.IN_WATER;

        if (onSolidGround || waveFactor <= 0.05f || !sableSeas$isInsideOceanWaterColumn()) {
            this.sableSeas$inWaves = false;
            this.sableSeas$isAirborne = false;
            this.sableSeas$tiltHeld = false;
            this.sableSeas$currentRoll = BoatTiltMath.decayToLevel(this.sableSeas$currentRoll, 0.12f);
            this.sableSeas$currentPitch = BoatTiltMath.decayToLevel(this.sableSeas$currentPitch, 0.12f);
            this.sableSeas$velocityRoll *= 0.8;
            this.sableSeas$velocityPitch *= 0.8;
            this.setXRot(this.sableSeas$currentPitch);
            if (this.sableSeas$ticksSinceContact < 1000) {
                this.sableSeas$ticksSinceContact++;
            }
            return;
        }

        long worldTime = world.getGameTime();
        double boatX = this.getX();
        double boatZ = this.getZ();

        float targetPitchDegrees;
        float targetRollDegrees;
        double targetBoatY;

        // Reuse cached probe heights if sampled in this tick:
        if (this.sableSeas$lastSampleTick == worldTime) {
            targetPitchDegrees = this.sableSeas$cachedTargetPitch;
            targetRollDegrees = this.sableSeas$cachedTargetRoll;
            targetBoatY = this.sableSeas$cachedTargetWaterY;
        } else {
            float yawRadians = (float) Math.toRadians(this.getYRot());
            double forwardX = -Math.sin(yawRadians);
            double forwardZ = Math.cos(yawRadians);
            double starboardX = Math.cos(yawRadians);
            double starboardZ = Math.sin(yawRadians);

            double bowX = boatX + forwardX * HULL_HALF_LENGTH;
            double bowZ = boatZ + forwardZ * HULL_HALF_LENGTH;
            double sternX = boatX - forwardX * HULL_HALF_LENGTH;
            double sternZ = boatZ - forwardZ * HULL_HALF_LENGTH;
            double stbdX = boatX + starboardX * HULL_HALF_WIDTH;
            double stbdZ = boatZ + starboardZ * HULL_HALF_WIDTH;
            double portX = boatX - starboardX * HULL_HALF_WIDTH;
            double portZ = boatZ - starboardZ * HULL_HALF_WIDTH;

            float yBow = GerstnerOcean.getVisualSurfaceHeightFast(this.level(), bowX, bowZ, worldTime, 0.0f);
            float yStern = GerstnerOcean.getVisualSurfaceHeightFast(this.level(), sternX, sternZ, worldTime, 0.0f);
            float yStbd = GerstnerOcean.getVisualSurfaceHeightFast(this.level(), stbdX, stbdZ, worldTime, 0.0f);
            float yPort = GerstnerOcean.getVisualSurfaceHeightFast(this.level(), portX, portZ, worldTime, 0.0f);

            double targetWaterLevel = (yBow + yStern + yStbd + yPort) * 0.25;
            targetBoatY = targetWaterLevel - EQUILIBRIUM_DRAFT;
            this.sableSeas$targetWaveY = targetBoatY;

            double deltaYPitch = yBow - yStern;
            targetPitchDegrees = (float) Math.toDegrees(Math.atan2(deltaYPitch, HULL_HALF_LENGTH * 2.0));
            double deltaYRoll = yPort - yStbd;
            targetRollDegrees = (float) Math.toDegrees(Math.atan2(deltaYRoll, HULL_HALF_WIDTH * 2.0));

            this.sableSeas$cachedTargetPitch = targetPitchDegrees;
            this.sableSeas$cachedTargetRoll = targetRollDegrees;
            this.sableSeas$cachedTargetWaterY = targetBoatY;
            this.sableSeas$lastSampleTick = worldTime;
        }

        // When in ocean waves:
        if (this.sableSeas$inWaves || this.sableSeas$tiltHeld) {
            this.outOfControlTicks = 0.0F; // Guarantee player can mount

            // When boat is unpiloted / remote:
            if (!this.isControlledByLocalInstance()) {
                double currentY = this.getY();
                double absDistance = Math.abs(targetBoatY - currentY);
                double dynamicDamping = Math.min(1.0, absDistance / 0.5);

                if (targetBoatY >= currentY) {
                    this.sableSeas$velocityY += 0.241 * dynamicDamping;
                    this.sableSeas$velocityY *= 0.6;
                } else {
                    this.sableSeas$velocityY += -0.041 * dynamicDamping;
                    this.sableSeas$velocityY *= 0.95;
                }

                double heightAboveUnpiloted = currentY - targetBoatY;
                boolean launchCondition = (heightAboveUnpiloted > 0.15 && this.sableSeas$velocityY > 0.08) || (heightAboveUnpiloted > 0.35);
                if (launchCondition && this.sableSeas$ticksSinceContact >= 6) {
                    if (!this.sableSeas$isAirborne) {
                        this.sableSeas$heldPitch = this.sableSeas$currentPitch;
                        this.sableSeas$heldRoll = this.sableSeas$currentRoll;
                        this.sableSeas$tiltHeld = true;
                    }
                    this.sableSeas$isAirborne = true;
                }

                double nextY;
                if (this.sableSeas$isAirborne) {
                    double gravity = 0.04;
                    this.sableSeas$velocityY -= gravity;
                    nextY = currentY + this.sableSeas$velocityY;

                    if (nextY <= targetBoatY) {
                        if (this.sableSeas$isAirborne) {
                            this.sableSeas$ticksSinceContact = 0;
                        }
                        this.sableSeas$isAirborne = false;
                        this.sableSeas$tiltHeld = false;
                        nextY = targetBoatY;
                        if (this.sableSeas$velocityY < -0.11) {
                            sableSeas$spawnTouchdownEffects(this.getX(), targetBoatY, this.getZ());
                        }
                        this.sableSeas$velocityY = 0.0;
                    }
                } else {
                    nextY = currentY + this.sableSeas$velocityY;
                    if (nextY < targetBoatY - 0.12) {
                        nextY = targetBoatY - 0.12;
                        if (this.sableSeas$velocityY < 0.0) this.sableSeas$velocityY = 0.0;
                    } else if (nextY > targetBoatY + 0.30) {
                        nextY = targetBoatY + 0.30;
                    }
                }

                this.setPos(this.getX(), nextY, this.getZ());
                this.setDeltaMovement(this.getDeltaMovement().x, this.sableSeas$velocityY, this.getDeltaMovement().z);
                this.resetFallDistance();
                this.hasImpulse = true;
            }
        }

        // Angular velocity and damping adapting Physics Mod IRigidBody / MixinEntity
        double dampingAdjusterRoll = 1.0 - Math.pow(Math.min(1.0, Math.abs(this.sableSeas$currentRoll) / 130.0), 3.0);
        double dampingAdjusterPitch = 1.0 - Math.pow(Math.min(1.0, Math.abs(this.sableSeas$currentPitch) / 130.0), 3.0);

        if (this.sableSeas$isAirborne) {
            // While airborne over an ocean-wave column (waveFactor > 0.05), hold tilt
            if (waveFactor > 0.05f) {
                if (!this.sableSeas$tiltHeld) {
                    this.sableSeas$heldPitch = this.sableSeas$currentPitch;
                    this.sableSeas$heldRoll = this.sableSeas$currentRoll;
                    this.sableSeas$tiltHeld = true;
                }
                this.sableSeas$currentPitch = BoatTiltMath.holdTilt(this.sableSeas$currentPitch);
                this.sableSeas$currentRoll = BoatTiltMath.holdTilt(this.sableSeas$currentRoll);
                this.sableSeas$velocityPitch = 0.0;
                this.sableSeas$velocityRoll = 0.0;
            } else {
                this.sableSeas$tiltHeld = false;
                this.sableSeas$currentPitch = BoatTiltMath.decayToLevel(this.sableSeas$currentPitch, 0.12f);
                this.sableSeas$currentRoll = BoatTiltMath.decayToLevel(this.sableSeas$currentRoll, 0.12f);
                this.sableSeas$velocityPitch = 0.0;
                this.sableSeas$velocityRoll = 0.0;
            }
        } else {
            this.sableSeas$tiltHeld = false;
            if (this.sableSeas$ticksSinceContact < 10) {
                this.sableSeas$currentPitch = BoatTiltMath.blendToTarget(this.sableSeas$heldPitch, targetPitchDegrees, this.sableSeas$ticksSinceContact, 10);
                this.sableSeas$currentRoll = BoatTiltMath.blendToTarget(this.sableSeas$heldRoll, targetRollDegrees, this.sableSeas$ticksSinceContact, 10);
                this.sableSeas$velocityPitch = 0.0;
                this.sableSeas$velocityRoll = 0.0;
            } else {
                this.sableSeas$velocityRoll += (targetRollDegrees - this.sableSeas$prevRoll) * 0.2;
                this.sableSeas$velocityPitch += (targetPitchDegrees - this.sableSeas$prevPitch) * 0.2;
                this.sableSeas$velocityRoll *= 0.6 * dampingAdjusterRoll;
                this.sableSeas$velocityPitch *= 0.6 * dampingAdjusterPitch;
                this.sableSeas$currentRoll += (float) this.sableSeas$velocityRoll;
                this.sableSeas$currentPitch += (float) this.sableSeas$velocityPitch;
            }
            if (this.sableSeas$ticksSinceContact < 1000) {
                this.sableSeas$ticksSinceContact++;
            }
        }

        // Clamp to prevent unnatural rollover
        this.sableSeas$currentRoll = BoatTiltMath.clampTilt(this.sableSeas$currentRoll, 85.0f);
        this.sableSeas$currentPitch = BoatTiltMath.clampTilt(this.sableSeas$currentPitch, 85.0f);

        this.setXRot(this.sableSeas$currentPitch);

        // Update bow spray particle effects
        this.sableSeas$updateBowSpray();
    }

    @Unique
    private void sableSeas$updateBowSpray() {
        if (!this.level().isClientSide() || this.sableSeas$isAirborne || this.status != Boat.Status.IN_WATER) {
            return;
        }
        Vec3 motion = this.getDeltaMovement();
        double speed = Math.hypot(motion.x, motion.z);
        if (speed < 0.15) {
            return;
        }

        float yawRad = (float) Math.toRadians(this.getYRot());
        double forwardX = -Math.sin(yawRad);
        double forwardZ = Math.cos(yawRad);
        double sideX = Math.cos(yawRad);
        double sideZ = Math.sin(yawRad);

        // Port and starboard bow spray emitter positions
        double bowDist = HULL_HALF_LENGTH * 0.8;
        double sideDist = HULL_HALF_WIDTH * 0.9;
        double stbdX = this.getX() + forwardX * bowDist + sideX * sideDist;
        double stbdZ = this.getZ() + forwardZ * bowDist + sideZ * sideDist;
        double portX = this.getX() + forwardX * bowDist - sideX * sideDist;
        double portZ = this.getZ() + forwardZ * bowDist - sideZ * sideDist;
        double emitY = this.getY() + 0.25;

        // Velocity directed outwards from bow
        double spraySpeed = speed * 0.35;
        this.level().addParticle(
                ParticleTypes.SPLASH,
                stbdX + (this.random.nextDouble() - 0.5) * 0.2,
                emitY,
                stbdZ + (this.random.nextDouble() - 0.5) * 0.2,
                sideX * spraySpeed + (this.random.nextDouble() - 0.5) * 0.1,
                0.1 + this.random.nextDouble() * 0.1,
                sideZ * spraySpeed + (this.random.nextDouble() - 0.5) * 0.1
        );
        this.level().addParticle(
                ParticleTypes.SPLASH,
                portX + (this.random.nextDouble() - 0.5) * 0.2,
                emitY,
                portZ + (this.random.nextDouble() - 0.5) * 0.2,
                -sideX * spraySpeed + (this.random.nextDouble() - 0.5) * 0.1,
                0.1 + this.random.nextDouble() * 0.1,
                -sideZ * spraySpeed + (this.random.nextDouble() - 0.5) * 0.1
        );
    }

    @Unique
    private void sableSeas$spawnTouchdownEffects(double x, double y, double z) {
        Level world = this.level();
        world.playSound(null, x, y, z, SoundEvents.BOAT_PADDLE_WATER, SoundSource.NEUTRAL, 1.2F, 0.9F + 0.2F * this.random.nextFloat());
        if (world instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.SPLASH, x, y + 0.1, z, 14, 0.4, 0.1, 0.4, 0.12);
        } else if (world.isClientSide()) {
            for (int i = 0; i < 8; i++) {
                world.addParticle(
                        ParticleTypes.SPLASH,
                        x + (this.random.nextDouble() - 0.5) * 0.8,
                        y + 0.1,
                        z + (this.random.nextDouble() - 0.5) * 0.8,
                        (this.random.nextDouble() - 0.5) * 0.2,
                        0.15 + this.random.nextDouble() * 0.1,
                        (this.random.nextDouble() - 0.5) * 0.2
                );
            }
        }
    }

    /* =========================================================================
     * Passenger Attachment Point Tilt Transformation
     * ========================================================================= */

    @Inject(method = "getPassengerAttachmentPoint", at = @At("HEAD"), cancellable = true)
    private void injectWavePassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale, CallbackInfoReturnable<Vec3> cir) {
        if (this.sableSeas$inWaves || this.sableSeas$tiltHeld) {
            float f = this.getSinglePassengerXOffset();
            if (this.getPassengers().size() > 1) {
                int i = this.getPassengers().indexOf(passenger);
                f = (i == 0) ? 0.2F : -0.6F;
                if (passenger instanceof Animal) {
                    f += 0.2F;
                }
            }

            double heightOffset = this.getVariant().isRaft()
                    ? (double) (dimensions.height() * 0.8888889F)
                    : (double) (dimensions.height() / 3.0F);

            // Local passenger seat position: (0, heightOffset, f)
            // Transform by hull pitch (around X) and roll (around Z)
            float pitchRad = (float) Math.toRadians(this.sableSeas$currentPitch);
            float rollRad = (float) Math.toRadians(this.sableSeas$currentRoll);

            // Pitch around X:
            double y1 = heightOffset * Math.cos(pitchRad) + f * Math.sin(pitchRad);
            double z1 = -heightOffset * Math.sin(pitchRad) + f * Math.cos(pitchRad);

            // Roll around Z:
            double x2 = -y1 * Math.sin(rollRad);
            double y2 = y1 * Math.cos(rollRad);
            double z2 = z1;

            // Finally rotate by yaw around Y (vanilla convention)
            Vec3 transformed = new Vec3(x2, y2, z2).yRot(-this.getYRot() * (float) (Math.PI / 180.0));
            cir.setReturnValue(transformed);
        }
    }
}
