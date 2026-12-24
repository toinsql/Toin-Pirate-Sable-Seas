package com.toin.piratesableseas.giants;

import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** One cue for the client's effects. a and b are places or directions, whatever the kind says. */
public record Fx(Kind kind,Vec3 a,Vec3 b,float power,int color,int life,int entity) implements CustomPacketPayload {
    public enum Kind {
        /** Crown of water at a, power is its radius. */ SPLASH,
        /** Foam ring that opens on the sea. */ RING,
        /** Drops thrown from a along b. */ SPRAY,
        /** Lightning from a to b. */ BOLT,
        /** Light from a to b, as wide as power. */ BEAM,
        /** Dark cloud. */ INK,
        /** Pale cloud. */ MIST,
        /** Shell of pressure that opens around a. */ SHOCK,
        /** Chips and splinters. */ DEBRIS,
        /** Blood, in the air or in the water. */ BLOOD,
        /** Air rising from a. */ BUBBLES,
        /** White or coloured screen. */ FLASH,
        /** Camera, by distance from a. */ SHAKE,
        /** A ball of light that breathes. */ GLOW,
        /** Sparks. */ SPARKS,
        /** Fire and smoke. */ BLAST,
        /** Big words on the screen: entity is an index into the titles. */ TITLE,
        /** Column of water, steam or fire that climbs from a to b. */ JET,
        /** Tints the whole view for a while. */ TINT,
        /** A ball that flies from a to a+b in its life, with an arc as high as power, and smokes. */ SHOT
    }
    static final Type<Fx> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("sableseas","giant_fx"));
    static final StreamCodec<FriendlyByteBuf,Fx> CODEC=StreamCodec.of((b,f)->{
        b.writeByte(f.kind.ordinal());
        b.writeVec3(f.a);
        b.writeFloat((float)f.b.x); b.writeFloat((float)f.b.y); b.writeFloat((float)f.b.z);
        b.writeFloat(f.power); b.writeInt(f.color); b.writeVarInt(f.life); b.writeVarInt(f.entity);
    },b->new Fx(Kind.values()[Math.floorMod(b.readByte(),Kind.values().length)],b.readVec3(),new Vec3(b.readFloat(),b.readFloat(),b.readFloat()),
            b.readFloat(),b.readInt(),b.readVarInt(),b.readVarInt()));
    /** Set by the client. */
    public static Consumer<Fx> show=f->{};
    @Override public Type<Fx> type() { return TYPE; }
    void handle(IPayloadContext context) { context.enqueueWork(()->{ water(context.player().level()); show.accept(this); }); }
    /** A crown of water leaves a crater, and rings that run. Both sides get them from the same cue. */
    private void water(net.minecraft.world.level.Level level) {
        if(kind==Kind.SPLASH && Math.abs(a.y-level.getSeaLevel())<9) com.toin.piratesableseas.water.LiveWater.splash(level,a.x,a.z,Math.max(2,power*.55),Math.min(4.6,power*.22));
    }

    /** b is relative to a for the ones with an end, so that floats stay exact far from spawn. */
    public static void send(ServerLevel level,Kind kind,Vec3 a,Vec3 b,double power,int color,int life,int entity) {
        var cue=new Fx(kind,a,b,(float)power,color,life,entity);
        cue.water(level);
        PacketDistributor.sendToPlayersNear(level,null,a.x,a.y,a.z,220,cue);
    }
    public static void send(ServerLevel level,Kind kind,Vec3 a,Vec3 b,double power,int color,int life) { send(level,kind,a,b,power,color,life,0); }
    public static void send(ServerLevel level,Kind kind,Vec3 a,double power) { send(level,kind,a,Vec3.ZERO,power,0xffffff,20,0); }
}
