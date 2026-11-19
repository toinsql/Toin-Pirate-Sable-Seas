package com.toin.piratesableseas.flood;

import com.toin.piratesableseas.network.SurfaceFloodPayload;
import com.toin.piratesableseas.network.WaterSprayPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SurfaceFloodDataTest {
    @Test void tinyPuddlesSurviveReloadAndSyncWithoutByteQuantisationLoss() {
        var data = new SurfaceFloodData(); var c = new SurfaceFloodGrid.Cell(-2, 60, 4); data.grid.add(c, 0.0003f);
        var restored = SurfaceFloodData.read(data.save(new CompoundTag(), null), null);
        assertEquals(0.0003f, restored.grid.get(c));
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            SurfaceFloodPayload.STREAM_CODEC.encode(buf, new SurfaceFloodPayload(new long[]{BlockPos.asLong(-2, 60, 4)}, new float[]{0.0003f}));
            assertEquals(0.0003f, SurfaceFloodPayload.STREAM_CODEC.decode(buf).levels()[0]);
        } finally { buf.release(); }
    }
    @Test void sprayCodecKeepsShipCoordinatesAndRejectsInvalidVelocities() {
        var p = new WaterSprayPayload("ship", 100, 60, 200, 0.15, 0.03, 0, true);
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            WaterSprayPayload.STREAM_CODEC.encode(buf, p); var decoded = WaterSprayPayload.STREAM_CODEC.decode(buf);
            assertEquals("ship", decoded.shipId()); assertTrue(decoded.leak()); assertEquals(0.15, decoded.vx(), 1e-6);
        } finally { buf.release(); }
        assertThrows(IllegalArgumentException.class, () -> new WaterSprayPayload("", 0, 0, 0, Double.NaN, 0, 0, false));
        assertThrows(IllegalArgumentException.class, () -> new SurfaceFloodPayload(new long[0], new float[]{1}));
    }
}
