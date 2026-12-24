package com.toin.piratesableseas.giants.event;

import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** What an event looks and sounds like around a place, sent again every second while it lasts. left 0 takes it away. */
public record SeaMood(int id,Kind kind,Vec3 centre,float radius,int left,float power,Vec3 way) implements CustomPacketPayload {
    public enum Kind { NONE,GHOST,HAIL,SIRENS,MILK,ELMO,SPOUT,LANTERNS,SHOAL,SHADOW,BOIL,WAVE }
    public static final Type<SeaMood> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("sableseas","sea_mood"));
    public static final StreamCodec<FriendlyByteBuf,SeaMood> CODEC=StreamCodec.of((b,m)->{
        b.writeVarInt(m.id); b.writeByte(m.kind.ordinal()); b.writeVec3(m.centre); b.writeFloat(m.radius); b.writeVarInt(m.left); b.writeFloat(m.power); b.writeVec3(m.way);
    },b->new SeaMood(b.readVarInt(),Kind.values()[Math.floorMod(b.readByte(),Kind.values().length)],b.readVec3(),b.readFloat(),b.readVarInt(),b.readFloat(),b.readVec3()));
    /** Set by the client. */
    public static Consumer<SeaMood> show=m->{};
    @Override public Type<SeaMood> type() { return TYPE; }
    public void handle(IPayloadContext context) { context.enqueueWork(()->show.accept(this)); }
}
