package com.toin.piratesableseas.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.toin.piratesableseas.client.EarlyShipMotion;
import dev.ryanhcode.sable.network.packets.ClientboundSableSnapshotDualPacket;
import dev.ryanhcode.sable.network.packets.PacketReceiveMode;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import java.util.List;

@Mixin(value=ClientboundSableSnapshotDualPacket.class,remap=false)
abstract class SableSnapshotMixin {
    @Shadow @Final private int interpolationTick;

    @ModifyExpressionValue(method="handleClient(Lnet/minecraft/world/level/Level;Ldev/ryanhcode/sable/network/packets/PacketReceiveMode;)V",
            at=@At(value="FIELD",target="Ldev/ryanhcode/sable/network/packets/ClientboundSableSnapshotDualPacket;entries:Ljava/util/List;"))
    private List<ClientboundSableSnapshotDualPacket.Entry> sableseas$ready(
            List<ClientboundSableSnapshotDualPacket.Entry> entries,Level level,PacketReceiveMode mode) {
        return EarlyShipMotion.ready(entries,level,interpolationTick,mode);
    }
}
