package com.toin.piratesableseas.mixin;

import com.toin.piratesableseas.hull.HullInteriorManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.sublevel.plot.LevelPlot", remap = false)
public abstract class HullPlotMixin {
    @Inject(method = "onBlockChange", at = @At("TAIL"), remap = false)
    private void sableseas$refreshInteriorAfterEdit(BlockPos pos, BlockState state, CallbackInfo ci) {
        HullInteriorManager.plotChanged(this, pos, state);
        com.toin.piratesableseas.hull.HullGlassRevision.changed(this);
    }
}
