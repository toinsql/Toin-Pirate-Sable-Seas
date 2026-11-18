package com.toin.piratesableseas.hull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Columns above the local rim: separate from the structural M7 aperture mask. */
public final class HullCrestMask {
    public record Rim(double x, double y, double z, int dx, int dz) {}
    private final int minX, minZ, sx, sz;
    private final double[] top;
    private final List<HullInteriorMap.Box> boxes;
    private final List<HullInteriorMap.Box> viewBoxes;
    private final List<Rim> rims;

    public HullCrestMask(HullInteriorMap map) {
        minX = map.minX(); minZ = map.minZ();
        sx = map.maxX() - minX + 1; sz = map.maxZ() - minZ + 1;
        top = new double[sx * sz]; Arrays.fill(top, Double.NEGATIVE_INFINITY);
        boolean[] compartment = new boolean[top.length];
        for (int z = 0; z < sz; z++) for (int x = 0; x < sx; x++)
            for (int y = map.minY(); y <= map.maxY(); y++) if (map.isInterior(minX + x, y, minZ + z)) {
                compartment[z * sx + x] = true;
                break;
            }
        for (var b : map.renderBoxes()) {
            for (int z = Math.max(minZ, (int) Math.floor(b.minZ())); z < Math.min(minZ + sz, Math.ceil(b.maxZ())); z++)
                for (int x = Math.max(minX, (int) Math.floor(b.minX())); x < Math.min(minX + sx, Math.ceil(b.maxX())); x++)
                    top[(z - minZ) * sx + x - minX] = Math.max(top[(z - minZ) * sx + x - minX], b.maxY());
        }
        List<HullInteriorMap.Box> built = new ArrayList<>();
        List<HullInteriorMap.Box> projected = new ArrayList<>();
        List<Rim> edges = new ArrayList<>();
        int[][] faces = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int z = 0; z < sz; z++) for (int x = 0; x < sx; x++) {
            double y = top[z * sx + x];
            if (!Double.isFinite(y)) continue;
            for (int[] d : faces) if (!Double.isFinite(topAt(minX + x + d[0], minZ + z + d[1])))
                edges.add(new Rim(minX + x + 0.5 + d[0] * 0.5, y, minZ + z + 0.5 + d[1] * 0.5, d[0], d[1]));
            // Project wall/deck tops too: their visible solid surfaces can safely replace
            // foreground crests, without an upward cut floating outside the silhouette.
            if (x == 0 || top[z * sx + x - 1] != y) {
                int end = x + 1;
                while (end < sx && top[z * sx + end] == y) end++;
                projected.add(new HullInteriorMap.Box(minX + x, y, minZ + z, minX + end, map.maxY() + 2048.0, minZ + z + 1));
            }
            // Only project the protected compartment. Border solids/supports
            // keep their original finite M7 mask; they must not punch exterior holes.
            if (compartment[z * sx + x] && (x == 0 || !compartment[z * sx + x - 1] || top[z * sx + x - 1] != y)) {
                int end = x + 1;
                while (end < sx && compartment[z * sx + end] && top[z * sx + end] == y) end++;
                built.add(new HullInteriorMap.Box(minX + x, y, minZ + z, minX + end, map.maxY() + 2048.0, minZ + z + 1));
            }
        }
        boxes = List.copyOf(built); viewBoxes = List.copyOf(projected); rims = List.copyOf(edges);
    }
    public double topAt(int x, int z) {
        int a = x - minX, b = z - minZ;
        return a < 0 || a >= sx || b < 0 || b >= sz ? Double.NEGATIVE_INFINITY : top[b * sx + a];
    }
    public boolean protects(double x, double y, double z) {
        double rim = topAt((int) Math.floor(x), (int) Math.floor(z));
        return Double.isFinite(rim) && y >= rim && y < rim + 4;
    }
    public List<HullInteriorMap.Box> boxes() { return boxes; }
    public List<HullInteriorMap.Box> viewBoxes() { return viewBoxes; }
    public List<Rim> rims() { return rims; }
}
