package com.toin.piratesableseas.network;

import com.toin.piratesableseas.SableSeasMod;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Forward input is used only for players assigned to a capstan by the server. */
public record CapstanInputPayload(boolean forward) implements CustomPacketPayload {
    public static final Type<CapstanInputPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SableSeasMod.MOD_ID, "capstan_input"));
    public static final StreamCodec<FriendlyByteBuf, CapstanInputPayload> STREAM_CODEC =
            CustomPacketPayload.codec(CapstanInputPayload::write, CapstanInputPayload::new);
    private record Input(boolean forward, long tick) {}
    private static final Map<ServerPlayer, Input> INPUTS = new WeakHashMap<>();

    public CapstanInputPayload(FriendlyByteBuf buf) { this(buf.readBoolean()); }
    public void write(FriendlyByteBuf buf) { buf.writeBoolean(forward); }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(CapstanInputPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                INPUTS.put(player, new Input(payload.forward(), player.serverLevel().getGameTime()));
            }
        });
    }
    public static boolean isForward(ServerPlayer player) {
        Input input = INPUTS.get(player);
        return input != null && input.forward() && player.serverLevel().getGameTime() - input.tick() <= 10;
    }
    public static void clear(ServerPlayer player) { INPUTS.remove(player); }
}
