package com.toin.piratesableseas.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Neutralizes Registrate's dev-environment-only {@code IllegalStateException("Found unused register callbacks, see logs")}
 * when launching via NeoForge devlaunch ({@code net.neoforged.devlaunch.Main}).
 * <p>
 * In production/normal launch, {@code isDevEnvironment()} returns false, so Registrate logs a warning,
 * safely clears the unused callbacks, and proceeds normally. In dev launch, Registrate throws an exception,
 * causing NeoForge to revert the registry to VANILLA state and subsequently causing Sodium config errors
 * and missing mod attribute bake crashes.
 */
@Mixin(targets = "com.tterrag.registrate.AbstractRegistrate", remap = false)
public abstract class RegistrateDevFixMixin {

    @Redirect(
            method = "onRegister(Lnet/neoforged/neoforge/registries/RegisterEvent;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/tterrag/registrate/AbstractRegistrate;isDevEnvironment()Z"
            ),
            require = 0
    )
    private boolean sableseas$fakeDevEnvironmentForRegistrate() {
        return false;
    }
}
