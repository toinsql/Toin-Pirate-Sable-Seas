package com.toin.calmaria.mixin.sableseas;

import com.toin.calmaria.rest.RestKeeper;
import com.toin.piratesableseas.flood.FloodBuoyancyMath;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Whatever water lies in the hold of a ship that rests stays as it is until she wakes. */
@Pseudo
@Mixin(targets="com.toin.piratesableseas.flood.ShipFloodManager",remap=false)
public abstract class ShipFloodMixin {
    @Inject(method="tick",at=@At("HEAD"),cancellable=true,require=0)
    private static void calmaria$rest(ServerLevel level,Object ship,long time,CallbackInfoReturnable<FloodBuoyancyMath.Hydrostatics> cir) { if(ship instanceof ServerSubLevel s && RestKeeper.asleep(s)) cir.setReturnValue(FloodBuoyancyMath.DRY); }
}
