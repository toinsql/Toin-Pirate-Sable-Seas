package com.toin.piratesableseas.mixin.client;

import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.ocean.OceanEnvironment;
import net.minecraft.client.renderer.block.LiquidBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Culls the top surface face of vanilla water blocks in vanilla Minecraft chunk meshing
 * exclusively where dynamic ocean waves are active.
 * <p>
 * Preserves vanilla water rendering everywhere else (rivers, swamps, inland lakes,
 * waterfalls, player-placed water outside oceans, and Sable ship sublevels).
 */
@Mixin(LiquidBlockRenderer.class)
public abstract class VanillaFluidRenderMixin {

    @Inject(at = @At("HEAD"), method = "isFaceOccludedByNeighbor", cancellable = true)
    private static void sableseas$isFaceOccludedByNeighbor(
            BlockGetter blockGetter,
            BlockPos blockPos,
            Direction direction,
            float height,
            BlockState blockState,
            CallbackInfoReturnable<Boolean> info
    ) {
        // Worker threads read only the tick-published immutable hull/pose snapshot.
        // Meshes are not rebuilt when a hull moves. CalmHullWater owns the sea surface around hulls for that reason.
        Level level = blockGetter instanceof Level l ? l
                : blockGetter instanceof RenderChunkRegionAccessor region ? region.sableseas$getLevel()
                : blockGetter instanceof SodiumLevelSliceAccessor slice ? slice.sableseas$getLevel() : null;
        if (direction == Direction.UP && level != null && blockGetter.getFluidState(blockPos).is(FluidTags.WATER)
                && com.toin.piratesableseas.client.CalmHullWater.takes(level, blockPos.getX(), blockPos.getY(),
                        blockPos.getZ(), blockGetter.getFluidState(blockPos).isSource())) {
            info.setReturnValue(true);
            return;
        }
        if (level != null && (blockGetter.getFluidState(blockPos).is(FluidTags.WATER)
                        && HullInteriorQuery.isDryBlockClientSnapshot(
                                level, blockPos.getX(), blockPos.getY(), blockPos.getZ())
                || blockGetter.getFluidState(blockPos).is(FluidTags.LAVA)
                        && HullInteriorQuery.isLavaDisplacedClientSnapshot(
                                level, blockPos.getX(), blockPos.getY(), blockPos.getZ()))) {
            info.setReturnValue(true);
            return;
        }
        if (direction != Direction.UP) return;
        if (OceanEnvironment.isOpenOceanWaterSurface(blockGetter, blockPos)) {
            if (level != null) com.toin.piratesableseas.client.StillSeaTops.swept(blockPos.getX(), blockPos.getY(), blockPos.getZ());
            info.setReturnValue(true);
        } else if (level != null) com.toin.piratesableseas.client.StillSeaTops.kept(blockPos.getX(), blockPos.getY(), blockPos.getZ());
    }
}
