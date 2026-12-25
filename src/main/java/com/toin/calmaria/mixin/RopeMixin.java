package com.toin.calmaria.mixin;

import com.toin.calmaria.rest.Ropes;
import dev.ryanhcode.sable.api.physics.object.rope.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=RopePhysicsObject.class,remap=false)
public abstract class RopeMixin {
    @Inject(method="setAttachment",at=@At("HEAD"))
    private void calmaria$tie(RopeHandle.AttachmentPoint end,Vector3dc at,ServerSubLevel ship,CallbackInfo ci) { Ropes.tie((RopePhysicsObject)(Object)this,end==RopeHandle.AttachmentPoint.START,ship); }
    @Inject(method="remove",at=@At("HEAD"))
    private void calmaria$cut(CallbackInfo ci) { Ropes.cut((RopePhysicsObject)(Object)this); }
}
