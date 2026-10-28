package com.toin.piratesableseas.network;

import com.toin.piratesableseas.SableSeasMod;
import com.toin.piratesableseas.ocean.OceanCurrents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Synchronizes ocean current configuration settings from server to clients.
 */
public record CurrentConfigSyncPayload(
        boolean enabled,
        double strength,
        double scale,
        double timeScale
) implements CustomPacketPayload {

    public static final Type<CurrentConfigSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SableSeasMod.MOD_ID, "current_config_sync"));

    public static final StreamCodec<FriendlyByteBuf, CurrentConfigSyncPayload> STREAM_CODEC =
            CustomPacketPayload.codec(CurrentConfigSyncPayload::write, CurrentConfigSyncPayload::new);

    public static CurrentConfigSyncPayload current() {
        return new CurrentConfigSyncPayload(
                OceanCurrents.isEnabled(),
                OceanCurrents.getStrength(),
                OceanCurrents.getScale(),
                OceanCurrents.getTimeScale()
        );
    }

    public CurrentConfigSyncPayload(FriendlyByteBuf buf) {
        this(buf.readBoolean(), buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeBoolean(enabled);
        buf.writeDouble(strength);
        buf.writeDouble(scale);
        buf.writeDouble(timeScale);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CurrentConfigSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            OceanCurrents.setEnabled(payload.enabled());
            OceanCurrents.setStrength(payload.strength());
            OceanCurrents.setScale(payload.scale());
            OceanCurrents.setTimeScale(payload.timeScale());
        });
    }
}
