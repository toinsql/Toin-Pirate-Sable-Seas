package com.toin.calmaria.mixin;

import com.toin.calmaria.Settings;
import com.toin.calmaria.crowd.Boxes;
import dev.ryanhcode.sable.api.math.OrientedBoundingBox3d;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Boxes that are plainly apart get their answer at once. It is the same one that the full check gives. */
@Mixin(value=OrientedBoundingBox3d.class,remap=false)
public abstract class BoxMixin {
    @Inject(method="sat(Ldev/ryanhcode/sable/api/math/OrientedBoundingBox3d;Ldev/ryanhcode/sable/api/math/OrientedBoundingBox3d;Lorg/joml/Vector3d;)Lorg/joml/Vector3d;",at=@At("HEAD"),cancellable=true)
    private static void calmaria$apart(OrientedBoundingBox3d a,OrientedBoundingBox3d b,Vector3d out,CallbackInfoReturnable<Vector3d> cir) {
        if(Settings.lightTouch() && Boxes.apart(a.getPosition(),a.getDimensions(),a.getOrientation(),b.getPosition(),b.getDimensions(),b.getOrientation())) cir.setReturnValue(out.zero());
    }
}
