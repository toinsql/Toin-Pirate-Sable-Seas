package com.toin.piratesableseas.network;

import com.toin.piratesableseas.SableSeasMod;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.OceanConfig;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Network packet payload that synchronizes global ocean wave parameters from server to clients.
 */
public record OceanConfigSyncPayload(OceanConfig config) implements CustomPacketPayload {

    public static final Type<OceanConfigSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SableSeasMod.MOD_ID, "ocean_config_sync"));

    public static final StreamCodec<FriendlyByteBuf, OceanConfigSyncPayload> STREAM_CODEC =
            CustomPacketPayload.codec(OceanConfigSyncPayload::write, OceanConfigSyncPayload::new);

    public OceanConfigSyncPayload(FriendlyByteBuf buf) {
        this(new OceanConfig(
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
        ));
    }

    public void write(FriendlyByteBuf buf) {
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
            GerstnerOcean.setConfig(payload.config());
        });
    }
}
