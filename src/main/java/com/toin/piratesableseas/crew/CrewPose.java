package com.toin.piratesableseas.crew;

import io.netty.buffer.ByteBuf;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** What a crew member is doing with their hands. Sent when it changes and when a player starts seeing the mob. */
public record CrewPose(int entity,int act,BlockPos work) implements CustomPacketPayload {
    public enum Act { NONE, HELM, HAUL, SWAB, CARRY, LAY, POINT, SPY, HAMMER, YIELD, FISH, WAVE, CHEER, THROW, PLAY, LOOT, ROW, PUMP, SWIM }
    static final Type<CrewPose> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("sableseas","crew_pose"));
    static final StreamCodec<ByteBuf,CrewPose> CODEC=StreamCodec.composite(ByteBufCodecs.VAR_INT,CrewPose::entity,
            ByteBufCodecs.VAR_INT,CrewPose::act,BlockPos.STREAM_CODEC,CrewPose::work,CrewPose::new);
    /** Client side, by entity id. */
    private static final Map<Integer,CrewPose> seen=new HashMap<>();
    @Override public Type<CrewPose> type() { return TYPE; }

    void handle(IPayloadContext context) {
        context.enqueueWork(()->{
            if(act==0) seen.remove(entity); else seen.put(entity,this);
        });
    }
    public static CrewPose of(int entity) { return seen.isEmpty()?null:seen.get(entity); }
    public Act doing() { return Act.values()[Math.floorMod(act,Act.values().length)]; }
    public static void forget() { seen.clear(); }
}
