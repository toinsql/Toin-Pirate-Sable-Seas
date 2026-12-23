package com.toin.piratesableseas.navigation;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.util.*;

/** Only external providers need sampling. NeoForge synchronizes the static server config. */
public record WindSample(ResourceLocation dimension,BlockPos point,float factor,long expires) implements CustomPacketPayload {
    public static final Type<WindSample> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("sableseas","local_wind"));
    public static final StreamCodec<FriendlyByteBuf,WindSample> CODEC=CustomPacketPayload.codec(WindSample::write,WindSample::new);
    private static final Map<BlockPos,WindSample> CLIENT=new LinkedHashMap<>();
    private WindSample(FriendlyByteBuf b){this(b.readResourceLocation(),b.readBlockPos(),b.readFloat(),b.readLong());}
    private void write(FriendlyByteBuf b){b.writeResourceLocation(dimension);b.writeBlockPos(point);b.writeFloat(factor);b.writeLong(expires);}
    public Type<WindSample> type(){return TYPE;}
    public static void clear(){CLIENT.clear();}
    public static void handle(WindSample msg,IPayloadContext ctx){
        ctx.enqueueWork(()->{
            if(CLIENT.size()>=2048)CLIENT.remove(CLIENT.keySet().iterator().next());
            CLIENT.put(msg.point,msg);
        });
    }
    static double lookup(Level level,BlockPos point){
        var sample=CLIENT.get(point);
        return sample==null || level.getGameTime()>sample.expires || !level.dimension().location().equals(sample.dimension)
                ?1:sample.factor;
    }
    static void send(ServerLevel level,BlockPos key,BlockPos world) {
        var packet=new WindSample(level.dimension().location(),key,(float)WindZones.external(level,world),level.getGameTime()+15);
        for(var p:level.players())if(p.distanceToSqr(world.getCenter())<128*128)
            PacketDistributor.sendToPlayer(p,packet);
    }
}
