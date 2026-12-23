package com.toin.piratesableseas.network;

import com.toin.piratesableseas.SableSeasMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** Tells the local client whether it is currently operating a capstan. */
public record CapstanControlPayload(boolean active, boolean positioning, double x, double y, double z, float yaw, float pitch, boolean approaching) implements CustomPacketPayload {
    public static final Type<CapstanControlPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SableSeasMod.MOD_ID, "capstan_control"));
    public static final StreamCodec<FriendlyByteBuf, CapstanControlPayload> STREAM_CODEC =
            CustomPacketPayload.codec(CapstanControlPayload::write, CapstanControlPayload::new);
    public static volatile boolean clientActive;
    public static volatile boolean clientApproaching;
    public static volatile float clientBodyYaw;
    public CapstanControlPayload(boolean active, boolean positioning, double x, double y, double z, float yaw, float pitch) {
        this(active, positioning, x, y, z, yaw, pitch, false);
    }

    public CapstanControlPayload(boolean active) { this(active, false, 0, 0, 0, 0, 0); }
    public CapstanControlPayload(FriendlyByteBuf buf) {
        this(buf.readBoolean(), buf.readBoolean(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readFloat(), buf.readBoolean());
    }
    public void write(FriendlyByteBuf buf) {
        buf.writeBoolean(active); buf.writeBoolean(positioning);
        buf.writeDouble(x); buf.writeDouble(y); buf.writeDouble(z); buf.writeFloat(yaw); buf.writeFloat(pitch); buf.writeBoolean(approaching);
    }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(CapstanControlPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            clientActive = payload.active();
            clientApproaching = payload.approaching();
            clientBodyYaw = payload.yaw();
            if (payload.positioning() && context.player() != null) {
                var player = context.player();
                Vector3d world = SableSubLevelHandler.localToWorld(player.level(), new Vec3(payload.x(), payload.y(), payload.z()));
                {
                    player.setPos(world == null ? payload.x() : world.x, world == null ? payload.y() : world.y, world == null ? payload.z() : world.z);
                    if (payload.approaching()) {
                        player.setYRot(net.minecraft.util.Mth.rotLerp(.32f,player.getYRot(),payload.yaw()));
                        player.setXRot(net.minecraft.util.Mth.lerp(.24f,player.getXRot(),payload.pitch()));
                    }
                }
            }
        });
    }
}
