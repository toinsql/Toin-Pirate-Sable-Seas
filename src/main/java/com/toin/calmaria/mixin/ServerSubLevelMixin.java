package com.toin.calmaria.mixin;

import com.toin.calmaria.rest.RestKeeper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nothing on board a resting ship works out forces. */
@Mixin(value=ServerSubLevel.class,remap=false)
public abstract class ServerSubLevelMixin {
    @Inject(method={"updateMergedMassData","prePhysicsTickBegin","prePhysicsTick","applyQueuedForces"},at=@At("HEAD"),cancellable=true)
    private void calmaria$rest(CallbackInfo ci) { if(RestKeeper.asleep((ServerSubLevel)(Object)this)) ci.cancel(); }
}
