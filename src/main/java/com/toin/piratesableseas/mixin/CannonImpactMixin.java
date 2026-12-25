package com.toin.piratesableseas.mixin;

import com.toin.piratesableseas.navigation.NavalCombat;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets={
        "rbasamoyai.createbigcannons.munitions.autocannon.AbstractAutocannonProjectile",
        "rbasamoyai.createbigcannons.munitions.big_cannon.AbstractBigCannonProjectile"
},remap=false)
abstract class CannonImpactMixin {
    // CBC checks its damage settings and indestructible blocks before invoking this permission hook.
    @WrapOperation(method="calculateBlockPenetration",require=0,at=@At(value="INVOKE",
            target="Lrbasamoyai/createbigcannons/munitions/ProjectileDamageHooks;canDamageTerrain(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Z"))
    private boolean sableseas$recordImpact(Level level,BlockPos pos,Operation<Boolean> original) {
        boolean allowed=original.call(level,pos);
        if (allowed && level instanceof ServerLevel server) {
            var shot=(net.minecraft.world.entity.Entity)(Object)this;
            NavalCombat.cannonImpact(server,pos,shot);
            com.toin.piratesableseas.crew.CrewFleet.struck(server,pos,shot);
        }
        return allowed;
    }
}
