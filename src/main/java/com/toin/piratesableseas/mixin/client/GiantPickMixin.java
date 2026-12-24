package com.toin.piratesableseas.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.toin.piratesableseas.giants.Strike;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The crosshair finds the drawn body of a giant, not a box around it. */
@Mixin(GameRenderer.class)
abstract class GiantPickMixin {
    @ModifyReturnValue(method="pick(Lnet/minecraft/world/entity/Entity;DDF)Lnet/minecraft/world/phys/HitResult;",at=@At("RETURN"))
    private HitResult sableseas$body(HitResult found,Entity who,double blocks,double entities,float partial) {
        var eye=who.getEyePosition(partial);
        var hit=Strike.first(who.level(),eye,eye.add(who.getViewVector(partial).scale(Math.max(entities,blocks))));
        if(hit==null) return found;
        if(found!=null && found.getType()!=HitResult.Type.MISS && found.getLocation().distanceToSqr(eye)<hit.getValue().at().distanceToSqr(eye)) return found;
        return new EntityHitResult(hit.getKey(),hit.getValue().at());
    }
}
