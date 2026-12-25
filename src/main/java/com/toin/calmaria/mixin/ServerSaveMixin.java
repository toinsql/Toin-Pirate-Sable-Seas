package com.toin.calmaria.mixin;

import com.toin.calmaria.Slices;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftServer.class)
public abstract class ServerSaveMixin {
    @Inject(method="saveEverything",at=@At("HEAD"))
    private void calmaria$begin(boolean quiet,boolean flush,boolean forced,CallbackInfoReturnable<Boolean> cir) { Slices.begin(flush,forced); }
    @Inject(method="saveEverything",at=@At("RETURN"))
    private void calmaria$end(boolean quiet,boolean flush,boolean forced,CallbackInfoReturnable<Boolean> cir) { Slices.end(); }
}
