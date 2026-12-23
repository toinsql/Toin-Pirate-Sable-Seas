package com.toin.piratesableseas.hull;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A bounded transverse section and normalized coordinates. No plot or inventory identifiers. */
public record HullReading(String summary,boolean lava,byte[] section,float line,float gx,float gy,float bx,float by)
        implements CustomPacketPayload {
    public static final int WIDTH=49,HEIGHT=24;
    public static final Type<HullReading> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("sableseas","hull_reading"));
    public static final StreamCodec<FriendlyByteBuf,HullReading> CODEC=CustomPacketPayload.codec(HullReading::write,HullReading::new);
    public HullReading {
        if(section.length!=WIDTH*HEIGHT)throw new IllegalArgumentException("Invalid section");
    }
    public Type<HullReading> type(){return TYPE;}
    private HullReading(FriendlyByteBuf b){
        this(b.readUtf(768),b.readBoolean(),b.readByteArray(WIDTH*HEIGHT),b.readFloat(),
                b.readFloat(),b.readFloat(),b.readFloat(),b.readFloat());
    }
    private void write(FriendlyByteBuf b){
        b.writeUtf(summary,768);b.writeBoolean(lava);b.writeByteArray(section);
        b.writeFloat(line).writeFloat(gx).writeFloat(gy).writeFloat(bx).writeFloat(by);
    }
    public static void handle(HullReading reading,IPayloadContext ctx){
        ctx.enqueueWork(()->com.toin.piratesableseas.client.HullPanel.open(reading));
    }
}
