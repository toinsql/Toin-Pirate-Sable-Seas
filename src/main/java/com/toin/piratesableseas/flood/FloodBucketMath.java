package com.toin.piratesableseas.flood;

import com.toin.piratesableseas.hull.HullInteriorMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Collects up to one bucket, accepting any positive amount nearby. */
final class FloodBucketMath {
    private record Offset(int x, int y, int z) {}
    private static final List<Offset> OFFSETS = offsets();
    private FloodBucketMath() {}

    static float collect(FloodGrid grid, HullInteriorMap map, int x, int y, int z) {
        int[] plan = plan(grid, map, x, y, z);
        if (plan == null) return 0;
        float removed = 0;
        for (int index : plan) { removed += grid.drain(index, 1 - removed); if (removed >= 1) break; }
        return removed;
    }

    private static List<Offset> offsets() {
        List<Offset> result = new ArrayList<>(75);
        for (int y = -1; y <= 1; y++) for (int z = -2; z <= 2; z++) for (int x = -2; x <= 2; x++)
            result.add(new Offset(x, y, z));
        result.sort(Comparator.comparingInt(o -> o.x * o.x + o.y * o.y + o.z * o.z));
        return List.copyOf(result);
    }

    static int[] plan(FloodGrid grid, HullInteriorMap map, int x, int y, int z) {
        int[] cells = new int[OFFSETS.size()];
        int count = 0;
        double available = 0;
        for (Offset offset : OFFSETS) {
            int a = x + offset.x, b = y + offset.y, c = z + offset.z;
            if (!map.isInterior(a, b, c)) continue;
            float amount = grid.get(a, b, c);
            if (amount <= 0) continue;
            cells[count++] = grid.index(a, b, c);
            available += amount;
            if (available >= 1.0) return java.util.Arrays.copyOf(cells, count);
        }
        return count == 0 ? null : java.util.Arrays.copyOf(cells, count);
    }
}
