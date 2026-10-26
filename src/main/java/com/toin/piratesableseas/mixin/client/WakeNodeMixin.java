package com.toin.piratesableseas.mixin.client;

import com.toin.piratesableseas.ocean.GerstnerOcean;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Patches Wakes' node position validation so that wake nodes generated on 3D Gerstner waves
 * or within the ocean water column are accepted rather than dropped.
 */
@Mixin(targets = "com.leclowndu93150.wakes.simulation.WakeNode", remap = false)
public abstract class WakeNodeMixin {

    @Shadow public int x;
    @Shadow public int y;
    @Shadow public int z;

    @Inject(method = "validPos(Lnet/minecraft/world/level/Level;)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void sableseas$validOceanPos(Level level, CallbackInfoReturnable<Boolean> cir) {
        if (level != null && level.dimension() == Level.OVERWORLD) {
            int chunkX = this.x >> 4;
            int chunkZ = this.z >> 4;
            if (level.hasChunk(chunkX, chunkZ)) {
                double seaLevel = GerstnerOcean.getSeaLevel();
                BlockPos checkSea = BlockPos.containing(this.x, seaLevel - 1.0, this.z);
                BlockPos checkNode = BlockPos.containing(this.x, this.y, this.z);
                boolean nonSolid = level.getBlockState(checkNode).getCollisionShape(level, checkNode).isEmpty();
                if (nonSolid && (level.getFluidState(checkSea).is(FluidTags.WATER) || level.getFluidState(checkNode).is(FluidTags.WATER))) {
                    cir.setReturnValue(true);
                }
            }
        }
    }
}
