package com.toin.piratesableseas.mixin;

import com.toin.piratesableseas.ocean.GerstnerOcean;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Directly curves vanilla water blocks by overriding fluid surface height at the source.
 * <p>
 * This replaces flat water block geometry with the analytical Gerstner wave heightfield
 * directly inside Minecraft and Sodium chunk meshing:
 * <ul>
 *   <li>NO separate mesh rendered above or below the world.</li>
 *   <li>The actual vanilla water blocks undulate into 3D rolling waves.</li>
 *   <li>Eliminates flat water slicing through wave troughs.</li>
 *   <li>100% compatible with biome tints, animated textures, and underwater visibility.</li>
 * </ul>
 */
@Mixin(FluidState.class)
public abstract class FluidStateWaveMixin {

    @Shadow public abstract boolean is(TagKey<Fluid> tag);

    /**
     * Displaces the top face height of ocean surface water blocks according to the Gerstner wave function.
     */
    @Inject(method = "getHeight", at = @At("RETURN"), cancellable = true)
    private void injectGerstnerWaveHeight(BlockGetter level, BlockPos pos, CallbackInfoReturnable<Float> cir) {
        if (!this.is(FluidTags.WATER)) {
            return;
        }

        if (level == null || pos == null) {
            return;
        }

        double seaLevel = GerstnerOcean.getSeaLevel();
        int posY = pos.getY();

        // Only modify surface water blocks around sea level (seaLevel - 1 to seaLevel + 1)
        if (posY < seaLevel - 2.0 || posY > seaLevel + 2.0) {
            return;
        }

        // Only displace the surface water block (i.e. where air or non-water is directly above)
        BlockPos abovePos = pos.above();
        FluidState aboveFluid = level.getFluidState(abovePos);
        if (aboveFluid.is(FluidTags.WATER)) {
            // Internal water column: remains a solid full block
            return;
        }

        long worldTime = GerstnerOcean.getCurrentWorldTime();
        double posX = pos.getX();
        double posZ = pos.getZ();

        // Compute exact Gerstner wave elevation at this world column
        double waveElevation = seaLevel + GerstnerOcean.getWaveHeight(posX, posZ, worldTime);

        // Fluid height relative to this block's base Y
        float heightInBlock = (float) (waveElevation - posY);

        // Clamp to a healthy minimum so water geometry never completely inverts
        heightInBlock = Math.max(0.12f, heightInBlock);

        cir.setReturnValue(heightInBlock);
    }
}
