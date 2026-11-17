package com.toin.piratesableseas.client;

import java.util.Arrays;

/** Block-sized, face-connected footprint for a short Minecraft-style inflow fan. */
public final class FloodIngressMath {
    private FloodIngressMath() {}
    public static float contactInlet(double surface, double receiver, int openingY, double shipTop) {
        if (!Double.isFinite(surface) || !openingAllowed(surface, receiver, shipTop, true)) return (float) receiver;
        return (float) (receiver + (inletHeight(surface, receiver, openingY) - receiver) * topFade(surface, shipTop));
    }
    public static float contactProfile(float left, float centre, float right, double lateral) {
        double t = Math.max(-0.5, Math.min(0.5, lateral));
        return t <= 0 ? (float) (left + (centre - left) * (t + 0.5) * 2)
                : (float) (centre + (right - centre) * t * 2);
    }
    public static float openingFanHeight(float left, float centre, float right, double receiver, int floor, double inward, double lateral) {
        // At the wall, only the actual one-block aperture supplies water.
        // Lateral fan vertices behind intact wall are not ocean sample points.
        if (inward < 0.01 && Math.abs(lateral) > 0.5001) return (float) (receiver - floor);
        return fanHeight(contactProfile(left, centre, right, lateral), receiver, floor, inward, lateral);
    }
    public static float visibilityAlpha(float storedAmount, float highestCorner) {
        // Blend stored water by depth too: crossing VISIBLE used to switch a
        // faint flowing film instantly to full opacity and back on every parcel.
        float depth = Math.max(storedAmount * 0.9f, highestCorner - 0.003f);
        return Math.max(0, Math.min(1, depth / 0.04f));
    }
    public static float inletHeight(double surface, double receiver, int openingY) {
        return (float) Math.max(receiver, Math.min(surface, openingY + 1.0));
    }
    public static float topFade(double surface, double shipTop) {
        double t = Math.max(0, Math.min(1, (shipTop - surface) / 0.15));
        return (float) (t * t * (3 - 2 * t));
    }
    public static boolean openingAllowed(double surface, double bottom, double shipTop, boolean lintel) {
        return lintel && surface > bottom + 0.0001 && surface <= shipTop;
    }
    public static float fanHeight(double surface, double receiver, int floor, double inward, double lateral) {
        // Spread this source column's excess head inward and beyond the sides
        // without replacing its inlet height with the opposite edge's crest.
        double distance = Math.hypot(inward, Math.max(0, Math.abs(lateral) - 0.5));
        return (float) (receiver - floor + head((float) Math.max(0, surface - receiver), distance));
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
