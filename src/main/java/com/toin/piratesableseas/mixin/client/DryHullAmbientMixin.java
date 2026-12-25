package com.toin.piratesableseas.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.toin.piratesableseas.client.IrisCompat;
import com.toin.piratesableseas.hull.HullInteriorQuery;
import java.util.function.Predicate;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public abstract class DryHullAmbientMixin {
    @Unique private static final Predicate<Holder<Biome>> SABLESEAS$HAS_AMBIENCE =
            biome -> biome.value().getAmbientParticle().isPresent();

    @Unique private boolean sableseas$useAmbientPalette;

    @Inject(method = "animateTick", at = @At("HEAD"))
    private void sableseas$selectAmbientPalette(int x, int y, int z, CallbackInfo ci) {
        ClientLevel level = (ClientLevel) (Object) this;
        sableseas$useAmbientPalette = !IrisCompat.isShaderPackActive(level.getGameTime());
    }

    /** Fourteen hundred blocks around the player are asked every tick. Bubbles and drips do not care how high the wave stands there. */
    @WrapMethod(method = "animateTick")
    private void sableseas$plainWater(int x, int y, int z, Operation<Void> original) {
        boolean[] plain = com.toin.piratesableseas.ocean.PlainWater.here();
        boolean before = plain[0];
        plain[0] = true;
        try { original.call(x, y, z); }
        finally { plain[0] = before; }
    }

    @ModifyExpressionValue(method = "doAnimateTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;isCollisionShapeFullBlock(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Z"))
    private boolean sableseas$skipEmptyBiomeAmbience(boolean full, int centerX, int centerY, int centerZ,
            int range, RandomSource random, Block marker, BlockPos.MutableBlockPos pos) {
        if (full || !sableseas$useAmbientPalette) return full;

        ClientLevel level = (ClientLevel) (Object) this;
        int x = pos.getX() - 2, y = pos.getY() - 2, z = pos.getZ() - 2;
        // All eight possible biome quart cells must be in the same section.
        if ((x & 15) >= 12 || (y & 15) >= 12 || (z & 15) >= 12
                || level.isOutsideBuildHeight(y) || level.isOutsideBuildHeight(y + 4)) return false;

        var chunk = level.getChunk(x >> 4, z >> 4, ChunkStatus.BIOMES, false);
        if (chunk == null || chunk.getSection(level.getSectionIndex(y)).getBiomes()
                .maybeHas(SABLESEAS$HAS_AMBIENCE)) return false;

        return true;
    }

    @WrapOperation(method = "doAnimateTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/Block;animateTick(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"))
    private void sableseas$filterWaterBlockEffects(Block block, BlockState state,
            Level level, BlockPos pos, RandomSource random, Operation<Void> original) {
        if ((state.is(Blocks.WATER) || state.is(Blocks.BUBBLE_COLUMN))
                && HullInteriorQuery.isDryInterior(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)) return;
        // Blueprint may already have redirected this call to dispatch its animate tick event.
        original.call(block, state, level, pos, random);
    }

    @WrapOperation(method = "doAnimateTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;"))
    private FluidState sableseas$filterAmbientWater(ClientLevel level, BlockPos pos, Operation<FluidState> original) {
        FluidState fluid = original.call(level, pos);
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
