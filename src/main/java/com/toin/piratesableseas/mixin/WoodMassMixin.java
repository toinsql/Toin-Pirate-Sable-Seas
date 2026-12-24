package com.toin.piratesableseas.mixin;

import dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Sable drops its whole "light" tag when any mod in the pack breaks #minecraft:logs. Every plank and log then
 * weighs as much as water and wooden ships sink. Wood without a mass of its own gets Sable's intended value here.
 */
@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyHelper", remap = false)
public abstract class WoodMassMixin {
    @Inject(method = "getMass", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private static void sableseas$wood(BlockGetter level, BlockPos pos, BlockState state, CallbackInfoReturnable<Double> cir) {
        if (cir.getReturnValueD() == 1.0 && state.ignitedByLava() && state.instrument() == NoteBlockInstrument.BASS)
            cir.setReturnValue(0.5 * Math.min(1, PhysicsBlockPropertyHelper.getVolume(state)));
    }
}
