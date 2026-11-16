package com.toin.piratesableseas.hull;

import java.util.Map;
import java.util.WeakHashMap;

/** Plot edit epochs, independent of periodic interior-map refreshes; safe on either side. */
public final class HullGlassRevision {
    private static final Map<Object, Long> REVISIONS = new WeakHashMap<>();
    private static long epoch;

    private HullGlassRevision() {}

    public static synchronized long get(Object plot) { return REVISIONS.getOrDefault(plot, 0L); }

    public static synchronized void changed(Object plot) { REVISIONS.put(plot, ++epoch); }
}
