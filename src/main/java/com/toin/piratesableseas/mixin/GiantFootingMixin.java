package com.toin.piratesableseas.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.toin.piratesableseas.giants.Footing;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The bodies of the giants join the entities that something moving can bump into. */
@Mixin(Entity.class)
abstract class GiantFootingMixin {
    @ModifyExpressionValue(method="collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/Level;getEntityCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private List<VoxelShape> sableseas$bodies(List<VoxelShape> known,@Local(argsOnly=true) Vec3 motion) {
        return Footing.add((Entity)(Object)this,motion,known);
    }
}
