package com.toin.piratesableseas.ocean;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import java.util.function.LongConsumer;

/** Inspect the next requests without moving them behind lower-priority work. */
final class CoastalPreparationQueue {
    private CoastalPreparationQueue() {}

    static void prepare(LongLinkedOpenHashSet queue, int limit, LongConsumer inspect) {
        LongIterator iterator = queue.iterator();
        for (int i = 0; i < limit && iterator.hasNext(); i++) inspect.accept(iterator.nextLong());
    }
}
