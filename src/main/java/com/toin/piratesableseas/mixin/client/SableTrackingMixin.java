package com.toin.piratesableseas.mixin.client;

import com.toin.piratesableseas.client.EarlyShipMotion;
import dev.ryanhcode.sable.network.packets.tcp.ClientboundStartTrackingSubLevelPacket;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=ClientboundStartTrackingSubLevelPacket.class,remap=false)
abstract class SableTrackingMixin {
    @Inject(method="handle",at=@At("TAIL"))
    private void sableseas$tracked(CallbackInfo ci) {
        var packet=(ClientboundStartTrackingSubLevelPacket)(Object)this;
        var level=Minecraft.getInstance().level;
        if(level!=null) EarlyShipMotion.tracked(level,packet.plotCoordinate(),packet.gameTick(),packet.subLevelID());
    }
}
