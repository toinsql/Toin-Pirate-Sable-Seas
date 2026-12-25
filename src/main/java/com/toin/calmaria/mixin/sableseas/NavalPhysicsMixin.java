package com.toin.calmaria.mixin.sableseas;

import com.toin.calmaria.rest.RestKeeper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The sea of Toin Pirate Sable Seas does not carry a ship that rests. Her raft does. */
@Pseudo
@Mixin(targets="com.toin.piratesableseas.hull.NavalPhysics",remap=false)
public abstract class NavalPhysicsMixin {
    @Inject(method="tick",at=@At("HEAD"),cancellable=true,require=0)
    private static void calmaria$rest(ServerLevel level,ServerSubLevel ship,CallbackInfoReturnable<Boolean> cir) { if(RestKeeper.asleep(ship)) cir.setReturnValue(true); }
}
