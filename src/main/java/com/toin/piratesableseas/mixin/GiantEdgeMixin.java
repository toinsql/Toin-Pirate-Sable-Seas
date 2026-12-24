package com.toin.piratesableseas.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.toin.piratesableseas.giants.*;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Sneaking on the back of a giant: vanilla only looks for blocks under the next step, and would not let the player move. */
@Mixin(Player.class)
abstract class GiantEdgeMixin {
    @ModifyReturnValue(method="canFallAtLeast(DDF)Z",at=@At("RETURN"))
    private boolean sableseas$body(boolean falls,double x,double z,float distance) {
        var self=(Player)(Object)this;
        if(!falls || Giants.in(self.level()).isEmpty()) return falls;
        var b=self.getBoundingBox();
        return !Footing.ground(self,new net.minecraft.world.phys.AABB(b.minX+x,b.minY-distance-.2,b.minZ+z,b.maxX+x,b.minY,b.maxZ+z));
    }
}
