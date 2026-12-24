package com.toin.piratesableseas.mixin.client;

import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.hull.HullInteriorQuery;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Ensures client-side fluid queries see
 * the dynamic 3D Gerstner wave ocean surface rather than flat vanilla water blocks.
 */
@Mixin(Level.class)
public abstract class LevelWaveMixin {

    private static final ThreadLocal<Boolean> SABLESEAS$GUARD = ThreadLocal.withInitial(() -> Boolean.FALSE);

    @Inject(method = "getFluidState", at = @At("HEAD"), cancellable = true)
    private void sableseas$oceanWaveFluidState(BlockPos pos, CallbackInfoReturnable<FluidState> cir) {
        if (SABLESEAS$GUARD.get()) {
            return;
        }

        Level self = (Level) (Object) this;
        if (!self.isClientSide() || self.dimension() != Level.OVERWORLD) {
            return;
        }

        double seaLevel = GerstnerOcean.getSeaLevel();
        int py = pos.getY();
        if (py < seaLevel - 6 || py > seaLevel + 6 && py > seaLevel + 6 + com.toin.piratesableseas.ocean.SeaSwell.peak(self)) {
            return;
        }

        int chunkX = pos.getX() >> 4;
        int chunkZ = pos.getZ() >> 4;
        if (!self.hasChunk(chunkX, chunkZ)) {
            return;
        }

        // Match the visual hull mask before synthesizing any wave fluid; preserve lava.
        if (HullInteriorQuery.isDryInteriorClientSnapshot(self, pos.getX() + 0.5,
                pos.getY() + 0.5, pos.getZ() + 0.5)) {
            FluidState existing = self.getChunk(chunkX, chunkZ).getFluidState(pos);
            if (existing.is(FluidTags.WATER) || existing.isEmpty()) cir.setReturnValue(Fluids.EMPTY.defaultFluidState());
            return;
        }

        SABLESEAS$GUARD.set(Boolean.TRUE);
        try {
            double x = pos.getX() + 0.5, z = pos.getZ() + 0.5;
            float factor = GerstnerOcean.getWaveFactor(self, x, z);
            if (!(factor > GerstnerOcean.MIN_ACTIVE_FACTOR)) {
                return;
            }

            LevelChunk chunk = self.getChunk(chunkX, chunkZ);
            if (chunk == null) {
                return;
            }

            BlockPos checkSea = BlockPos.containing(pos.getX(), seaLevel - 1.0, pos.getZ());
            if (!chunk.getFluidState(checkSea).is(FluidTags.WATER)) {
                return;
            }

            // smoothSwell is nonnegative. Below the rounded rest height no inverse solve is needed, unless something digs a hole.
            double dent = com.toin.piratesableseas.ocean.SeaSwell.height(self, x, z, self.getGameTime()) * factor;
            if (dent >= 0 && py < (float) GerstnerOcean.getRestSurfaceHeight() || py < GerstnerOcean.toVisualSurfaceHeight(
                    GerstnerOcean.getWaveHeight(x, z, self.getGameTime(), 0.0f), factor) + dent) {
                if (chunk.getBlockState(pos).getCollisionShape(self, pos).isEmpty()) {
                    cir.setReturnValue(Fluids.WATER.getSource(false));
                }
            } else if (py < seaLevel) {
                // Only cull vanilla sea-level water blocks in troughs; preserve player-placed water above sea level
                cir.setReturnValue(Fluids.EMPTY.defaultFluidState());
            }
        } finally {
            SABLESEAS$GUARD.set(Boolean.FALSE);
        }
    }
}
