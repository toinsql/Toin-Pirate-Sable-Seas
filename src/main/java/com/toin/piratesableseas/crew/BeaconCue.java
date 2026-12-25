package com.toin.piratesableseas.crew;

import io.netty.buffer.ByteBuf;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A lamp that throws a turning light over the sea. Said again every two seconds while it burns. */
public record BeaconCue(BlockPos lamp) implements CustomPacketPayload {
    static final int LIFE=70;
    static final Type<BeaconCue> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("sableseas","beacon"));
    static final StreamCodec<ByteBuf,BeaconCue> CODEC=BlockPos.STREAM_CODEC.map(BeaconCue::new,BeaconCue::lamp);
    /** Client side: plot position of the lamp and the last tick it was seen burning. */
    private static final Map<BlockPos,Long> burning=new HashMap<>();
    @Override public Type<BeaconCue> type() { return TYPE; }

    void handle(IPayloadContext context) { context.enqueueWork(()->burning.put(lamp,context.player().level().getGameTime())); }
    public static Set<BlockPos> burning(long now) {
        if(!burning.isEmpty()) burning.values().removeIf(at->now-at>LIFE || now<at);
        return burning.keySet();
    }
    public static void forget() { burning.clear(); }
}
