package com.toin.piratesableseas.water;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A blow to the water that only the server knows of. Without a direction it goes all around. */
public record WaterCue(double x,double z,float dirX,float dirZ,float radius,float power) implements CustomPacketPayload {
    static final Type<WaterCue> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("sableseas","live_water"));
    static final StreamCodec<FriendlyByteBuf,WaterCue> CODEC=StreamCodec.of((b,c)->{
        b.writeDouble(c.x); b.writeDouble(c.z); b.writeFloat(c.dirX); b.writeFloat(c.dirZ); b.writeFloat(c.radius); b.writeFloat(c.power);
    },b->new WaterCue(b.readDouble(),b.readDouble(),b.readFloat(),b.readFloat(),b.readFloat(),b.readFloat()));
    @Override public Type<WaterCue> type() { return TYPE; }
    void handle(IPayloadContext context) { context.enqueueWork(()->play(context.player().level())); }
    private void play(net.minecraft.world.level.Level level) {
        if(dirX==0 && dirZ==0) LiveWater.splash(level,x,z,radius,power); else LiveWater.push(level,x,z,dirX,dirZ,radius,power);
    }
    /** Moves the water here and for everyone who is near enough to see it. */
    public static void send(ServerLevel level,WaterCue c) {
        if(!WaterConfig.on()) return;
        c.play(level);
        PacketDistributor.sendToPlayersNear(level,null,c.x,level.getSeaLevel(),c.z,240,c);
    }
}
