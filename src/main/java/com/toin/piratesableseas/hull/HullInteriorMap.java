package com.toin.piratesableseas.hull;

import java.util.BitSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Map;
import java.util.HashMap;
import java.util.Arrays;
import java.util.Comparator;
import java.util.concurrent.CancellationException;

/**
 * Immutable interior classification for an inclusive block-coordinate box.
 * Computation takes O(cells * (1 + 8 * maxRayLength)) time in the worst case;
 * columns with no solid cell below the current cell skip the ray checks.
 * Optional shape components add O(parts * log(parts)) preparation work only.
 */
public final class HullInteriorMap {
    @FunctionalInterface
    public interface SolidQuery {
        boolean isSolid(int x, int y, int z);
    }

    private static final int[][] DIRECTIONS = {
            {1, 0}, {-1, 0}, {0, 1}, {0, -1},
            {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
    };

    private final int minX, minY, minZ, maxX, maxY, maxZ, sizeX, sizeZ;
    private final BitSet interior;
    private final BitSet waterExcluded;
    private final List<Box> renderBoxes, contactBoxes;
    private final int[] partialKeys;
    private final List<Box>[] partialBoxes;
    private final Map<Integer, List<Box>> skin;
    public final long version;
    private volatile HullCrestMask crestMask;

    private HullInteriorMap(int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
            int sizeX, int sizeZ, BitSet interior, RenderMask mask, long version) {
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxY = maxY;
        this.maxZ = maxZ;
        this.sizeX = sizeX;
        this.sizeZ = sizeZ;
        this.interior = interior;
        this.renderBoxes = mask.boxes;
        this.contactBoxes = mask.contact;
        this.waterExcluded = mask.full;
        this.skin = mask.skin;
        this.partialKeys = mask.partial.keySet().stream().mapToInt(Integer::intValue).sorted().toArray();
        @SuppressWarnings("unchecked") List<Box>[] indexed = (List<Box>[]) new List<?>[partialKeys.length];
        for (int i = 0; i < partialKeys.length; i++) indexed[i] = mask.partial.get(partialKeys[i]);
        this.partialBoxes = indexed;
        this.version = version;
    }

    /** Computes a map with version zero when no version is supplied. */
    public static HullInteriorMap compute(SolidQuery solid, int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ, int maxRayLength, int minRayHits) {
        return compute(solid, minX, minY, minZ, maxX, maxY, maxZ, maxRayLength, minRayHits, 0L);
    }

    /** Computes a map with the supplied version, normally the current game time. */
    public static HullInteriorMap compute(SolidQuery solid, int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ, int maxRayLength, int minRayHits, long version) {
        return compute(solid, minX, minY, minZ, maxX, maxY, maxZ, maxRayLength, minRayHits, version, Map.of());
    }

    /** Partial shapes are immutable plot-space boxes keyed by the cell's standard bit index. */
    public static HullInteriorMap compute(SolidQuery solid, int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ, int maxRayLength, int minRayHits, long version,
            Map<Integer, List<Box>> partialShapes) {
        return compute(solid, minX, minY, minZ, maxX, maxY, maxZ, maxRayLength, minRayHits,
                version, partialShapes, false);
    }

    /** Classifies hull volume even when a breach connects it to the exterior. */
    public static HullInteriorMap computeFloodInterior(SolidQuery solid, int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ, int maxRayLength, int minRayHits, long version) {
        return compute(solid, minX, minY, minZ, maxX, maxY, maxZ, maxRayLength, minRayHits,
                version, Map.of(), false);
    }

    /** Keeps previously managed air after damage; a former wall cell remains an aperture. */
    public static HullInteriorMap computeStructural(SolidQuery solid, int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ, long version, Map<Integer, List<Box>> partialShapes, HullInteriorMap previous) {
        HullInteriorMap fresh = compute(solid, minX, minY, minZ, maxX, maxY, maxZ, 32, 6, version, partialShapes, true);
        if (previous == null) return fresh;
        BitSet bits = (BitSet) fresh.interior.clone();
        int sx = maxX - minX + 1, sz = maxZ - minZ + 1;
        for (int y = Math.max(minY, previous.minY); y <= Math.min(maxY, previous.maxY); y++)
            for (int z = Math.max(minZ, previous.minZ); z <= Math.min(maxZ, previous.maxZ); z++)
                for (int x = Math.max(minX, previous.minX); x <= Math.min(maxX, previous.maxX); x++)
                    if (previous.isInterior(x, y, z) && !solid.isSolid(x, y, z))
                        bits.set(((y - minY) * sz + z - minZ) * sx + x - minX);
        if (bits.equals(fresh.interior)) return fresh;
        return new HullInteriorMap(minX, minY, minZ, maxX, maxY, maxZ, sx, sz, bits,
                buildRenderBoxes(solid, bits, minX, minY, minZ, sx, maxY - minY + 1, sz, partialShapes), version);
    }

    private static HullInteriorMap compute(SolidQuery solid, int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ, int maxRayLength, int minRayHits, long version,
            Map<Integer, List<Box>> partialShapes, boolean structural) {
        Objects.requireNonNull(solid, "solid");
        long sx = (long) maxX - minX + 1;
        long sy = (long) maxY - minY + 1;
        long sz = (long) maxZ - minZ + 1;
        if (sx <= 0 || sy <= 0 || sz <= 0 || sx > Integer.MAX_VALUE
                || sy > Integer.MAX_VALUE || sz > Integer.MAX_VALUE
                || sx * sz > Integer.MAX_VALUE || sx * sz * sy > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Invalid or too large box");
        }
        if (maxRayLength < 0 || minRayHits < 0 || minRayHits > 8) {
            throw new IllegalArgumentException("Invalid ray parameters");
        }
        int sizeX = (int) sx;
        int sizeY = (int) sy;
        int sizeZ = (int) sz;
        BitSet bits = new BitSet((int) (sx * sz * sy));
        for (int z = 0; z < sizeZ; z++) {
            for (int x = 0; x < sizeX; x++) {
                if (Thread.currentThread().isInterrupted()) throw new CancellationException("Hull computation cancelled");
                boolean solidBelow = false;
                for (int y = 0; y < sizeY; y++) {
                    if (solid.isSolid(minX + x, minY + y, minZ + z)) {
                        solidBelow = true;
                        continue;
                    }
                    // A small breach in the floor must not erase the compartment
                    // immediately above it in the flooding classification.
                    if (!solidBelow && y == 1) {
                        int by = minY + y - 1;
                        solidBelow = (x > 0 && solid.isSolid(minX + x - 1, by, minZ + z))
                                || (x + 1 < sizeX && solid.isSolid(minX + x + 1, by, minZ + z))
                                || (z > 0 && solid.isSolid(minX + x, by, minZ + z - 1))
                                || (z + 1 < sizeZ && solid.isSolid(minX + x, by, minZ + z + 1));
                    }
                    if (!solidBelow) continue;
                    int hits = 0;
                    for (int[] direction : DIRECTIONS) {
                        int rx = x;
                        int rz = z;
                        for (int step = 0; step < maxRayLength; step++) {
                            rx += direction[0];
                            rz += direction[1];
                            if (rx < 0 || rx >= sizeX || rz < 0 || rz >= sizeZ) break;
                            if (solid.isSolid(minX + rx, minY + y, minZ + rz)) {
                                hits++;
                                break;
                            }
                        }
                    }
                    if (hits >= minRayHits) bits.set((y * sizeZ + z) * sizeX + x);
                }
            }
        }
        if (structural) includeSealedCells(solid, minX, minY, minZ, sizeX, sizeY, sizeZ, bits);
        return new HullInteriorMap(minX, minY, minZ, maxX, maxY, maxZ, sizeX, sizeZ, bits,
                buildRenderBoxes(solid, bits, minX, minY, minZ, sizeX, sizeY, sizeZ, partialShapes), version);
    }

    /** Half-open plot-space box. */
    public record Box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {}

    List<Box> contactBoxes() { return contactBoxes; }
    public List<Box> renderBoxes() { return renderBoxes; }

    /** The boxes of a hull by squares of its deck, so a small quad only meets the ones around it. */
    static final class BoxGrid {
        private static final int CELL = 4;
        final double minX, minY, minZ, maxX, maxY, maxZ;
        private final int nx, nz;
        private final Box[][] cells;

        BoxGrid(List<Box> boxes) {
            double x0 = Double.POSITIVE_INFINITY, y0 = x0, z0 = x0, x1 = Double.NEGATIVE_INFINITY, y1 = x1, z1 = x1;
            for (Box box : boxes) {
                x0 = Math.min(x0, box.minX); y0 = Math.min(y0, box.minY); z0 = Math.min(z0, box.minZ);
                x1 = Math.max(x1, box.maxX); y1 = Math.max(y1, box.maxY); z1 = Math.max(z1, box.maxZ);
            }
            minX = x0; minY = y0; minZ = z0; maxX = x1; maxY = y1; maxZ = z1;
            nx = boxes.isEmpty() ? 0 : (int) ((x1 - x0) / CELL) + 1;
            nz = boxes.isEmpty() ? 0 : (int) ((z1 - z0) / CELL) + 1;
            @SuppressWarnings("unchecked") List<Box>[] lists = (List<Box>[]) new List<?>[nx * nz];
            for (Box box : boxes)
                for (int i = column(box.minX); i <= column(box.maxX); i++)
                    for (int j = row(box.minZ); j <= row(box.maxZ); j++) {
                        if (lists[i * nz + j] == null) lists[i * nz + j] = new java.util.ArrayList<>();
                        lists[i * nz + j].add(box);
                    }
            cells = new Box[nx * nz][];
            for (int i = 0; i < cells.length; i++) if (lists[i] != null) cells[i] = lists[i].toArray(Box[]::new);
        }
        int column(double x) { return Math.clamp((int) ((x - minX) / CELL), 0, nx - 1); }
        int row(double z) { return Math.clamp((int) ((z - minZ) / CELL), 0, nz - 1); }
        boolean isEmpty() { return cells.length == 0; }
        Box[] at(int column, int row) { return cells[column * nz + row]; }
    }
    private volatile BoxGrid boxGrid;
    BoxGrid boxGrid() {
        BoxGrid grid = boxGrid;
        if (grid == null) boxGrid = grid = new BoxGrid(renderBoxes);
        return grid;
    }
    public HullCrestMask crestMask() {
        HullCrestMask result = crestMask;
        if (result == null) synchronized (this) {
            if (crestMask == null) crestMask = new HullCrestMask(this);
            result = crestMask;
        }
        return result;
    }

    /**
     * A falling entity can touch a wave above the rim before reaching dry air.
     * Suppress that entry splash when the same plot column contains protected
     * hull volume beneath it. Points below the hull and breached columns remain wet.
     */
    public boolean occludesSplash(double x, double y, double z) {
        for (int i = 0; i < renderBoxes.size(); i++) {
            Box box = renderBoxes.get(i);
            if (x >= box.minX && x < box.maxX && z >= box.minZ && z < box.maxZ && y >= box.minY) return true;
        }
        return false;
    }

    private record RenderMask(List<Box> boxes,List<Box> contact, BitSet full, Map<Integer, List<Box>> partial,
            Map<Integer, List<Box>> skin) {}

    private static RenderMask buildRenderBoxes(SolidQuery solid, BitSet interior, int ox, int oy, int oz,
            int sx, int sy, int sz, Map<Integer, List<Box>> partialShapes) {
        if (interior.isEmpty()) return new RenderMask(List.of(),List.of(), new BitSet(), Map.of(), Map.of());
        BitSet pending = (BitSet) interior.clone();
        int layer = sx * sz;
        for (int i = interior.nextSetBit(0); i >= 0; i = interior.nextSetBit(i + 1)) {
            int x = i % sx, z = (i / sx) % sz, y = i / layer;
            // Include bordering solids in the visual mask. Their occupied cells are not
            // dry air, but water must not render through machinery or inside wall thickness.
            int px = ox + x, py = oy + y, pz = oz + z;
            boolean west = x > 0 && solid.isSolid(px - 1, py, pz);
            boolean east = x + 1 < sx && solid.isSolid(px + 1, py, pz);
            boolean north = z > 0 && solid.isSolid(px, py, pz - 1);
            boolean south = z + 1 < sz && solid.isSolid(px, py, pz + 1);
            if (west) pending.set(i - 1);
            if (east) pending.set(i + 1);
            if (north) pending.set(i - sx);
            if (south) pending.set(i + sx);
            // A joined convex corner borders the air only diagonally. It is still
            // part of the physical hull and its shape must meet the same crest.
            if (west && north && solid.isSolid(px - 1, py, pz - 1)) pending.set(i - sx - 1);
            if (east && north && solid.isSolid(px + 1, py, pz - 1)) pending.set(i - sx + 1);
            if (west && south && solid.isSolid(px - 1, py, pz + 1)) pending.set(i + sx - 1);
            if (east && south && solid.isSolid(px + 1, py, pz + 1)) pending.set(i + sx + 1);
            if (y > 0 && solid.isSolid(ox + x, oy + y - 1, oz + z)) pending.set(i - layer);
            if (y + 1 < sy && solid.isSolid(ox + x, oy + y + 1, oz + z)) pending.set(i + layer);
        }
        // The deck under a fixture can be two cells away from dry air. Include
        // its solid support as well, without extending the mask into open water.
        for (int i = pending.nextSetBit(layer); i >= 0; i = pending.nextSetBit(i + 1)) {
            if (interior.get(i)) continue;
            int support = i - layer;
            int x = support % sx, z = (support / sx) % sz, y = support / layer;
            if (solid.isSolid(ox + x, oy + y, oz + z)) pending.set(support);
        }
        List<Box> boxes = new ArrayList<>();
        List<Box> contacts=new ArrayList<>();
        Map<Integer, List<Box>> partial = new HashMap<>();
        List<Integer> open = new ArrayList<>();
        for (int index : partialShapes.keySet()) {
            if (!pending.get(index) || interior.get(index)) continue;
            int x = index % sx, z = (index / sx) % sz;
            // A fixture surrounded by the same dry room must not reintroduce water
            // into the air around its base.
            if (x > 0 && x + 1 < sx && z > 0 && z + 1 < sz
                    && interior.get(index-1) && interior.get(index+1)
                    && interior.get(index-sx) && interior.get(index+sx)) continue;
            open.add(index);
        }
        var cavities = HullCavities.resolve(solid, interior, partialShapes, open, ox, oy, oz, sx, sy, sz);
        Map<Integer, List<Box>> skin = new HashMap<>();
        for (int index : open) {
            skin.put(index, partialShapes.get(index));
            var dry = cavities.get(index);
            // Contacts keep the real shape; the mask also removes water from the room side of the cell.
            contacts.addAll(partialShapes.get(index));
            if (dry == null) continue;
            pending.clear(index);
            List<Box> shape = new ArrayList<>(partialShapes.get(index));
            shape.addAll(dry);
            mergeShapeBoxes(shape);
            shape = List.copyOf(shape);
            partial.put(index, shape);
            boxes.addAll(shape);
        }
        mergeShapeBoxes(contacts);
        mergeShapeBoxes(boxes);
        int partialEnd=boxes.size();
        BitSet full = (BitSet) pending.clone();
        for (int i = pending.nextSetBit(0); i >= 0; i = pending.nextSetBit(i)) {
            if (Thread.currentThread().isInterrupted()) throw new CancellationException("Hull computation cancelled");
            int x = i % sx, z = (i / sx) % sz, y = i / layer;
            int width = Math.min(sx - x, pending.nextClearBit(i) - i);
            int endZ = z + 1;
            while (endZ < sz && pending.nextClearBit(i + (endZ - z) * sx) >= i + (endZ - z) * sx + width) endZ++;
            int endY = y + 1;
            layers: while (endY < sy) {
                for (int row = z; row < endZ; row++) {
                    int start = (endY * sz + row) * sx + x;
                    if (pending.nextClearBit(start) < start + width) break layers;
                }
                endY++;
            }
            for (int yy = y; yy < endY; yy++) for (int zz = z; zz < endZ; zz++) {
                int start = (yy * sz + zz) * sx + x;
                pending.clear(start, start + width);
            }
            boxes.add(new Box((double) ox + x, (double) oy + y, (double) oz + z,
                    (double) ox + x + width, (double) oy + endY, (double) oz + endZ));
        }
        contacts.addAll(boxes.subList(partialEnd,boxes.size()));
        var immutable=List.copyOf(boxes);
        return new RenderMask(immutable,contacts.equals(boxes)?immutable:List.copyOf(contacts),full,partial,skin);
    }

    // Only at map refresh: coalesce exact neighbours, retaining every fractional edge.
    // A deck of identical slabs should cost a few boxes, rather than one per block.
    private static void mergeShapeBoxes(List<Box> boxes) {
        for (int axis = 0; axis < 3 && boxes.size() > 1; axis++) {
            final int a = axis, b = (axis + 1) % 3, c = (axis + 2) % 3;
            boxes.sort(Comparator.comparingDouble((Box box) -> min(box, b))
                    .thenComparingDouble(box -> max(box, b)).thenComparingDouble(box -> min(box, c))
                    .thenComparingDouble(box -> max(box, c)).thenComparingDouble(box -> min(box, a)));
            int write = 0;
            Box previous = boxes.get(0);
            for (int i = 1; i < boxes.size(); i++) {
                Box next = boxes.get(i);
                if (min(previous, b) == min(next, b) && max(previous, b) == max(next, b)
                        && min(previous, c) == min(next, c) && max(previous, c) == max(next, c)
                        && min(next, a) <= max(previous, a)) {
                    previous = new Box(previous.minX, previous.minY, previous.minZ,
                            a == 0 ? Math.max(previous.maxX, next.maxX) : previous.maxX,
                            a == 1 ? Math.max(previous.maxY, next.maxY) : previous.maxY,
                            a == 2 ? Math.max(previous.maxZ, next.maxZ) : previous.maxZ);
                } else {
                    boxes.set(write++, previous);
                    previous = next;
                }
            }
            boxes.set(write++, previous);
            boxes.subList(write, boxes.size()).clear();
        }
    }

    private static double min(Box box, int axis) { return axis == 0 ? box.minX : axis == 1 ? box.minY : box.minZ; }
    private static double max(Box box, int axis) { return axis == 0 ? box.maxX : axis == 1 ? box.maxY : box.maxZ; }

    // Exterior access spreads across a layer and up from lower openings. Air over an
    // open deck cannot mark the protected layers below it as open.
    private static void includeSealedCells(SolidQuery solid, int minX, int minY, int minZ,
            int sizeX, int sizeY, int sizeZ, BitSet interior) {
        int layerSize = sizeX * sizeZ;
        BitSet below = new BitSet(layerSize);
        BitSet open = new BitSet(layerSize);
        BitSet blocked = new BitSet(layerSize);
        int[] queue = new int[layerSize];
        for (int y = 0; y < sizeY; y++) {
            if (Thread.currentThread().isInterrupted()) throw new CancellationException("Hull computation cancelled");
            int tail = 0;
            for (int z = 0; z < sizeZ; z++) {
                for (int x = 0; x < sizeX; x++) {
                    int index = z * sizeX + x;
                    if (solid.isSolid(minX + x, minY + y, minZ + z)) {
                        blocked.set(index);
                    } else if (y == 0 || below.get(index) || x == 0 || x == sizeX - 1 || z == 0 || z == sizeZ - 1) {
                        open.set(index);
                        queue[tail++] = index;
                    }
                }
            }
            for (int head = 0; head < tail; head++) {
                int index = queue[head];
                int x = index % sizeX;
                if (x > 0) tail = enqueueOpen(index - 1, blocked, open, queue, tail);
                if (x < sizeX - 1) tail = enqueueOpen(index + 1, blocked, open, queue, tail);
                if (index >= sizeX) tail = enqueueOpen(index - sizeX, blocked, open, queue, tail);
                if (index < layerSize - sizeX) tail = enqueueOpen(index + sizeX, blocked, open, queue, tail);
            }
            // Eight rays can miss diagonal seams in a stepped bow. Flow can only
            // enter through a face. Keep ray-classified breached rooms as well.
            for (int i = open.nextClearBit(0); i < layerSize; i = open.nextClearBit(i+1))
                if (!blocked.get(i)) interior.set(y*layerSize+i);
            BitSet previous = below;
            below = open;
            open = previous;
            open.clear();
            blocked.clear();
        }
    }

    private static int enqueueOpen(int index, BitSet blocked, BitSet open, int[] queue, int tail) {
        if (!blocked.get(index) && !open.get(index)) {
            open.set(index);
            queue[tail++] = index;
        }
        return tail;
    }

    public boolean isInterior(int x, int y, int z) {
        if (x < minX || x > maxX || y < minY || y > maxY || z < minZ || z > maxZ) return false;
        return interior.get(((y - minY) * sizeZ + (z - minZ)) * sizeX + (x - minX));
    }

    /** Includes the solid border cells used by the rendered water mask. */
    public boolean excludesWater(int x, int y, int z) {
        return excludesWater(x + 0.5, y + 0.5, z + 0.5);
    }

    /** Constant-time full-cell lookup, with allocation-free binary search only at partial cells. */
    public boolean excludesWater(double x, double y, double z) {
        int bx = (int) Math.floor(x), by = (int) Math.floor(y), bz = (int) Math.floor(z);
        if (bx < minX || bx > maxX || by < minY || by > maxY || bz < minZ || bz > maxZ) return false;
        int index = ((by - minY) * sizeZ + bz - minZ) * sizeX + bx - minX;
        if (waterExcluded.get(index)) return true;
        int slot = Arrays.binarySearch(partialKeys, index);
        if (slot < 0) return false;
        List<Box> boxes = partialBoxes[slot];
        for (int i = 0; i < boxes.size(); i++) {
            Box box = boxes.get(i);
            if (x >= box.minX && x < box.maxX && y >= box.minY && y < box.maxY
                    && z >= box.minZ && z < box.maxZ) return true;
        }
        return false;
    }

    /** Air kept dry by the hull, as opposed to the planks themselves. The sea can be seen through it. */
    public boolean dryAir(double x, double y, double z) {
        if (!excludesWater(x, y, z)) return false;
        int bx = (int) Math.floor(x), by = (int) Math.floor(y), bz = (int) Math.floor(z);
        int index = ((by - minY) * sizeZ + bz - minZ) * sizeX + bx - minX;
        if (interior.get(index)) return true;
        List<Box> shape = skin.get(index);
        if (shape == null) return false;
        for (int i = 0; i < shape.size(); i++) {
            Box box = shape.get(i);
            if (x >= box.minX && x < box.maxX && y >= box.minY && y < box.maxY
                    && z >= box.minZ && z < box.maxZ) return false;
        }
        return true;
    }

    /** How far below a point the lowest dry air within reach ends, or zero when planks cover all of it. */
    public double openingDepth(double x, double y, double z, double reach) {
        double depth = 0;
        // Start right at the surface, or a film of water over a sill is missed.
        for (double d = .005; d < reach; d += OPENING_STEP) if (dryAir(x, y - d, z)) depth = d + OPENING_STEP * .5;
        return depth;
    }
    private static final double OPENING_STEP = .125;

    /** Conservative whole-face meshing guard: partial cells cannot hide an entire world fluid block. */
    public boolean coversFullBox(double x0, double y0, double z0, double x1, double y1, double z1) {
        int ax = (int) Math.floor(x0), ay = (int) Math.floor(y0), az = (int) Math.floor(z0);
        int bx = (int) Math.floor(Math.nextDown(x1)), by = (int) Math.floor(Math.nextDown(y1)),
                bz = (int) Math.floor(Math.nextDown(z1));
        if (ax < minX || ay < minY || az < minZ || bx > maxX || by > maxY || bz > maxZ) return false;
        for (int y = ay; y <= by; y++) for (int z = az; z <= bz; z++) {
            int start = ((y - minY) * sizeZ + z - minZ) * sizeX + ax - minX;
            if (waterExcluded.nextClearBit(start) < start + bx - ax + 1) return false;
        }
        return true;
    }

    /** Volume that keeps water out of a hull cell: null for the whole cell, empty when the map does not cover it. */
    List<Box> dryBoxes(int x, int y, int z) {
        int index = ((y - minY) * sizeZ + (z - minZ)) * sizeX + (x - minX);
        if (waterExcluded.get(index)) return null;
        int slot = Arrays.binarySearch(partialKeys, index);
        return slot < 0 ? List.of() : partialBoxes[slot];
    }

    public int interiorCount() { return interior.cardinality(); }
    public int minX() { return minX; }
    public int minY() { return minY; }
    public int minZ() { return minZ; }
    public int maxX() { return maxX; }
    public int maxY() { return maxY; }
    public int maxZ() { return maxZ; }
    public long version() { return version; }
}
