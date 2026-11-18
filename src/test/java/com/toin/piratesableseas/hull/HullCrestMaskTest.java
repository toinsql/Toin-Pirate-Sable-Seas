package com.toin.piratesableseas.hull;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HullCrestMaskTest {
    private static boolean solid(int x, int y, int z) {
        return x >= 0 && x <= 6 && z >= 0 && z <= 6
                && (y == 0 || (y >= 1 && y <= 3 && (x == 0 || x == 6 || z == 0 || z == 6)));
    }
    private static HullInteriorMap hull() {
        return HullInteriorMap.computeStructural(HullCrestMaskTest::solid, 0, 0, 0, 6, 4, 6, 0, java.util.Map.of(), null);
    }
    @Test void overheadClipDoesNotExtrudeTheOutsideWallOrItsSupport() {
        var crest = hull().crestMask();
        assertTrue(covered(crest, 3.5, 6, 3.5));
        assertFalse(covered(crest, 0.5, 6, 3.5), "Outside wall must keep its exterior wave above the rim");
        assertFalse(covered(crest, -0.1, 6, 3.5));
        assertTrue(crest.rims().stream().anyMatch(r -> r.x() == 0 && r.dx() == -1), "Impact still starts at the physical rim");
    }
    @Test void normalOcclusionBelowRimAndAnOpenSideApertureAreUnchanged() {
        var previous = hull();
        var map = HullInteriorMap.computeStructural((x, y, z) -> solid(x, y, z) && !(x == 0 && y == 2 && z == 3),
                0, 0, 0, 6, 4, 6, 1, java.util.Map.of(), previous);
        double[][] quad = {{-1, 2.5, 3}, {-1, 2.5, 4}, {2, 2.5, 4}, {2, 2.5, 3}};
        HullQuadClip normal = new HullQuadClip(), combined = new HullQuadClip();
        normal.reset(); combined.reset();
        for (var box : map.renderBoxes()) { normal.subtract(quad, box); combined.subtract(quad, box); }
        for (var box : map.crestMask().boxes()) combined.subtract(quad, box);
        for (int x = 0; x < 50; x++) for (int z = 0; z < 30; z++) {
            double u = (x + 0.37) / 50, v = (z + 0.43) / 30;
            assertEquals(visible(normal, u, v), visible(combined, u, v));
        }
        assertFalse(map.excludesWater(0.5, 2.5, 3.5));
    }
    @Test void steepNonplanarWaveKeepsEveryExteriorPointAfterBothMasks() {
        var map = hull();
        for (double offset : new double[]{0, 30_000_000}) {
            double[][] quad = {{offset - 1, 2, -1}, {offset - 1, 7, 8}, {offset + 8, 3, 8}, {offset + 8, 6, -1}};
            HullQuadClip clip = new HullQuadClip(); clip.reset();
            var boxes = new java.util.ArrayList<>(map.renderBoxes()); boxes.addAll(map.crestMask().boxes());
            for (var b : boxes) clip.subtract(quad, shifted(b, offset));
            for (int x = 0; x < 70; x++) for (int z = 0; z < 70; z++) {
                double u = (x + 0.31) / 70, v = (z + 0.61) / 70;
                double px = -1 + 9 * u, pz = -1 + 9 * v;
                double py = u <= v ? 2 * (1 - v) + 7 * (v - u) + 3 * u : 2 * (1 - u) + 3 * v + 6 * (u - v);
                boolean removed = boxes.stream().anyMatch(b -> px >= b.minX() && px < b.maxX() && py >= b.minY() && py < b.maxY() && pz >= b.minZ() && pz < b.maxZ());
                assertEquals(!removed, visible(clip, u, v), "Unexpected hole at " + u + ", " + v + " offset " + offset);
            }
        }
    }
    private static boolean covered(HullCrestMask mask, double x, double y, double z) {
        return mask.boxes().stream().anyMatch(b -> x >= b.minX() && x < b.maxX() && y >= b.minY() && y < b.maxY() && z >= b.minZ() && z < b.maxZ());
    }
    private static HullInteriorMap.Box shifted(HullInteriorMap.Box b, double x) {
        return new HullInteriorMap.Box(b.minX() + x, b.minY(), b.minZ(), b.maxX() + x, b.maxY(), b.maxZ());
    }
    private static boolean visible(HullQuadClip clip, double u, double v) {
        for (int p = 0; p < clip.polygonCount(); p++) {
            boolean positive = false, negative = false;
            for (int i = 0; i < clip.vertexCount(p); i++) {
                int j = (i + 1) % clip.vertexCount(p);
                double cross = (clip.u(p, j) - clip.u(p, i)) * (v - clip.v(p, i)) - (clip.v(p, j) - clip.v(p, i)) * (u - clip.u(p, i));
                positive |= cross > 1e-7; negative |= cross < -1e-7;
            }
            if (!(positive && negative)) return true;
        }
        return false;
    }
}
