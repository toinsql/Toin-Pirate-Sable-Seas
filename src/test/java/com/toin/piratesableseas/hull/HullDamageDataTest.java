package com.toin.piratesableseas.hull;

import com.toin.piratesableseas.network.HullDamagePayload;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HullDamageDataTest {
    @Test void reloadAndNetworkRetainTheOriginalBlockAndOnlyTheRepairedSide() {
        var data = new HullDamageData();
        var d = new HullDamageData.Damage(BlockPos.asLong(100, 60, -9), "ship", Direction.WEST, 0, "minecraft:oak_planks").patch(Direction.EAST);
        data.put(d);
        var restored = HullDamageData.read(data.save(new CompoundTag(), null), null);
        assertEquals(d, restored.damage.get(d.pos())); assertTrue(data.isDirty());
        assertFalse(d.leaks()); assertTrue(d.patched(Direction.EAST)); assertFalse(d.patched(Direction.WEST));
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            HullDamagePayload.STREAM_CODEC.encode(buf, new HullDamagePayload(List.of(d)));
            assertEquals(List.of(d), HullDamagePayload.STREAM_CODEC.decode(buf).entries());
        } finally { buf.release(); }
        restored.remove(d.pos()); assertTrue(restored.damage.isEmpty());
    }
    @Test void codecRejectsOversizedOrNonHorizontalDamage() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buf.writeVarInt(4097); assertThrows(IllegalArgumentException.class, () -> HullDamagePayload.STREAM_CODEC.decode(buf));
            buf.clear(); buf.writeVarInt(1); buf.writeLong(0); buf.writeUtf("ship"); buf.writeByte(1); buf.writeByte(0); buf.writeUtf("minecraft:stone");
            assertThrows(IllegalArgumentException.class, () -> HullDamagePayload.STREAM_CODEC.decode(buf));
        } finally { buf.release(); }
    }
}
