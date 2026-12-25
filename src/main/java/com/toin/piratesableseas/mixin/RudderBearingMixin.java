package com.toin.piratesableseas.mixin;

import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.toin.piratesableseas.navigation.RudderDrive;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=MechanicalBearingBlockEntity.class, remap=false)
abstract class RudderBearingMixin {
    @org.spongepowered.asm.mixin.Shadow protected double sequencedAngleLimit;
    @org.spongepowered.asm.mixin.Shadow protected float angle;
    @org.spongepowered.asm.mixin.Unique private boolean sableseas$sequence;

    @Inject(method="isNearInitialAngle",at=@At("HEAD"),cancellable=true)
    private void sableseas$home(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> ci) {
        var home=RudderDrive.home((MechanicalBearingBlockEntity)(Object)this,angle);
        if(home!=null) ci.setReturnValue(home);
    }

    @Inject(method="onSpeedChanged",at=@At("TAIL"))
    private void sableseas$sequence(float previous,CallbackInfo ci) {
        sableseas$sequence=sequencedAngleLimit>=0;
    }

    @Inject(method="getAngularSpeed",at=@At("RETURN"),cancellable=true)
    private void sableseas$gear(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Float> ci) {
        if(ci.getReturnValueF()==0 || !RudderDrive.geared((MechanicalBearingBlockEntity)(Object)this)) return;
        if(sableseas$sequence) {
            // Scale the last fractional step too. Otherwise each reversal drifts away from neutral.
            if(sequencedAngleLimit>=0) sequencedAngleLimit*=.25;
            sableseas$sequence=false;
        }
        ci.setReturnValue(ci.getReturnValueF()*.25f);
    }

    @Inject(method="tick", at=@At("TAIL"))
    private void sableseas$steer(CallbackInfo ci) {
        RudderDrive.tick((MechanicalBearingBlockEntity)(Object)this,angle);
    }
}
