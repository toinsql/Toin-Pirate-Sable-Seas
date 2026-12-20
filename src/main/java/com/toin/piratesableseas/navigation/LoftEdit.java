package com.toin.piratesableseas.navigation;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import static com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.localToWorld;

public record LoftEdit(BlockPos pos,int cut,int width,int height,int material,byte[] art,byte[] profile,byte[] reverse)
        implements CustomPacketPayload {
    public static final Type<LoftEdit> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("sableseas","loft_edit"));
    public static final StreamCodec<FriendlyByteBuf,LoftEdit> CODEC = CustomPacketPayload.codec(LoftEdit::write,LoftEdit::new);

    private LoftEdit(FriendlyByteBuf b) {
        this(b.readBlockPos(),b.readByte(),b.readByte(),b.readByte(),b.readByte(),b.readByteArray(3072),b.readByteArray(34),b.readByteArray(3072));
    }
    private void write(FriendlyByteBuf b) {
        b.writeBlockPos(pos).writeByte(cut).writeByte(width).writeByte(height).writeByte(material);
        b.writeByteArray(art);
        b.writeByteArray(profile);
        b.writeByteArray(reverse);
    }
    @Override public Type<LoftEdit> type() { return TYPE; }

    public static void handle(LoftEdit edit,IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer p) || !p.mayBuild() || p.isSpectator()) return;
            var level = p.serverLevel();
            BlockPos pos = edit.pos;
            if (!level.hasChunkAt(pos) || !level.mayInteract(p,pos) || !(level.getBlockEntity(pos) instanceof RigEntity r)
                    || r.kind!=Rig.SAIL_LOFT || edit.width<2 || edit.width>12 || edit.height<2 || edit.height>12
                    || edit.material<0 || edit.material>2 || edit.cut<0 || edit.cut>4
                    || edit.art.length!=0 && edit.art.length!=3072
                    || edit.reverse.length!=0 && edit.reverse.length!=3072 || !SailingMath.validProfile(edit.profile)) return;
            var world = localToWorld(level,pos.getCenter());
            double distance = world == null ? p.getEyePosition().distanceToSqr(pos.getCenter())
                    : p.getEyePosition().distanceToSqr(world.x,world.y,world.z);
            if (distance>49) return;
            if ((edit.art.length > 0 || edit.reverse.length > 0) && !com.toin.piratesableseas.SableSeasConfig.sailImages.get()) {
                RigEntity.tell(p,"Estampas desativadas pelo servidor");
                return;
            }
            r.cut=edit.cut;
            r.width=edit.width;
            r.height=edit.height;
            r.material=edit.material;
            r.art=edit.art;
            r.reverse=edit.reverse;
            r.profile=edit.profile;
            r.sync();
            RigEntity.tell(p,"Molde salvo • use lã na bancada para cortar");
        });
    }
}
