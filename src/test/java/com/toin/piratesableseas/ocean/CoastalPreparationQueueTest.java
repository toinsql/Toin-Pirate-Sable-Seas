package com.toin.piratesableseas.ocean;

import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CoastalPreparationQueueTest {
    @Test
    void preparationDoesNotBuryPlayerChunksBehindTheViewDistanceQueue() {
        LongLinkedOpenHashSet queue = new LongLinkedOpenHashSet();
        for (long i = 100; i < 600; i++) queue.add(i);
        for (long i = 0; i < 9; i++) queue.addAndMoveToFirst(i);
        LongLinkedOpenHashSet inspected = new LongLinkedOpenHashSet();
        CoastalPreparationQueue.prepare(queue, 16, inspected::add);
        for (long i = 0; i < 9; i++) assertTrue(inspected.contains(i));
        for (long i = 8; i >= 0; i--) assertEquals(i, queue.removeFirstLong());
        assertEquals(100, queue.removeFirstLong());
    }

    @Test
    void nearbyRequestsEventuallyBuildEvenWithADeepBacklog() {
        LongLinkedOpenHashSet queue = new LongLinkedOpenHashSet();
        for (long i = 100; i < 600; i++) queue.add(i);
        boolean[] built = new boolean[9];
        for (int tick = 0; tick < 40; tick++) {
            for (int i = 0; i < 9; i++) if (!built[i]) queue.addAndMoveToFirst(i);
            CoastalPreparationQueue.prepare(queue, 16, ignored -> {});
            for (int i = 0; i < 2; i++) {
                long key = queue.removeFirstLong();
                if (key < 9 && tick >= 20) built[(int) key] = true;
                else queue.add(key);
            }
        }
        for (boolean value : built) assertTrue(value);
    }
}
