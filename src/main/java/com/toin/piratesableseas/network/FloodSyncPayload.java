package com.toin.piratesableseas.network;

import com.toin.piratesableseas.SableSeasMod;
import com.toin.piratesableseas.flood.ClientFloodCache;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A complete bounded grid or a set of changed indices in the same grid. */
public record FloodSyncPayload(String shipId, int boxMinX, int boxMinY, int boxMinZ,
        int sizeX, int sizeY, int sizeZ, boolean full, int[] indices, byte[] values,boolean lava) implements CustomPacketPayload {
    public static final int MAX_CELLS = 65536;
    public static final Type<FloodSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SableSeasMod.MOD_ID, "flood_sync"));
    public static final StreamCodec<FriendlyByteBuf, FloodSyncPayload> STREAM_CODEC =
            CustomPacketPayload.codec(FloodSyncPayload::write, FloodSyncPayload::new);

    public FloodSyncPayload(String id,int x,int y,int z,int sx,int sy,int sz,boolean full,int[] indices,byte[] values){
        this(id,x,y,z,sx,sy,sz,full,indices,values,false);
    }
    public FloodSyncPayload {
        if (shipId == null || shipId.isEmpty() || shipId.length() > 128 || indices == null || values == null
                || sizeX <= 0 || sizeY <= 0 || sizeZ <= 0
                || sizeX > MAX_CELLS || sizeY > MAX_CELLS || sizeZ > MAX_CELLS
                || (long) sizeX * sizeY * sizeZ > MAX_CELLS
                || indices.length > MAX_CELLS || values.length > MAX_CELLS)
            throw new IllegalArgumentException("Invalid flood snapshot");
        int count = sizeX * sizeY * sizeZ;
        if (full ? indices.length != 0 || values.length != count : indices.length != values.length)
            throw new IllegalArgumentException("Invalid flood payload lengths");
        for (int index : indices) if (index < 0 || index >= count)
            throw new IllegalArgumentException("Invalid flood index");
    }

    public FloodSyncPayload(FriendlyByteBuf buf) {
        this(ByteBufCodecs.stringUtf8(128).decode(buf), ByteBufCodecs.INT.decode(buf), ByteBufCodecs.INT.decode(buf),
                ByteBufCodecs.INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.BOOL.decode(buf), readIndices(buf), buf.readByteArray(MAX_CELLS),buf.readBoolean());
    }

    private static int[] readIndices(ByteBuf buf) {
        int count = ByteBufCodecs.VAR_INT.decode(buf);
        if (count < 0 || count > MAX_CELLS) throw new IllegalArgumentException("Too many flood indices");
        int[] result = new int[count];
        for (int i = 0; i < count; i++) result[i] = ByteBufCodecs.VAR_INT.decode(buf);
        return result;
    }

    private void write(FriendlyByteBuf buf) {
        ByteBufCodecs.stringUtf8(128).encode(buf, shipId);
        ByteBufCodecs.INT.encode(buf, boxMinX); ByteBufCodecs.INT.encode(buf, boxMinY); ByteBufCodecs.INT.encode(buf, boxMinZ);
        ByteBufCodecs.VAR_INT.encode(buf, sizeX); ByteBufCodecs.VAR_INT.encode(buf, sizeY); ByteBufCodecs.VAR_INT.encode(buf, sizeZ);
        ByteBufCodecs.BOOL.encode(buf, full);
        ByteBufCodecs.VAR_INT.encode(buf, indices.length);
        for (int index : indices) ByteBufCodecs.VAR_INT.encode(buf, index);
        buf.writeByteArray(values);buf.writeBoolean(lava);
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(FloodSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientFloodCache.accept(payload));
    }
}
