package com.toin.calmaria.mixin;

import com.toin.calmaria.water.Colliders;
import dev.ryanhcode.sable.api.physics.callback.BlockSubLevelCollisionCallback;
import dev.ryanhcode.sable.physics.impl.rapier.Rapier3D;
import dev.ryanhcode.sable.physics.impl.rapier.collider.RapierVoxelColliderData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=Rapier3D.class,remap=false)
public abstract class Rapier3DMixin {
    @Inject(method="createVoxelColliderEntry",at=@At("RETURN"))
    private static void calmaria$learn(double friction,double volume,double restitution,boolean liquid,BlockSubLevelCollisionCallback callback,CallbackInfoReturnable<RapierVoxelColliderData> cir) {
        Colliders.learn(cir.getReturnValue().handle(),volume,liquid);
    }
}
