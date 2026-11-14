package com.toin.piratesableseas.mixin.client;

import com.toin.piratesableseas.hull.HullInteriorQuery;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public abstract class DryHullAmbientMixin {
    @Redirect(method = "doAnimateTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/Block;animateTick(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"))
    private void sableseas$filterWaterBlockEffects(Block block, BlockState state,
            net.minecraft.world.level.Level level, BlockPos pos, RandomSource random) {
        if ((state.is(Blocks.WATER) || state.is(Blocks.BUBBLE_COLUMN))
                && HullInteriorQuery.isDryInterior(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)) return;
        block.animateTick(state, level, pos, random);
    }

    @Redirect(method = "doAnimateTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;"))
    private FluidState sableseas$filterAmbientWater(ClientLevel level, BlockPos pos) {
        FluidState fluid = level.getFluidState(pos);
        if (fluid.is(FluidTags.WATER) && HullInteriorQuery.isDryInterior(
                level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)) {
            return Fluids.EMPTY.defaultFluidState();
        }
        return fluid;
    }

    // ClientLevel funnels local and server-sent positional sounds through this method.
    @Inject(method = "playSound(DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFZJ)V",
            at = @At("HEAD"), cancellable = true)
    private void sableseas$filterDryWaterSound(double x, double y, double z, SoundEvent sound,
            SoundSource source, float volume, float pitch, boolean delay, long seed, CallbackInfo ci) {
        boolean transition = sound == SoundEvents.AMBIENT_UNDERWATER_ENTER || sound == SoundEvents.AMBIENT_UNDERWATER_EXIT;
        boolean splash = sableseas$isSplash(sound);
        if (!transition && !splash && sound != SoundEvents.WATER_AMBIENT && sound != SoundEvents.PLAYER_SWIM
                && sound != SoundEvents.GENERIC_SWIM
                && sound != SoundEvents.BOAT_PADDLE_WATER) return;
        ClientLevel level = (ClientLevel) (Object) this;
        if (HullInteriorQuery.isDryInterior(level, x, y, z)
                || HullInteriorQuery.isDryInterior(level, x, y + 0.1, z)) {
            ci.cancel();
            return;
        }
        // LocalPlayer plays entry/exit sounds at its feet based on the eye transition.
        if (transition || splash) {
            var player = Minecraft.getInstance().player;
            // Packet positions are quantized to eighths of a block.
            if (player != null && player.level() == level && Math.abs(x - player.getX()) < 0.125
                    && Math.abs(z - player.getZ()) < 0.125 && Math.abs(y - player.getY()) < 0.25
                    && HullInteriorQuery.isDryForWaterTransition(player, transition)) ci.cancel();
        }
    }

    @Inject(method = "playSeededSound(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V",
            at = @At("HEAD"), cancellable = true)
    private void sableseas$filterEntitySplash(Player listener, Entity entity, Holder<SoundEvent> sound,
            SoundSource source, float volume, float pitch, long seed, CallbackInfo ci) {
        if (sableseas$isSplash(sound.value()) && HullInteriorQuery.isDryForWaterTransition(entity, false)) ci.cancel();
    }

    @Inject(method = "playLocalSound(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V",
            at = @At("HEAD"), cancellable = true)
    private void sableseas$filterLocalEntitySplash(Entity entity, SoundEvent sound,
            SoundSource source, float volume, float pitch, CallbackInfo ci) {
        if (sableseas$isSplash(sound) && HullInteriorQuery.isDryForWaterTransition(entity, false)) ci.cancel();
    }

    @Unique
    private static boolean sableseas$isSplash(SoundEvent sound) {
        return sound == SoundEvents.PLAYER_SPLASH || sound == SoundEvents.PLAYER_SPLASH_HIGH_SPEED
                || sound == SoundEvents.GENERIC_SPLASH;
    }
}
