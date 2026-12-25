package com.toin.calmaria.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.toin.calmaria.*;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.system.SubLevelTrackingSystem;
import net.minecraft.world.entity.player.Player;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=SubLevelTrackingSystem.class,remap=false)
public abstract class TrackingMixin {
    @WrapMethod(method="tick")
    private void calmaria$tick(SubLevelContainer container,Operation<Void> original) {
        long begin=System.nanoTime();
        original.call(container);
        Meter.add(Meter.Phase.TRACKING,Meter.since(begin));
    }
    // ------------------------------------------------------------ who is told about which ship
    @WrapMethod(method="shouldLoad")
    private boolean calmaria$reach(Player player,Vector3dc at,Operation<Boolean> original) {
        if(!original.call(player,at)) return false;
        double reach=Reach.of(player)+calmaria$slack;
        return at.distanceSquared(player.getX(),player.getY(),player.getZ())<reach*reach;
    }
    /** A ship that bobs on the edge is not sent over and over: she has to go a good way further before she is taken away. */
    @Unique private double calmaria$slack;
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Ldev/ryanhcode/sable/sublevel/system/SubLevelTrackingSystem;shouldLoad(Lnet/minecraft/world/entity/player/Player;Lorg/joml/Vector3dc;)Z",ordinal=0))
    private boolean calmaria$leave(SubLevelTrackingSystem self,Player player,Vector3dc at,Operation<Boolean> original) {
        calmaria$slack=32;
        try { return original.call(self,player,at); } finally { calmaria$slack=0; }
    }
}
