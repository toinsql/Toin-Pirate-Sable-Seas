package com.toin.piratesableseas.navigation;

import net.minecraft.core.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record WheelControl(BlockPos pos,int command,Vec3 station) implements CustomPacketPayload {
    public static final Type<WheelControl> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("sableseas","deck_wheel"));
    public static final StreamCodec<FriendlyByteBuf,WheelControl> CODEC=CustomPacketPayload.codec(WheelControl::write,WheelControl::new);
    public static WheelControl client;
    /** Orders to the sails that ride along with the steering, eight to a step. */
    public static final int ASTERN=1,AHEAD=2;
    public static int command(int steer,int order) { return steer+8*order; }
    private static final java.util.Map<Player,java.lang.ref.WeakReference<DeckWheel.Drive>> operators=new java.util.WeakHashMap<>();
    static void track(Player player,DeckWheel.Drive drive) {
        var old=operators.get(player);
        if(old==null || old.get()!=drive) operators.put(player,new java.lang.ref.WeakReference<>(drive));
    }
    private static DeckWheel.Drive stationFor(Player player) {
        var ref=operators.get(player);
        var wheel=ref==null?null:ref.get();
        return wheel!=null && !wheel.isRemoved() && wheel.operator==player.getId() && wheel.getLevel()==player.level()
                ?wheel:null;
    }
    public static boolean gripping(Player player) { return stationFor(player)!=null; }

    /** Keep the shoulders lined up with the wheel when the pilot turns their head. */
    public static boolean alignBody(Player player) {
        var wheel=stationFor(player);
        if(wheel==null) return false;
        player.yBodyRotO=player.yBodyRot=heading(player,wheel.getBlockPos(),wheel.getBlockState().getValue(DeckWheel.FACING));
        return true;
    }
    public WheelControl(BlockPos pos,int command) { this(pos,command,Vec3.ZERO); }
    private WheelControl(FriendlyByteBuf buf) { this(buf.readBlockPos(),buf.readByte(),buf.readVec3()); }
    private void write(FriendlyByteBuf buf) { buf.writeBlockPos(pos).writeByte(command).writeVec3(station); }
    public Type<WheelControl> type() { return TYPE; }
    public static void constrain(Player player) {
        var helm=client;
        if (helm==null || helm.command!=0 || !(player.level().getBlockEntity(helm.pos) instanceof DeckWheel.Drive wheel)) return;
        float yaw=heading(player,helm.pos,wheel.getBlockState().getValue(DeckWheel.FACING));
        float offset=net.minecraft.util.Mth.wrapDegrees(player.getYRot()-yaw);
        // Entity.turn also moves the previous angles. Keep both ends of camera interpolation in range.
        float correction=Math.clamp(offset,-85f,85f)-offset;
        float pitch=Math.clamp(player.getXRot(),-60f,65f);
        player.yRotO+=correction;
        player.xRotO+=pitch-player.getXRot();
        player.setYRot(player.getYRot()+correction);
        player.setXRot(pitch);
    }

    static float heading(Player player,BlockPos pos,Direction face) {
        var q=com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.getOrientationFor(player.level(),pos);
        var forward=new org.joml.Vector3d(-face.getStepX(),0,-face.getStepZ());
        if(q!=null) q.transform(forward);
        return (float)Math.toDegrees(Math.atan2(-forward.x,forward.z));
    }
    public static void handle(WheelControl packet,IPayloadContext ctx) {
        ctx.enqueueWork(()->{
            var p=ctx.player();
            var pos=packet.pos;
            if(p instanceof ServerPlayer server) {
                if(p.level().hasChunkAt(pos) && p.level().getBlockEntity(pos) instanceof DeckWheel.Drive drive)
                    drive.input(server,packet.command);
                return;
            }
            if(packet.command==2) {
                if(client!=null && client.pos.equals(pos)) client=null;
                return;
            }
            if(!(p.level().getBlockEntity(pos) instanceof DeckWheel.Drive wheel)) {client=null;return;}
            boolean arriving=client==null || !client.pos.equals(pos) || client.command!=packet.command;
            client=packet;
            var v=com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.localToWorld(p.level(),packet.station);
            Vec3 target=v==null?packet.station:new Vec3(v.x,v.y,v.z);
            // Sable already moves the local player. Avoid snapping back to every network snapshot.
            if(arriving || packet.command==3 || p.distanceToSqr(target)>.25) p.setPos(target);
            float yaw=heading(p,pos,wheel.getBlockState().getValue(DeckWheel.FACING));
            if(packet.command==3) p.setYRot(net.minecraft.util.Mth.rotLerp(.33f,p.getYRot(),yaw));
            p.setYBodyRot(yaw);
        });
    }
}
