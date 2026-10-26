package com.toin.piratesableseas.mixin.client;

import com.toin.piratesableseas.ocean.OceanEnvironment;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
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

    @Unique
    private final BlockPos.MutableBlockPos sableseas$tmpPos = new BlockPos.MutableBlockPos();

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
        if (dir == Direction.UP) {
            this.sableseas$tmpPos.set(x, y, z);
            if (OceanEnvironment.isOpenOceanWaterSurface(world, this.sableseas$tmpPos)) {
                info.setReturnValue(false);
            }
        }
    }
}
