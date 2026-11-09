package com.toin.piratesableseas.network;

import com.toin.piratesableseas.SableSeasMod;
import com.toin.piratesableseas.ocean.FoamSettings;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Synchronizes ocean foam settings from server to clients.
 */
public record FoamConfigSyncPayload(FoamSettings settings) implements CustomPacketPayload {

    public static final Type<FoamConfigSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SableSeasMod.MOD_ID, "foam_config_sync"));

    public static final StreamCodec<FriendlyByteBuf, FoamConfigSyncPayload> STREAM_CODEC =
            CustomPacketPayload.codec(FoamConfigSyncPayload::write, FoamConfigSyncPayload::new);

    public FoamConfigSyncPayload(FriendlyByteBuf buf) {
        this(readSettings(buf));
    }

    private static FoamSettings readSettings(FriendlyByteBuf buf) {
        double density = buf.readDouble();
        double opacity = buf.readDouble();
        double contrast = buf.readDouble();
        double scale = buf.readDouble();
        double height = buf.readDouble();
        double concentration = buf.readDouble();
        double spacing = buf.readDouble();
        double lifetime = buf.readDouble();
        double strength = buf.readDouble();
        double drift = buf.readableBytes() >= 8 ? buf.readDouble() : 1.0;
        double mixing = buf.readableBytes() >= 8 ? buf.readDouble() : 1.0;
        double stretch = buf.readableBytes() >= 8 ? buf.readDouble() : 1.0;
        double brightness = buf.readableBytes() >= 8 ? buf.readDouble() : 1.0;
        return new FoamSettings(density, opacity, contrast, scale, height, concentration, spacing, lifetime, strength, drift, mixing, stretch, brightness);
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeDouble(settings.density());
        buf.writeDouble(settings.opacity());
        buf.writeDouble(settings.contrast());
        buf.writeDouble(settings.textureScale());
        buf.writeDouble(settings.heightGain());
        buf.writeDouble(settings.concentration());
        buf.writeDouble(settings.spacing());
        buf.writeDouble(settings.lifetime());
        buf.writeDouble(settings.strength());
        buf.writeDouble(settings.drift());
        buf.writeDouble(settings.mixing());
        buf.writeDouble(settings.stretch());
        buf.writeDouble(settings.brightness());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(FoamConfigSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> FoamSettings.set(payload.settings()));
    }
}
