package com.toin.piratesableseas.mixin;

import com.toin.piratesableseas.SableSeasConfig;
import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.flood.FloodEntityMath;
import com.toin.piratesableseas.ocean.CoastalRefractionMath;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.OceanConfig;
import com.toin.piratesableseas.ocean.OceanCurrents;
import com.toin.piratesableseas.ocean.OceanEnvironment;
import com.toin.piratesableseas.ocean.ReturnCurrentMath;
import com.toin.piratesableseas.ocean.WaveSurgeMath;
import com.toin.piratesableseas.ocean.WaveVec3;
import com.toin.piratesableseas.surf.SurfForces;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hydrodynamic mixin for LivingEntity and Player in NeoForge 1.21.1.
 * <p>
 * Emulates the visual-physical parity of Physics Mod Ocean:
 * <ul>
 *   <li><b>Zero vertical impulses:</b> NO artificial upward forces pushing players or mobs up.</li>
 *   <li><b>100% vanilla swimming & diving:</b> Players and mobs can dive down, explore the seabed, and swim with complete freedom.</li>
 *   <li><b>Horizontal current:</b> Orbital wave velocities impart gentle horizontal drift matching wave swells.</li>
 * </ul>
 */
@Mixin(LivingEntity.class)
public abstract class PlayerWaveMixin extends Entity {

    @Shadow public abstract boolean isFallFlying();
    @Shadow public abstract boolean isDeadOrDying();

    public PlayerWaveMixin(EntityType<?> entityType, Level level) {
        super(entityType, level);
    }

