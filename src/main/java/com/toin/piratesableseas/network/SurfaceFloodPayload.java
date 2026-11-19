package com.toin.piratesableseas.network;

import com.toin.piratesableseas.flood.SurfaceFloodData;
import com.toin.piratesableseas.flood.SurfaceFloodGrid;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SurfaceFloodPayload(long[] positions, float[] levels) implements CustomPacketPayload {
    public static final Type<SurfaceFloodPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("sableseas", "surface_flood"));
    public static final StreamCodec<FriendlyByteBuf, SurfaceFloodPayload> STREAM_CODEC = CustomPacketPayload.codec(SurfaceFloodPayload::write, SurfaceFloodPayload::read);
    public SurfaceFloodPayload {
        if (positions.length != levels.length || levels.length > SurfaceFloodGrid.LIMIT) throw new IllegalArgumentException("Invalid surface flood");
        for (float v : levels) if (!Float.isFinite(v) || v < 0 || v > 1) throw new IllegalArgumentException("Invalid surface level");
    }
    private static SurfaceFloodPayload read(FriendlyByteBuf b) {
        int size = b.readVarInt(); if (size < 0 || size > SurfaceFloodGrid.LIMIT) throw new IllegalArgumentException("Too many surface cells");
        long[] pos = new long[size]; float[] values = new float[size];
        for (int i = 0; i < size; i++) { pos[i] = b.readLong(); values[i] = b.readFloat(); }
        return new SurfaceFloodPayload(pos, values);
    }
    private void write(FriendlyByteBuf b) { b.writeVarInt(levels.length); for (int i = 0; i < levels.length; i++) { b.writeLong(positions[i]); b.writeFloat(levels[i]); } }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(SurfaceFloodPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> { SurfaceFloodData.CLIENT.clear(); for (int i = 0; i < payload.levels.length; i++) SurfaceFloodData.CLIENT.put(payload.positions[i], payload.levels[i]); });
    }
}
