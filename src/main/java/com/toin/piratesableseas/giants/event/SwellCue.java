package com.toin.piratesableseas.giants.event;

import com.toin.piratesableseas.ocean.SeaSwell;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A change of the sea itself, the same on both sides. */
public record SwellCue(SeaSwell.Swell swell) implements CustomPacketPayload {
    public static final Type<SwellCue> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("sableseas","sea_swell"));
    public static final StreamCodec<FriendlyByteBuf,SwellCue> CODEC=StreamCodec.of((b,c)->{
        var s=c.swell;
        b.writeVarInt(s.id()); b.writeByte(s.shape().ordinal());
        for(double d:new double[]{s.x(),s.z(),s.dx(),s.dz(),s.height(),s.width(),s.side()}) b.writeDouble(d);
        b.writeVarLong(s.start()); b.writeVarInt(s.life());
    },b->new SwellCue(new SeaSwell.Swell(b.readVarInt(),SeaSwell.Shape.values()[Math.floorMod(b.readByte(),3)],b.readDouble(),b.readDouble(),b.readDouble(),b.readDouble(),b.readDouble(),b.readDouble(),b.readDouble(),b.readVarLong(),b.readVarInt())));
    @Override public Type<SwellCue> type() { return TYPE; }
    public void handle(IPayloadContext context) { context.enqueueWork(()->SeaSwell.add(context.player().level(),swell)); }

    public static void send(ServerLevel level,SeaSwell.Swell s) {
        SeaSwell.add(level,s);
        PacketDistributor.sendToPlayersInDimension(level,new SwellCue(s));
    }
}
