package com.toin.piratesableseas.network;

import com.toin.piratesableseas.SableSeasMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A local camera impulse; intensity is calculated by the server from world distance. */
public record AnchorImpactPayload(float amplitude, int durationTicks, float delaySeconds) implements CustomPacketPayload {
    public static final Type<AnchorImpactPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(SableSeasMod.MOD_ID, "anchor_impact"));
    public static final StreamCodec<FriendlyByteBuf, AnchorImpactPayload> STREAM_CODEC = CustomPacketPayload.codec(AnchorImpactPayload::write, AnchorImpactPayload::new);
    public static volatile float clientAmplitude;
    public static volatile int clientDurationTicks;
    public static volatile long clientStartNanos;

    public AnchorImpactPayload(FriendlyByteBuf buf) { this(buf.readFloat(), buf.readVarInt(), buf.readFloat()); }
    public void write(FriendlyByteBuf buf) { buf.writeFloat(amplitude); buf.writeVarInt(durationTicks); buf.writeFloat(delaySeconds); }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(AnchorImpactPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            clientAmplitude = payload.amplitude;
            clientDurationTicks = payload.durationTicks;
            clientStartNanos = System.nanoTime() + (long) (payload.delaySeconds * 1_000_000_000L);
        });
    }
}
