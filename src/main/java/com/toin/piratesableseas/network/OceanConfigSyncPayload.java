package com.toin.piratesableseas.network;

import com.toin.piratesableseas.SableSeasMod;
import com.toin.piratesableseas.ocean.OceanConfig;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * An empty region initializes the global spectrum. A null config removes a regional override.
 */
public record OceanConfigSyncPayload(OceanConfig config,String region) implements CustomPacketPayload {

    public static final Type<OceanConfigSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SableSeasMod.MOD_ID, "ocean_config_sync"));

    public static final StreamCodec<FriendlyByteBuf, OceanConfigSyncPayload> STREAM_CODEC =
            CustomPacketPayload.codec(OceanConfigSyncPayload::write, OceanConfigSyncPayload::new);

    public OceanConfigSyncPayload(OceanConfig config) { this(config,""); }

    public OceanConfigSyncPayload(FriendlyByteBuf buf) {
        this(buf.readBoolean()?new OceanConfig(
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readInt(),
                buf.readDouble(),
                buf.readDouble(), // distance
                buf.readDouble(), // widthScale
                buf.readDouble(), // sharpnessScale
                buf.readLong()
        ):null,buf.readUtf(512));
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeBoolean(config!=null);
        if(config!=null) writeConfig(buf);
        buf.writeUtf(region,512);
    }

    private void writeConfig(FriendlyByteBuf buf) {
        buf.writeDouble(config.heightScale());
        buf.writeDouble(config.speedScale());
        buf.writeDouble(config.steepnessScale());
        buf.writeDouble(config.windAngle());
        buf.writeDouble(config.windSpeed());
        buf.writeInt(config.octaves());
        buf.writeDouble(config.randomness());
        buf.writeDouble(config.distance());
        buf.writeDouble(config.widthScale());
        buf.writeDouble(config.sharpnessScale());
        buf.writeLong(config.seed());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OceanConfigSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            com.toin.piratesableseas.ocean.RegionalSea.receive(payload.region(),payload.config());
        });
    }
}
