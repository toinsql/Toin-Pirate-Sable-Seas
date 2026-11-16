package com.toin.piratesableseas.flood;

import com.toin.piratesableseas.network.FloodSyncPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FloodSyncTest {
    @Test void renderingInterpolatesNeighbourUpdatesWithoutChangingGameplaySnapshot() {
        ClientFloodCache.accept(new FloodSyncPayload("flow", 0, 0, 0, 2, 1, 1, true, new int[0], new byte[]{(byte) 255, 0}));
        ClientFloodCache.renderLevels("flow", 100);
        ClientFloodCache.accept(new FloodSyncPayload("flow", 0, 0, 0, 2, 1, 1, false, new int[]{0, 1}, new byte[]{(byte) 128, (byte) 127}));
        assertEquals(0, ClientFloodCache.renderLevels("flow", 100)[1]);
        float middle = ClientFloodCache.renderLevels("flow", 102)[1];
        assertTrue(middle > 0 && middle < 127f / 255);
        assertEquals(127f / 255, ClientFloodCache.get("flow").levels()[1]);
        assertEquals(127f / 255, ClientFloodCache.renderLevels("flow", 104)[1]);
    }
    @AfterEach void clear() { ClientFloodCache.clear(); }

    @Test void codecAndCacheHandleFullThenDelta() {
        FloodSyncPayload full = new FloodSyncPayload("ship", -3, 4, 5, 2, 1, 2, true,
                new int[0], new byte[] {0, 1, (byte) 128, (byte) 255});
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            FloodSyncPayload.STREAM_CODEC.encode(buffer, full);
            FloodSyncPayload decoded = FloodSyncPayload.STREAM_CODEC.decode(buffer);
            ClientFloodCache.accept(decoded);
            assertEquals(128 / 255.0f, ClientFloodCache.get("ship").levels()[2]);
            assertEquals(128 / 255.0f, ClientFloodCache.levelAt("ship", -3, 4, 6));
            assertEquals(0, ClientFloodCache.levelAt("ship", -4, 4, 5));
            ClientFloodCache.accept(new FloodSyncPayload("ship", -3, 4, 5, 2, 1, 2, false,
                    new int[] {0, 3}, new byte[] {(byte) 255, 0}));
            assertArrayEquals(new float[] {1, 1 / 255.0f, 128 / 255.0f, 0}, ClientFloodCache.get("ship").levels());
        } finally { buffer.release(); }
    }

    @Test void rejectsInvalidPayloadAndIgnoresDeltaWithoutMatchingFull() {
        assertThrows(IllegalArgumentException.class, () -> new FloodSyncPayload("ship", 0, 0, 0,
                65537, 1, 1, true, new int[0], new byte[0]));
        assertThrows(IllegalArgumentException.class, () -> new FloodSyncPayload("ship", 0, 0, 0,
                2, 1, 1, false, new int[] {2}, new byte[] {1}));
        ClientFloodCache.accept(new FloodSyncPayload("ship", 0, 0, 0, 1, 1, 1, false, new int[] {0}, new byte[] {1}));
        assertNull(ClientFloodCache.get("ship"));
        ClientFloodCache.accept(new FloodSyncPayload("ship", 0, 0, 0, 1, 1, 1, true, new int[0], new byte[] {0}));
        ClientFloodCache.accept(new FloodSyncPayload("ship", 1, 0, 0, 1, 1, 1, false, new int[] {0}, new byte[] {1}));
        assertEquals(0, ClientFloodCache.get("ship").levels()[0]);
    }
}
