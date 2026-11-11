package com.toin.piratesableseas.mixin.client;

import com.toin.piratesableseas.hull.HullInteriorQuery;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ParticleEngine.class)
public abstract class DryHullParticleMixin {
    @Shadow protected ClientLevel level;

    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void sableseas$filterWaterParticles(ParticleOptions options, double x, double y, double z,
            double vx, double vy, double vz, CallbackInfoReturnable<Particle> cir) {
        ParticleType<?> type = options.getType();
        if ((type == ParticleTypes.UNDERWATER || type == ParticleTypes.SPLASH || type == ParticleTypes.BUBBLE
                || type == ParticleTypes.BUBBLE_POP || type == ParticleTypes.BUBBLE_COLUMN_UP
                || type == ParticleTypes.CURRENT_DOWN || type == ParticleTypes.DRIPPING_WATER
                || type == ParticleTypes.FALLING_WATER || sableseas$isWakeSplash(type))
                && HullInteriorQuery.isDryInterior(level, x, y, z)) {
            cir.setReturnValue(null);
        }
    }

    @org.spongepowered.asm.mixin.Unique
    private static boolean sableseas$isWakeSplash(ParticleType<?> type) {
        if (type instanceof SimpleParticleType) return false;
        var key = BuiltInRegistries.PARTICLE_TYPE.getKey(type);
        return key != null && key.getNamespace().equals("wakes")
                && (key.getPath().equals("splash_cloud") || key.getPath().equals("splash_plane"));
    }
}