    /**
     * Applies gentle horizontal orbital flow coupling without ANY vertical pushing.
     */
    @Inject(method = "travel", at = @At("HEAD"))
    private void injectWaveHydrodynamics(Vec3 travelVector, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        Level world = self.level();

        if (world == null || world.dimension() != Level.OVERWORLD) {
            return;
        }
        if (HullInteriorQuery.isDryInterior(world, self.getX(), self.getY() + 0.1, self.getZ())
                || HullInteriorQuery.isFloodInterior(world, self.getX(), self.getY() + 0.1, self.getZ())) {
            float feet = HullInteriorQuery.floodLevelAt(world, self.getX(), self.getY() + 0.1, self.getZ());
            boolean inWater = FloodEntityMath.inWater(feet);
            if (!inWater) self.setSwimming(false);
            if (feet > 0 && !inWater && !self.isSpectator() && !self.isFallFlying()
                    && self.getVehicle() == null && !(self instanceof Player player && player.getAbilities().flying)) {
                Vec3 velocity = self.getDeltaMovement();
                double factor = FloodEntityMath.wadingFactor(feet);
                self.setDeltaMovement(velocity.x * factor, velocity.y, velocity.z * factor);
            }
            return;
        }

        if (self.isSpectator() || self.isDeadOrDying() || self.isFallFlying() || self.getVehicle() != null) {
            return;
        }

        if (self instanceof Player player && player.getAbilities().flying) {
            return;
        }

        double posX = self.getX();
        double posY = self.getY();
        double posZ = self.getZ();
        double seaLevel = GerstnerOcean.getSeaLevel();

        // Fast altitude check around sea level
        if (posY > seaLevel + 25.0 || posY < seaLevel - 40.0) {
            return;
        }

        long worldTime = world.getGameTime();
        float partialTick = world.isClientSide() ? GerstnerOcean.getCurrentPartialTick() : 0.0f;
        boolean waveColumn = GerstnerOcean.isWaveColumn(world, posX, posZ);
        boolean inWater = self.isInWater();
        float waveHeight = 0.0f;
        if (waveColumn) {
            waveHeight = GerstnerOcean.getVisualSurfaceHeight(world, posX, posZ, worldTime, partialTick);
            if (!inWater) {
                inWater = posY <= waveHeight;
            }
        }

        // The waves of a beach bring their own pull and push. The older shore currents rest there.
        boolean surf = SurfForces.living(self, inWater, waveColumn ? waveHeight : GerstnerOcean.getRestSurfaceHeight(), partialTick);
        double[] coastal = ReturnCurrentMath.sample(world, posX, posZ, worldTime, partialTick);
        if (inWater && !surf && !world.isClientSide() && posY >= seaLevel - 3.0) {
            double speed = ReturnCurrentMath.speed(coastal);
            if (speed > 0.0) {
                self.setDeltaMovement(self.getDeltaMovement().add(-coastal[5] * speed, 0.0, -coastal[6] * speed));
            }
        }

        // Stop stale swimming state when not actually in water (e.g. running on a beach)
        if (!inWater && self.isSwimming()) {
            self.setSwimming(false);
        }

        // Only if entity is touching or submerged in water
        if (inWater && waveColumn) {
            WaveVec3 flowVel = GerstnerOcean.getWaterFlowVelocity(world, posX, posZ, worldTime, partialTick);
            double flowTickX = flowVel.x() / GerstnerOcean.TICKS_PER_SECOND;
            double flowTickZ = flowVel.z() / GerstnerOcean.TICKS_PER_SECOND;

            Vec3 motion = self.getDeltaMovement();

            // Apply GENTLE horizontal orbital current drift (0.02)
            // motion.y is completely UNTOUCHED: no upward pushes, no elevator effect!
            Vec3 updatedMotion = new Vec3(
                    motion.x + flowTickX * 0.02,
                    motion.y,
                    motion.z + flowTickZ * 0.02
            );

            float waveFactor = OceanEnvironment.getWaveFactor(world, posX, posZ);
            OceanConfig cfg = com.toin.piratesableseas.ocean.RegionalSea.config(posX,posZ);
            if (OceanCurrents.isEnabled()) {
                long seed = cfg.seed();
                OceanCurrents.Current current = OceanCurrents.sampleWithShore(seed, posX, posZ, worldTime, waveFactor);
                double k = (self.isSwimming() || !self.onGround()) ? 0.15 : 0.08;
                updatedMotion = updatedMotion.add(current.vx() * k, 0.0, current.vz() * k);
            }

            CoastalRefractionMath.RefractedDirection wave = OceanEnvironment.getRefractedWaveDirection(world, posX, posZ);
            if (wave.shoreWeight() > 0.0 && !surf) {
                // Refracted waves carry swimmers towards the nearest beach
                double m17 = ReturnCurrentMath.m17Scale(coastal);
                updatedMotion = updatedMotion.add(wave.dirX() * wave.shoreWeight() * 0.005 * m17, 0.0, wave.dirZ() * wave.shoreWeight() * 0.005 * m17);
            }

            if (SableSeasConfig.Resolved.enableWaveSurge() && !surf) {
                // Only the ocean's own waves run that way. The water that moves by itself carries the swimmer on its own.
                double aheadX = posX - wave.dirX() * WaveSurgeMath.SAMPLE_DISTANCE_AHEAD, aheadZ = posZ - wave.dirZ() * WaveSurgeMath.SAMPLE_DISTANCE_AHEAD;
                float waveHeightAhead = GerstnerOcean.getVisualSurfaceHeight(
                        world,
                        aheadX,
                        aheadZ,
                        worldTime,
                        partialTick
                ) - com.toin.piratesableseas.water.LiveWater.added(world, aheadX, aheadZ, worldTime + (double) partialTick);
                WaveSurgeMath.SurgeVelocity surge = WaveSurgeMath.computeSurge(
                        waveHeight - com.toin.piratesableseas.water.LiveWater.added(world, posX, posZ, worldTime + (double) partialTick),
                        waveHeightAhead,
                        GerstnerOcean.getSeaLevel(),
                        wave.dirX(), // refracted wave travel direction (opposite the wind vector in open ocean)
                        wave.dirZ(),
                        waveFactor,
                        SableSeasConfig.Resolved.waveSurgeMultiplier()
                );
                updatedMotion = updatedMotion.add(surge.vx(), 0.0, surge.vz());
            }

            self.setDeltaMovement(updatedMotion);

            // Dynamic sprint swimming transition: ONLY when sufficiently submerged in deep water
            // Prevents swimming on beaches, shallow water, or when running along the coast!
            double waterDepth = waveHeight - posY;
            if (self.isSprinting() && !self.isPassenger()) {
                if (waterDepth >= 1.0 && (!self.onGround() || waterDepth >= 1.3)) {
                    self.setSwimming(true);
                } else if (self.isSwimming() && waterDepth < 0.6) {
                    self.setSwimming(false);
                }
            } else if (self.isSwimming() && waterDepth < 0.6) {
                self.setSwimming(false);
            }
        }
    }

