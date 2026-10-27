package com.toin.piratesableseas.network;

import com.toin.piratesableseas.SableSeasMod;
import com.toin.piratesableseas.ocean.OceanEnvironment;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Network packet synchronizing lake and bay enclosure amplitude factors from server to client.
 */
public record LakeEnclosureSyncPayload(long[] chunkKeys, byte[] amplitudes) implements CustomPacketPayload {

    public static final Type<LakeEnclosureSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SableSeasMod.MOD_ID, "lake_enclosure_sync"));

    public static final StreamCodec<FriendlyByteBuf, LakeEnclosureSyncPayload> STREAM_CODEC =
            CustomPacketPayload.codec(LakeEnclosureSyncPayload::write, LakeEnclosureSyncPayload::new);

    public LakeEnclosureSyncPayload(FriendlyByteBuf buf) {
        this(buf.readLongArray(), ByteBufCodecs.BYTE_ARRAY.decode(buf));
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeLongArray(chunkKeys);
        ByteBufCodecs.BYTE_ARRAY.encode(buf, amplitudes);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(LakeEnclosureSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            OceanEnvironment.putClientLakeEnclosures(payload.chunkKeys(), payload.amplitudes());
        });
    }
}
