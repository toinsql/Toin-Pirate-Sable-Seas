package com.toin.piratesableseas.network;

import com.toin.piratesableseas.SableSeasMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.HashMap;

/** Visual state sent to clients tracking the operator, refreshed every server tick. */
public record CapstanAnimationPayload(int entityId, boolean active, boolean approaching, boolean pushing, float yaw) implements CustomPacketPayload {
    public static final Type<CapstanAnimationPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(SableSeasMod.MOD_ID, "capstan_animation"));
    public static final StreamCodec<FriendlyByteBuf, CapstanAnimationPayload> STREAM_CODEC = CustomPacketPayload.codec(CapstanAnimationPayload::write, CapstanAnimationPayload::new);
    private record State(CapstanAnimationPayload payload, long tick) {}
    private static final Map<net.minecraft.world.level.Level, Map<Integer, State>> STATES = new WeakHashMap<>();
    public CapstanAnimationPayload(FriendlyByteBuf buf) { this(buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readFloat()); }
    public void write(FriendlyByteBuf buf) { buf.writeVarInt(entityId); buf.writeBoolean(active); buf.writeBoolean(approaching); buf.writeBoolean(pushing); buf.writeFloat(yaw); }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(CapstanAnimationPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            var level = context.player().level();
            var states = STATES.computeIfAbsent(level, key -> new HashMap<>());
            if (payload.active) states.put(payload.entityId, new State(payload, level.getGameTime()));
            else states.remove(payload.entityId);
        });
    }
    public static CapstanAnimationPayload get(net.minecraft.world.entity.Entity entity) {
        var states = STATES.get(entity.level());
        if (states == null) return null;
        var state = states.get(entity.getId());
        if (state == null) return null;
        if (entity.level().getGameTime() - state.tick > 20) { states.remove(entity.getId()); return null; }
        return state.payload;
    }
}
