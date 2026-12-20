package com.toin.piratesableseas.navigation;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SheetInput(boolean increase, boolean trim) implements CustomPacketPayload {
    public static final Type<SheetInput> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("sableseas","sheet_input"));
    public static final StreamCodec<FriendlyByteBuf,SheetInput> CODEC =
            CustomPacketPayload.codec(SheetInput::write,SheetInput::new);
    private SheetInput(FriendlyByteBuf b) { this(b.readBoolean(),b.readBoolean()); }
    private void write(FriendlyByteBuf b) { b.writeBoolean(increase).writeBoolean(trim); }
    @Override public Type<SheetInput> type() { return TYPE; }
    public static void handle(SheetInput input,IPayloadContext context) {
        context.enqueueWork(() -> SheetTool.scroll(context.player(),input));
    }
}
