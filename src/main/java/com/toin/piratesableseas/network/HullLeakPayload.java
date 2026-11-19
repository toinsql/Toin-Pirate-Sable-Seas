package com.toin.piratesableseas.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Updates the pressure at a persistent hull puncture, in plot coordinates. */
public record HullLeakPayload(String shipId, long pos, float head) implements CustomPacketPayload {
    public static final Type<HullLeakPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("sableseas", "hull_leak"));
    public static final StreamCodec<FriendlyByteBuf, HullLeakPayload> STREAM_CODEC =
            CustomPacketPayload.codec(HullLeakPayload::write, HullLeakPayload::new);

    public HullLeakPayload {
        if (shipId.length() > 128 || !Float.isFinite(head) || head <= 0 || head > 4)
            throw new IllegalArgumentException("Invalid hull leak");
    }

    private HullLeakPayload(FriendlyByteBuf buf) {
        this(buf.readUtf(128), buf.readLong(), buf.readFloat());
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeUtf(shipId, 128);
        buf.writeLong(pos);
        buf.writeFloat(head);
    }

    @Override public Type<HullLeakPayload> type() { return TYPE; }

    public static void handle(HullLeakPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.toin.piratesableseas.client.HullDamageRenderer.refreshLeak(payload));
    }
}
