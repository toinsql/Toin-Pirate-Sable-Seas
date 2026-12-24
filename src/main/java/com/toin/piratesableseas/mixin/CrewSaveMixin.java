package com.toin.piratesableseas.mixin;

import com.toin.piratesableseas.crew.CrewFleet;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.serialization.SubLevelSerializer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The crew travels inside the ship's save, so it is written at the same moment as the hull. */
@Mixin(value=SubLevelSerializer.class,remap=false)
abstract class CrewSaveMixin {
    @Inject(method="toData",at=@At("HEAD"))
    private static void sableseas$packCrew(ServerSubLevel ship,java.util.List<java.util.UUID> chain,CallbackInfoReturnable<?> done) {
        CrewFleet.saving(ship);
    }
}
