package com.toin.piratesableseas.mixin.client;

import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import dev.ryanhcode.sable.sublevel.SubLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

/**
 * Replaces Wakes' legacy flat-water SubLevel ticker with the fully wave-aware
 * hydrodynamic integration in {@link com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler}.
 */
@Mixin(targets = "com.leclowndu93150.wakes.compat.sable.SableCompat", remap = false)
public abstract class WakesSableCompatMixin {

    /**
     * @author Toin
     * @reason Replaced by wave-surface-aware hull tracing in SableSubLevelHandler.
     */
    @Overwrite
    public static void tickSubLevelWake(SubLevel subLevel) {
        SableSubLevelHandler.onSubLevelClientTick(subLevel);
    }
}
