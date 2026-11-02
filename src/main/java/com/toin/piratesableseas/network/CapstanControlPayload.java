package com.toin.piratesableseas.network;

import com.toin.piratesableseas.SableSeasMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Tells the local client whether it is currently operating a capstan. */
public record CapstanControlPayload(boolean active) implements CustomPacketPayload {
    public static final Type<CapstanControlPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SableSeasMod.MOD_ID, "capstan_control"));
    public static final StreamCodec<FriendlyByteBuf, CapstanControlPayload> STREAM_CODEC =
            CustomPacketPayload.codec(CapstanControlPayload::write, CapstanControlPayload::new);
    public static volatile boolean clientActive;

    public CapstanControlPayload(FriendlyByteBuf buf) { this(buf.readBoolean()); }
    public void write(FriendlyByteBuf buf) { buf.writeBoolean(active); }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(CapstanControlPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientActive = payload.active());
    }
}
