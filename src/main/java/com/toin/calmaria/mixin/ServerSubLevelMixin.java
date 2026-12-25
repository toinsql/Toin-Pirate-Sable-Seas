package com.toin.calmaria.mixin;

import com.toin.calmaria.rest.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nothing on board a resting ship works out forces. */
@Mixin(value=ServerSubLevel.class,remap=false)
public abstract class ServerSubLevelMixin implements Body {
    @Unique private boolean calmaria$out;
    @Override public boolean calmaria$out() { return calmaria$out; }
    @Override public void calmaria$out(boolean out) { calmaria$out=out; }

    @Inject(method={"updateMergedMassData","prePhysicsTickBegin","prePhysicsTick","applyQueuedForces"},at=@At("HEAD"),cancellable=true)
    private void calmaria$rest(CallbackInfo ci) { if(calmaria$out || RestKeeper.asleep((ServerSubLevel)(Object)this)) ci.cancel(); }
}