    @org.spongepowered.asm.mixin.Unique
    private boolean pirate_sable_seas$wasInWater = false;
    @org.spongepowered.asm.mixin.Unique
    private double pirate_sable_seas$maxAirborneFall = 0.0;
    @org.spongepowered.asm.mixin.Unique
    private double pirate_sable_seas$prevMotionY = 0.0;
    @org.spongepowered.asm.mixin.Unique
    private float pirate_sable_seas$prevFallDistance = 0.0f;

    @Inject(method = "tick", at = @At("HEAD"))
    private void injectCaptureAirborneState(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        this.pirate_sable_seas$prevMotionY = self.getDeltaMovement().y;
        this.pirate_sable_seas$prevFallDistance = self.fallDistance;
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void sableseas$trackWaterEntry(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        Level world = self.level();
        if (world == null || world.dimension() != Level.OVERWORLD) return;
        if (self.isSpectator() || self.isDeadOrDying()) {
            return;
        }

        boolean inWater = self.isInWater();
        if (!inWater && !HullInteriorQuery.isDryInterior(world, self.getX(), self.getY() + 0.1, self.getZ())) {
            double seaLevel = GerstnerOcean.getSeaLevel();
            double py = self.getY();
            if (py <= seaLevel + 6.0 + com.toin.piratesableseas.ocean.SeaSwell.peak(world) && py >= seaLevel - 30.0 && GerstnerOcean.isWaveColumn(world, self.getX(), self.getZ())) {
                float waveY = GerstnerOcean.getVisualSurfaceHeight(world, self.getX(), self.getZ(), world.getGameTime(), 0.0f);
                if (py <= waveY + 0.35) {
                    inWater = true;
                }
            }
        }

        if (!inWater) {
            this.pirate_sable_seas$maxAirborneFall = Math.max(
                    this.pirate_sable_seas$maxAirborneFall,
                    (double) Math.max(self.fallDistance, this.pirate_sable_seas$prevFallDistance)
            );
        }

        boolean wasInWater = this.pirate_sable_seas$wasInWater;
        this.pirate_sable_seas$wasInWater = inWater;

        // Player water entry splash: scales with fall height and entity tallness, with fixed standard human weight
        if (!wasInWater && inWater) {
            if (HullInteriorQuery.isDryForWaterTransition(self, false)) {
                this.pirate_sable_seas$wasInWater = false;
                this.pirate_sable_seas$maxAirborneFall = 0.0;
                return;
            }
            double entryVy = this.pirate_sable_seas$prevMotionY;
            double fallDist = Math.max((double) this.pirate_sable_seas$prevFallDistance, this.pirate_sable_seas$maxAirborneFall);
            double fallFromVel = (entryVy < 0.0) ? (entryVy * entryVy) / (2.0 * 0.08 * 9.81) : 0.0;
            double fallHeight = Math.max(0.5, Math.max(fallDist, fallFromVel));

            if (entryVy < -0.08 || fallHeight > 0.25 || Math.abs(self.getDeltaMovement().y) > 0.15) {
                // 1. Fall height: from tracked fall distance or vertical kinetic velocity
                double fallScale = Math.min(3.5, Math.max(0.6, Math.sqrt(fallHeight / 2.0)));

                // 2. Object tallness: entity bounding box height (standard human player = 1.8m)
                double tallness = Math.max(0.4, (double) self.getBbHeight());
                double tallnessScale = Math.min(2.5, Math.max(0.5, tallness / 1.8));

                // 3. Weight: constant standard human mass for players (1.0)
                double massScale = 1.0;

                double splashFactor = massScale * fallScale * tallnessScale;

                float volume = Math.min(2.5f, (float) (0.65f + 0.35f * splashFactor));
                float pitch = Math.max(0.45f, (float) (1.10f - 0.15f * splashFactor + Math.random() * 0.10));

                float pTick = world.isClientSide() ? GerstnerOcean.getCurrentPartialTick() : 0.0f;
                double waveSurfaceY = GerstnerOcean.getVisualSurfaceHeight(world, self.getX(), self.getZ(), world.getGameTime(), pTick);
                double splashY = Math.max(self.getY(), waveSurfaceY) + 0.15;

                if (world instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                    serverLevel.playSound(
                            null,
                            self.getX(), self.getY() + 0.1, self.getZ(),
                            net.minecraft.sounds.SoundEvents.PLAYER_SPLASH,
                            net.minecraft.sounds.SoundSource.PLAYERS,
                            volume, pitch
                    );
                    if (fallHeight > 2.5) {
                        serverLevel.playSound(
                                null,
                                self.getX(), self.getY() + 0.1, self.getZ(),
                                net.minecraft.sounds.SoundEvents.GENERIC_SPLASH,
                                net.minecraft.sounds.SoundSource.PLAYERS,
                                volume * 0.85f, pitch * 0.90f
                        );
                    }
                } else if (world.isClientSide()) {
                    world.playLocalSound(
                            self.getX(), self.getY() + 0.1, self.getZ(),
                            net.minecraft.sounds.SoundEvents.PLAYER_SPLASH,
                            net.minecraft.sounds.SoundSource.PLAYERS,
                            volume, pitch, false
                    );
                }

                // Dynamic particle count and spread based on fall height, tallness, and weight
                // Higher, taller, heavier objects push water higher and farther!
                int count = (int) (22 * splashFactor);
                count = Math.max(16, Math.min(100, count));

                for (int i = 0; i < count; i++) {
                    double angle = Math.random() * Math.PI * 2.0;
                    double radSpeed = (0.30 + Math.random() * 0.28) * Math.min(3.0, Math.sqrt(splashFactor));
                    double jx = Math.cos(angle) * radSpeed;
                    double jy = (0.42 + Math.random() * 0.35) * Math.min(3.5, splashFactor * 0.95);
                    double jz = Math.sin(angle) * radSpeed;

                    if (world instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                        serverLevel.sendParticles(
                                net.minecraft.core.particles.ParticleTypes.SPLASH,
                                self.getX(), splashY, self.getZ(),
                                0,
                                jx, jy, jz,
                                0.22 * Math.min(2.0, splashFactor)
                        );
                        if (i % 4 == 0) {
                            serverLevel.sendParticles(
                                    net.minecraft.core.particles.ParticleTypes.CLOUD,
                                    self.getX(), splashY, self.getZ(),
                                    0,
                                    jx * 0.35, jy * 0.30, jz * 0.35,
                                    0.03
                            );
                        }
                    } else if (world.isClientSide()) {
                        world.addParticle(
                                net.minecraft.core.particles.ParticleTypes.SPLASH,
                                self.getX(), splashY, self.getZ(),
                                jx, jy, jz
                        );
                        if (i % 4 == 0) {
                            world.addParticle(
                                    net.minecraft.core.particles.ParticleTypes.CLOUD,
                                    self.getX(), splashY, self.getZ(),
                                    jx * 0.35, jy * 0.30, jz * 0.35
                            );
                        }
                    }
                }
            }
            this.pirate_sable_seas$maxAirborneFall = 0.0;
        }
    }
}
