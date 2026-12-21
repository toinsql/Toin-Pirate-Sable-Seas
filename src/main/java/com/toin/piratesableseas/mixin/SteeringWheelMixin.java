package com.toin.piratesableseas.mixin;

import com.toin.piratesableseas.navigation.Navigation;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="dev.simulated_team.simulated.content.blocks.steering_wheel.SteeringWheelBlockEntity",remap=false)
abstract class SteeringWheelMixin {
    @Shadow public abstract float getAngle();

    @Inject(method="tick",at=@At("TAIL"))
    private void sableseas$steer(CallbackInfo ci) {
        Navigation.wheel((BlockEntity)(Object)this,getAngle());
    }
}
