package com.toin.piratesableseas.client;

import java.util.Arrays;

/** Block-sized, face-connected footprint for a short Minecraft-style inflow fan. */
public final class FloodIngressMath {
    private FloodIngressMath() {}
    public static float cellHead(double surface, int floor) {
        return (float) Math.max(0.004, Math.min(0.85, surface - floor));
    }
    public static boolean openingAllowed(double surface, double bottom, double shipTop, boolean lintel) {
        return lintel && surface > bottom + 0.01 && surface <= shipTop;
    }
    public static void footprint(boolean[] free, int sx, int sz, int source, int[] distance, int[] queue) {
        Arrays.fill(distance, -1);
        if (!free[source]) return;
        int read = 0, write = 0;
        distance[source] = 0; queue[write++] = source;
        while (read < write) {
            int i = queue[read++], x = i % sx, z = i / sx;
            if (distance[i] == 2) continue;
            for (int d = 0; d < 4; d++) {
                int nx = x + (d == 0 ? 1 : d == 1 ? -1 : 0);
                int nz = z + (d == 2 ? 1 : d == 3 ? -1 : 0);
                if (nx < 0 || nz < 0 || nx >= sx || nz >= sz) continue;
                int next = nz * sx + nx;
                if (!free[next] || distance[next] >= 0) continue;
                distance[next] = distance[i] + 1; queue[write++] = next;
            }
        }
    }
    public static float head(float start, double distance) {
        double remaining = Math.max(0, 1 - distance / 2.5);
        return (float) (start * remaining * remaining);
    }
}
