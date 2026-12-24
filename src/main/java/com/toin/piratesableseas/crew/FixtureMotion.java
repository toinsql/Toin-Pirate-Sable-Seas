package com.toin.piratesableseas.crew;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Where a gun points or how far the rudder is over. Twenty bytes instead of a block entity resend. */
public record FixtureMotion(BlockPos pos,float yaw,float pitch,int drill) implements CustomPacketPayload {
    static final Type<FixtureMotion> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("sableseas","fixture_motion"));
    static final StreamCodec<ByteBuf,FixtureMotion> CODEC=StreamCodec.composite(BlockPos.STREAM_CODEC,FixtureMotion::pos,
            ByteBufCodecs.FLOAT,FixtureMotion::yaw,ByteBufCodecs.FLOAT,FixtureMotion::pitch,
            ByteBufCodecs.INT,FixtureMotion::drill,FixtureMotion::new);
    @Override public Type<FixtureMotion> type() { return TYPE; }

    static void send(ServerLevel level,FixtureEntity core) {
        int drill=core.phase | Math.clamp(core.phaseTicks,0,0x3fff)<<4 | Math.clamp(core.phaseLength,0,0x3fff)<<18;
        broadcast(level,core.getBlockPos(),new FixtureMotion(core.getBlockPos(),core.wantedYaw,core.wantedPitch,drill));
    }
    static void broadcast(ServerLevel level,BlockPos pos,CustomPacketPayload packet) {
        if(!(Sable.HELPER.getContaining(level,pos) instanceof ServerSubLevel ship)) {
            PacketDistributor.sendToPlayersTrackingChunk(level,new net.minecraft.world.level.ChunkPos(pos),packet);
            return;
        }
        for(var id:ship.getTrackingPlayers())
            if(level.getPlayerByUUID(id) instanceof ServerPlayer player) PacketDistributor.sendToPlayer(player,packet);
    }
    void handle(IPayloadContext context) {
        context.enqueueWork(()->{
            var level=context.player().level();
            if(level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof FixtureEntity core && core.isCore())
                core.receive(yaw,pitch,drill&15,drill>>4&0x3fff,drill>>>18&0x3fff);
        });
    }
}
