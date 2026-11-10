package com.toin.piratesableseas.mixin.client;

import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.world.LevelSlice", remap = false)
public interface SodiumLevelSliceAccessor {
    @Accessor(value = "level", remap = false) ClientLevel sableseas$getLevel();
}
