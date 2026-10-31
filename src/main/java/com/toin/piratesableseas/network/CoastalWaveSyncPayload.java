package com.toin.piratesableseas.network;

import com.toin.piratesableseas.SableSeasMod;
import com.toin.piratesableseas.ocean.CoastalWaveField;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server-owned, bounded shoreline geometry; clients never rescan terrain to reproduce it. */
public record CoastalWaveSyncPayload(ResourceLocation dimension, int seaLevel, long chunkKey, long revision,
                                     long activeFrom, long expiresAt, int[] nodes) implements CustomPacketPayload {

    public static final Type<CoastalWaveSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SableSeasMod.MOD_ID, "coastal_wave_sync"));
    public static final StreamCodec<FriendlyByteBuf, CoastalWaveSyncPayload> STREAM_CODEC =
            CustomPacketPayload.codec(CoastalWaveSyncPayload::write, CoastalWaveSyncPayload::new);

    public CoastalWaveSyncPayload(FriendlyByteBuf buf) {
        this(buf.readResourceLocation(), buf.readInt(), buf.readLong(), buf.readLong(),
                buf.readLong(), buf.readLong(), readNodes(buf));
    }

    private static int[] readNodes(FriendlyByteBuf buf) {
        int size = buf.readVarInt();
        if (size != 0 && size != 256) throw new IllegalArgumentException("Invalid coastal grid size");
        int[] nodes = new int[size];
        for (int i = 0; i < size; i++) nodes[i] = buf.readVarInt();
        return nodes;
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeInt(seaLevel);
        buf.writeLong(chunkKey);
        buf.writeLong(revision);
        buf.writeLong(activeFrom);
        buf.writeLong(expiresAt);
        buf.writeVarInt(nodes.length);
        for (int node : nodes) buf.writeVarInt(node);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CoastalWaveSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> CoastalWaveField.accept(context.player().level(), payload));
    }
}
