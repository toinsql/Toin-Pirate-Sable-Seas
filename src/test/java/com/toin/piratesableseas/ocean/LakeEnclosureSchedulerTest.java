package com.toin.piratesableseas.ocean;

import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LakeEnclosureSchedulerTest {
    @Test
    void deduplicatesRequestsAndServicesBothPrioritiesWithinTheBudget() {
        var pending = new LakeEnclosureScheduler.Pending();
        for (int key = 0; key < 6; key++) pending.add(key, false);
        pending.add(1, false);
        pending.add(4, true);
        pending.add(4, false);
        pending.add(5, true);

        long[] batch = new long[3];
        assertEquals(3, pending.take(batch));
        assertArrayEquals(new long[]{4, 0, 5}, batch);
        assertEquals(3, pending.take(batch));
        assertArrayEquals(new long[]{1, 2, 3}, batch);
        assertEquals(0, pending.take(batch));
    }

    @Test
    void keepsNearbyRequestsDuringALongBacklog() {
        var pending = new LakeEnclosureScheduler.Pending();
        pending.add(-1, true);
        for (int key = 0; key < 9000; key++) pending.add(key, false);
        long[] batch = new long[8193];
        assertEquals(8192, pending.take(batch));
        assertEquals(-1, batch[0]);
        assertEquals(8999, batch[8191]);
        assertEquals(0, pending.take(batch));
    }

    @Test
    void sendsNeighborDataRequiredForInterpolationAtTheViewEdge() {
        var view = ChunkTrackingView.of(new ChunkPos(-5, 6), 2);
        int edge = -5;
        while (view.contains(edge + 1, 6)) edge++;
        assertTrue(LakeEnclosureScheduler.tracksWithHalo(view, edge + 1, 6));
        assertFalse(LakeEnclosureScheduler.tracksWithHalo(view, edge + 2, 6));
    }
}
