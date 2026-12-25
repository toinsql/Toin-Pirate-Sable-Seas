package com.toin.calmaria.mixin.sableseas;

import com.toin.calmaria.rest.RestKeeper;
import com.toin.piratesableseas.navigation.RigEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A mooring rope between ships that rest together pulls at nobody. */
@Pseudo
@Mixin(targets="com.toin.piratesableseas.navigation.Moorings",remap=false)
public abstract class MooringsMixin {
    @Inject(method="tick",at=@At("HEAD"),cancellable=true,require=0)
    private static void calmaria$rest(ServerLevel level,RigEntity bollard,CallbackInfo ci) { if(Sable.HELPER.getContaining(level,bollard.getBlockPos()) instanceof ServerSubLevel ship && RestKeeper.asleep(ship)) ci.cancel(); }
}
