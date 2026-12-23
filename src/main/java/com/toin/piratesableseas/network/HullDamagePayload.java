package com.toin.piratesableseas.network;

import com.toin.piratesableseas.hull.HullDamageData;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record HullDamagePayload(List<HullDamageData.Damage> entries) implements CustomPacketPayload {
    public static final Type<HullDamagePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("sableseas", "hull_damage"));
    public static final StreamCodec<FriendlyByteBuf, HullDamagePayload> STREAM_CODEC = CustomPacketPayload.codec(HullDamagePayload::write, HullDamagePayload::read);
    public static final Map<Long, HullDamageData.Damage> CLIENT = new HashMap<>();
    public HullDamagePayload { entries = List.copyOf(entries); if (entries.size() > HullDamageData.LIMIT) throw new IllegalArgumentException("Too many breaches"); }
    private static HullDamagePayload read(FriendlyByteBuf b) {
        int size = b.readVarInt(); if (size < 0 || size > HullDamageData.LIMIT) throw new IllegalArgumentException("Invalid breach count");
        var entries = new java.util.ArrayList<HullDamageData.Damage>(size);
        for (int i = 0; i < size; i++) {
            long pos = b.readLong(); String id = b.readUtf(128); int face = b.readUnsignedByte(), patches = b.readVarInt();
            String block = b.readUtf(128);
            if (face < 2 || face > 5 || (patches & ~0x3fffc) != 0) throw new IllegalArgumentException("Invalid breach face");
            entries.add(new HullDamageData.Damage(pos, id, Direction.from3DDataValue(face), patches, block));
        }
        return new HullDamagePayload(entries);
    }
    private void write(FriendlyByteBuf b) {
        b.writeVarInt(entries.size());
        for (var d : entries) { b.writeLong(d.pos()); b.writeUtf(d.shipId(), 128); b.writeByte(d.outside().get3DDataValue()); b.writeVarInt(d.patches()); b.writeUtf(d.blockId(), 128); }
    }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(HullDamagePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> { CLIENT.clear(); for (var d : payload.entries) CLIENT.put(d.pos(), d); });
    }
}
