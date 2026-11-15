package com.toin.piratesableseas.flood;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FloodSavedDataTest {
    @Test void nbtRoundTripRetainsCoordinatesAndUnsignedLevels() {
        FloodSavedData original = new FloodSavedData();
        original.put("ship", new FloodSavedData.Snapshot(-3, 4, -2, 2, 1, 2,
                new byte[] {0, 1, (byte) 128, (byte) 255}));
        FloodSavedData restored = FloodSavedData.read(original.save(new CompoundTag(), null), null);
        FloodSavedData.Snapshot snapshot = restored.get("ship");
        assertNotNull(snapshot);
        assertEquals(-3, snapshot.minX());
        assertEquals(4, snapshot.minY());
        assertEquals(-2, snapshot.minZ());
        assertArrayEquals(new byte[] {0, 1, (byte) 128, (byte) 255}, snapshot.levels());
        assertTrue(original.isDirty());
    }
}
