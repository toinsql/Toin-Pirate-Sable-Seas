package com.toin.piratesableseas.mixin.client;

import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.ocean.OceanEnvironment;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Culls the top surface face of vanilla water blocks in Sodium's chunk meshing
 * exclusively where dynamic ocean waves are active.
 * <p>
 * Preserves vanilla water rendering everywhere else (rivers, swamps, inland lakes,
 * waterfalls, player-placed water outside oceans, and Sable ship sublevels).
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.DefaultFluidRenderer", remap = false)
public abstract class SodiumFluidRenderMixin {

    @Unique private static final ThreadLocal<BlockPos.MutableBlockPos> SABLESEAS$POS =
            ThreadLocal.withInitial(BlockPos.MutableBlockPos::new);

    @Inject(at = @At("HEAD"), method = "isSideExposed", remap = false, cancellable = true)
    private void sableseas$isSideExposed(
            BlockAndTintGetter world,
            int x,
            int y,
            int z,
            Direction dir,
            float height,
            CallbackInfoReturnable<Boolean> info
    ) {
        // The slice and tick-published hull/pose snapshot are read-only on meshing workers.
        // Meshes are not rebuilt when a hull moves. CalmHullWater owns the sea surface around hulls for that reason.
        Level level = world instanceof Level l ? l
                : world instanceof SodiumLevelSliceAccessor slice ? slice.sableseas$getLevel()
                : world instanceof RenderChunkRegionAccessor region ? region.sableseas$getLevel() : null;
        if (dir == Direction.UP && level != null) {
            var fluid = world.getFluidState(SABLESEAS$POS.get().set(x, y, z));
            if (fluid.is(FluidTags.WATER)
                    && com.toin.piratesableseas.client.CalmHullWater.takes(level, x, y, z, fluid.isSource())) {
                info.setReturnValue(false);
                return;
            }
        }
        if (level != null && (world.getFluidState(SABLESEAS$POS.get().set(x, y, z)).is(FluidTags.WATER)
                        && HullInteriorQuery.isDryBlockClientSnapshot(level, x, y, z)
                || world.getFluidState(SABLESEAS$POS.get().set(x, y, z)).is(FluidTags.LAVA)
                        && HullInteriorQuery.isLavaDisplacedClientSnapshot(level, x, y, z))) {
            info.setReturnValue(false);
            return;
        }
        if (dir != Direction.UP) return;
        if (OceanEnvironment.isOpenOceanWaterSurface(world, x, y, z)) {
            if (level != null) com.toin.piratesableseas.client.StillSeaTops.swept(x, y, z);
            info.setReturnValue(false);
        } else if (level != null) com.toin.piratesableseas.client.StillSeaTops.kept(x, y, z);
    }
}
