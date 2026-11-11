package com.toin.piratesableseas.mixin.client;

import com.toin.piratesableseas.hull.HullInteriorQuery;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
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

    @Inject(method = "playLocalSound(DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFZ)V",
            at = @At("HEAD"), cancellable = true)
    private void sableseas$filterDryWaterSound(double x, double y, double z, SoundEvent sound,
            SoundSource source, float volume, float pitch, boolean delay, CallbackInfo ci) {
        boolean transition = sound == SoundEvents.AMBIENT_UNDERWATER_ENTER || sound == SoundEvents.AMBIENT_UNDERWATER_EXIT;
        if (!transition && sound != SoundEvents.WATER_AMBIENT && sound != SoundEvents.PLAYER_SWIM
                && sound != SoundEvents.GENERIC_SWIM && sound != SoundEvents.PLAYER_SPLASH
                && sound != SoundEvents.PLAYER_SPLASH_HIGH_SPEED && sound != SoundEvents.GENERIC_SPLASH
                && sound != SoundEvents.BOAT_PADDLE_WATER) return;
        ClientLevel level = (ClientLevel) (Object) this;
        if (HullInteriorQuery.isDryInterior(level, x, y, z)
                || HullInteriorQuery.isDryInterior(level, x, y + 0.1, z)) {
            ci.cancel();
            return;
        }
        // LocalPlayer plays entry/exit sounds at its feet based on the eye transition.
        if (transition) {
            var player = Minecraft.getInstance().player;
            if (player != null && player.level() == level && x == player.getX() && z == player.getZ()
                    && HullInteriorQuery.isDryInterior(level, x, player.getEyeY(), z)) ci.cancel();
        }
    }
}
