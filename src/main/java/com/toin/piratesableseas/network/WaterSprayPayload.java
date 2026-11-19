package com.toin.piratesableseas.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Positions and velocities are world space, or plot space when shipId is nonempty. */
public record WaterSprayPayload(String shipId, double x, double y, double z, double vx, double vy, double vz, boolean leak) implements CustomPacketPayload {
    public static final Type<WaterSprayPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("sableseas", "water_spray"));
    public static final StreamCodec<FriendlyByteBuf, WaterSprayPayload> STREAM_CODEC = CustomPacketPayload.codec(WaterSprayPayload::write, WaterSprayPayload::new);
    public WaterSprayPayload {
        if (shipId.length() > 128 || !Double.isFinite(x + y + z + vx + vy + vz) || Math.abs(vx) + Math.abs(vy) + Math.abs(vz) > 5) throw new IllegalArgumentException("Invalid spray");
    }
    private WaterSprayPayload(FriendlyByteBuf b) { this(b.readUtf(128), b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat(), b.readFloat(), b.readFloat(), b.readBoolean()); }
    private void write(FriendlyByteBuf b) { b.writeUtf(shipId, 128); b.writeDouble(x); b.writeDouble(y); b.writeDouble(z); b.writeFloat((float) vx); b.writeFloat((float) vy); b.writeFloat((float) vz); b.writeBoolean(leak); }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(WaterSprayPayload p, IPayloadContext context) {
        context.enqueueWork(() -> com.toin.piratesableseas.client.WaterSprayRenderer.emit(p));
    }
}
