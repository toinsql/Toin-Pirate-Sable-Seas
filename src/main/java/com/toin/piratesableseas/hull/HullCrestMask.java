package com.toin.piratesableseas.hull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Columns above the local rim: separate from the structural M7 aperture mask. */
public final class HullCrestMask {
    public record Rim(double x, double y, double z, int dx, int dz) {
        public double inwardX(double distance) { return x - dx * distance; }
        public double inwardZ(double distance) { return z - dz * distance; }
    }
    private final int minX, minZ, sx, sz;
    private final double[] top;
    private final List<HullInteriorMap.Box> boxes;
    private final List<Rim> rims;
    public record TopStrip(int x0, int x1, double y, int z) {}
    public record ContactSurface(double minX, double maxX, double y, double minZ, double maxZ) {}
    private final List<TopStrip> contactStrips;
    private final List<ContactSurface> contactSurfaces;

    public HullCrestMask(HullInteriorMap map) {
        minX = map.minX(); minZ = map.minZ();
        sx = map.maxX() - minX + 1; sz = map.maxZ() - minZ + 1;
        top = new double[sx * sz]; Arrays.fill(top, Double.NEGATIVE_INFINITY);
        double[] openTop = new double[top.length]; Arrays.fill(openTop, Double.NEGATIVE_INFINITY);
        for (int z = 0; z < sz; z++) for (int x = 0; x < sx; x++)
            for (int y = map.minY(); y <= map.maxY(); y++) if (map.isInterior(minX + x, y, minZ + z)) {
                openTop[z * sx + x] = y + 1;
            }
        for (var b : map.renderBoxes()) {
            for (int z = Math.max(minZ, (int) Math.floor(b.minZ())); z < Math.min(minZ + sz, Math.ceil(b.maxZ())); z++)
                for (int x = Math.max(minX, (int) Math.floor(b.minX())); x < Math.min(minX + sx, Math.ceil(b.maxX())); x++)
                    top[(z - minZ) * sx + x - minX] = Math.max(top[(z - minZ) * sx + x - minX], b.maxY());
        }
        // A solid roof above the last interior cell already hides its room.
        // Only open compartment air gets the additional above-rim ocean exclusion.
        for (int i = 0; i < top.length; i++) if (top[i] > openTop[i] + 1e-6) openTop[i] = Double.NEGATIVE_INFINITY;
        List<HullInteriorMap.Box> built = new ArrayList<>();
        List<Rim> edges = new ArrayList<>();
        int[][] faces = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int z = 0; z < sz; z++) for (int x = 0; x < sx; x++) {
            double y = top[z * sx + x];
            if (!Double.isFinite(y)) continue;
            for (int[] d : faces) if (!Double.isFinite(topAt(minX + x + d[0], minZ + z + d[1])))
                edges.add(new Rim(minX + x + 0.5 + d[0] * 0.5, y, minZ + z + 0.5 + d[1] * 0.5, d[0], d[1]));
            // Only project the protected compartment. Border solids/supports
            // keep their original finite M7 mask; they must not punch exterior holes.
            if (Double.isFinite(openTop[z * sx + x]) && (x == 0 || openTop[z * sx + x - 1] != y)) {
                int end = x + 1;
                while (end < sx && openTop[z * sx + end] == y) end++;
                built.add(new HullInteriorMap.Box(minX + x, y, minZ + z, minX + end, map.maxY() + 2048.0, minZ + z + 1));
            }
        }
        boxes = List.copyOf(built); rims = List.copyOf(edges);
        // Exterior walls and roofs meet the wave. Open compartment air is already clipped.
        for (Rim rim : edges) {
            int x = (int) Math.floor(rim.x - rim.dx * 0.5) - minX;
            int z = (int) Math.floor(rim.z - rim.dz * 0.5) - minZ;
            openTop[z * sx + x] = Double.NEGATIVE_INFINITY;
        }
        List<TopStrip> strips = new ArrayList<>();
        for (int z = 0; z < sz; z++) {
            for (int x = 0; x < sx;) {
                int start = x++;
                double y = top[z * sx + start];
                if (!Double.isFinite(y) || Double.isFinite(openTop[z * sx + start])) continue;
                while (x < sx && top[z * sx + x] == y && !Double.isFinite(openTop[z * sx + x])) x++;
                strips.add(new TopStrip(minX + start, minX + x, y, minZ + z));
            }
        }
        contactStrips = List.copyOf(strips);

        // Keep the actual top footprint of glass panes, stairs and other partial
        // hull blocks. A broad column outline is only useful for the submersion check.
        List<ContactSurface> surfaces = new ArrayList<>();
        for (var box : map.renderBoxes()) {
            for (int z = Math.max(minZ, (int) Math.floor(box.minZ())); z < Math.min(minZ + sz, box.maxZ()); z++) {
                int endX = Math.min(minX + sx, (int) Math.ceil(box.maxX()));
                for (int x = Math.max(minX, (int) Math.floor(box.minX())); x < endX;) {
                    int start = x++;
                    int index = (z - minZ) * sx + start - minX;
                    if (Double.isFinite(openTop[index]) || top[index] != box.maxY()) continue;
                    while (x < endX && !Double.isFinite(openTop[(z - minZ) * sx + x - minX])
                            && topAt(x, z) == box.maxY()) x++;
                    surfaces.add(new ContactSurface(Math.max(start, box.minX()), Math.min(x, box.maxX()),
                            box.maxY(), Math.max(z, box.minZ()), Math.min(z + 1, box.maxZ())));
                }
            }
        }
        contactSurfaces = List.copyOf(surfaces);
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
    public List<Rim> rims() { return rims; }
    public List<TopStrip> contactStrips() { return contactStrips; }
    public List<ContactSurface> contactSurfaces() { return contactSurfaces; }
}
