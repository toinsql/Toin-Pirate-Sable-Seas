package com.toin.piratesableseas.mixin;

import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.toin.piratesableseas.navigation.RudderDrive;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=MechanicalBearingBlockEntity.class, remap=false)
abstract class RudderBearingMixin {
    @Inject(method="tick", at=@At("TAIL"))
    private void sableseas$steer(CallbackInfo ci) {
        RudderDrive.tick((MechanicalBearingBlockEntity)(Object)this);
    }
}
