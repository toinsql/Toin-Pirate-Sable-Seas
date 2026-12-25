package com.toin.piratesableseas.flood;

import com.toin.piratesableseas.hull.HullInteriorMap;
import java.util.Objects;

/** Water levels for the cells of an immutable hull classification. */
public final class FloodGrid {
    @FunctionalInterface
    public interface InflowSource { double headAt(int x, int y, int z); }

    @FunctionalInterface
    public interface SolidQuery extends HullInteriorMap.SolidQuery {}

    private static final int[][] FACES = {
            {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0}
    };
    private final HullInteriorMap interior;
    private final int sx, sz;
    private final float[] level;
    private final float[] before, available;
    /** Every cell that can ever hold water, in rising order. The box around a hull is mostly sea and masts. */
    private final int[] inside;
    private double[] outgoing, incoming, delta;
    private Topology frozen;
    private int revision, summed = -1;
    private final double[] sum = new double[4];

    /** Flat neighbour tables for one hull geometry, so a step visits only the cells that can hold water. */
    private final class Topology {
        final int[] cells, near, openings;
        final boolean[] floor;
        Topology(HullInteriorMap.SolidQuery solid) {
            int[] found = new int[interior.interiorCount()], links = new int[found.length * 6], open = new int[16];
            boolean[] resting = new boolean[found.length];
            int n = 0, count = 0;
            for (int y = interior.minY(); y <= interior.maxY(); y++)
                for (int z = interior.minZ(); z <= interior.maxZ(); z++)
                    for (int x = interior.minX(); x <= interior.maxX(); x++) {
                        if (!interior.isInterior(x, y, z) || solid.isSolid(x, y, z)) continue;
                        for (int f = 0; f < 6; f++) {
                            int nx = x + FACES[f][0], ny = y + FACES[f][1], nz = z + FACES[f][2];
                            boolean closed = solid.isSolid(nx, ny, nz), room = interior.isInterior(nx, ny, nz);
                            links[n * 6 + f] = room && !closed ? index(nx, ny, nz) : -1;
                            if (f == 5) resting[n] = closed;
                            if (room || closed) continue;
                            if (count == open.length) open = java.util.Arrays.copyOf(open, count * 2);
                            open[count++] = n * 6 + f;
                        }
                        found[n++] = index(x, y, z);
                    }
            cells = java.util.Arrays.copyOf(found, n);
            near = java.util.Arrays.copyOf(links, n * 6);
            floor = java.util.Arrays.copyOf(resting, n);
            openings = java.util.Arrays.copyOf(open, count);
        }
        boolean supported(int n) {
            return floor[n] || near[n * 6 + 5] >= 0 && level[near[n * 6 + 5]] >= 1;
        }
    }

    /** Keeps one geometry for every later step. The owner builds a new grid whenever the hull changes. */
    void freeze(HullInteriorMap.SolidQuery solid) { if (frozen == null) frozen = new Topology(solid); }
    private Topology topology(HullInteriorMap.SolidQuery solid) { return frozen != null ? frozen : new Topology(solid); }

    /** Changes with every change of water. */
    int revision() { return revision; }

    /** Volume and first moment in plot coordinates, recomputed only after a change. */
    double[] contents() {
        if (summed == revision) return sum;
        summed = revision;
        java.util.Arrays.fill(sum, 0);
        int layer = sx * sz;
        for (int i : inside) {
            float amount = level[i];
            if (amount == 0) continue;
            sum[0] += amount;
            sum[1] += amount * (interior.minX() + i % sx + 0.5);
            sum[2] += amount * (interior.minY() + i / layer + 0.5);
            sum[3] += amount * (interior.minZ() + i / sx % sz + 0.5);
        }
        return sum;
    }

    public FloodGrid(HullInteriorMap interior) {
        this.interior = Objects.requireNonNull(interior, "interior");
        sx = interior.maxX() - interior.minX() + 1;
        sz = interior.maxZ() - interior.minZ() + 1;
        level = new float[sx * sz * (interior.maxY() - interior.minY() + 1)];
        before = new float[level.length];
        available = new float[level.length];
        int[] cells = new int[interior.interiorCount()];
        int n = 0;
        for (int y = interior.minY(); y <= interior.maxY(); y++)
            for (int z = interior.minZ(); z <= interior.maxZ(); z++)
                for (int x = interior.minX(); x <= interior.maxX(); x++) if (interior.isInterior(x, y, z)) cells[n++] = index(x, y, z);
        inside = n == cells.length ? cells : java.util.Arrays.copyOf(cells, n);
    }

    public int index(int x, int y, int z) {
        if (x < interior.minX() || x > interior.maxX() || y < interior.minY() || y > interior.maxY()
                || z < interior.minZ() || z > interior.maxZ()) throw new IndexOutOfBoundsException();
        return ((y - interior.minY()) * sz + z - interior.minZ()) * sx + x - interior.minX();
    }

    public float get(int x, int y, int z) { return level[index(x, y, z)]; }
    /** Returns the amount actually retained; a full/non-interior cell accepts nothing. */
    public float add(int x, int y, int z, float amount) {
        if (!Float.isFinite(amount) || amount < 0) throw new IllegalArgumentException("Invalid inflow");
        if (!interior.isInterior(x, y, z)) return 0;
        int i = index(x, y, z);
        float accepted = Math.min(amount, Math.max(0, 1 - level[i]));
        level[i] += accepted;
        if (accepted > 0) revision++;
        return accepted;
    }

    public void set(int x, int y, int z, float value) {
        if (!Float.isFinite(value) || value < 0 || value > 1 || (!interior.isInterior(x, y, z) && value != 0))
            throw new IllegalArgumentException("Invalid water level");
        level[index(x, y, z)] = value;
        revision++;
    }

    public float totalVolume() { return (float) contents()[0]; }

    /** Sets all interior cells to the requested level. */
    public void fill(float value) {
        if (!Float.isFinite(value) || value < 0 || value > 1) throw new IllegalArgumentException("Invalid water level");
        for (int y = interior.minY(); y <= interior.maxY(); y++)
            for (int z = interior.minZ(); z <= interior.maxZ(); z++)
                for (int x = interior.minX(); x <= interior.maxX(); x++)
                    if (interior.isInterior(x, y, z)) level[index(x, y, z)] = value;
        revision++;
    }

    /** Counts exposed interior faces, including dry openings and an open deck. */
    public int countOpenings(HullInteriorMap.SolidQuery solid) {
        Objects.requireNonNull(solid, "solid");
        int count = 0;
        for (int y = interior.minY(); y <= interior.maxY(); y++)
            for (int z = interior.minZ(); z <= interior.maxZ(); z++)
                for (int x = interior.minX(); x <= interior.maxX(); x++) {
                    if (!interior.isInterior(x, y, z) || solid.isSolid(x, y, z)) continue;
                    for (int[] d : FACES) {
                        int nx = x + d[0], ny = y + d[1], nz = z + d[2];
                        if (!interior.isInterior(nx, ny, nz) && !solid.isSolid(nx, ny, nz)) count++;
                    }
                }
        return count;
    }

    public float[] snapshot() { return level.clone(); }

    /** Levels in 255 steps, the way they are sent and saved. */
    byte[] bytes() {
        byte[] bytes = new byte[level.length];
        for (int i : inside) if (level[i] != 0) bytes[i] = (byte) Math.round(level[i] * 255);
        return bytes;
    }

    /** Copies levels at coordinates that remain interior in both maps. */
    public static float[] remap(HullInteriorMap oldMap, float[] oldLevels, HullInteriorMap newMap) {
        Objects.requireNonNull(oldMap, "oldMap");
        Objects.requireNonNull(newMap, "newMap");
        Objects.requireNonNull(oldLevels, "oldLevels");
        int oldX = oldMap.maxX() - oldMap.minX() + 1, oldZ = oldMap.maxZ() - oldMap.minZ() + 1;
        int newX = newMap.maxX() - newMap.minX() + 1, newZ = newMap.maxZ() - newMap.minZ() + 1;
        if (oldLevels.length != oldX * oldZ * (oldMap.maxY() - oldMap.minY() + 1))
            throw new IllegalArgumentException("Incorrect grid size");
        for (float value : oldLevels)
            if (!Float.isFinite(value) || value < 0 || value > 1) throw new IllegalArgumentException("Invalid water level");
        float[] result = new float[newX * newZ * (newMap.maxY() - newMap.minY() + 1)];
        for (int y = Math.max(oldMap.minY(), newMap.minY()); y <= Math.min(oldMap.maxY(), newMap.maxY()); y++)
            for (int z = Math.max(oldMap.minZ(), newMap.minZ()); z <= Math.min(oldMap.maxZ(), newMap.maxZ()); z++)
                for (int x = Math.max(oldMap.minX(), newMap.minX()); x <= Math.min(oldMap.maxX(), newMap.maxX()); x++)
                    if (oldMap.isInterior(x, y, z) && newMap.isInterior(x, y, z)) {
                        int oldIndex = ((y - oldMap.minY()) * oldZ + z - oldMap.minZ()) * oldX + x - oldMap.minX();
                        int newIndex = ((y - newMap.minY()) * newZ + z - newMap.minZ()) * newX + x - newMap.minX();
                        result[newIndex] = oldLevels[oldIndex];
                    }
        return result;
    }

    /** Removes up to amount from a cell by its map index and returns the amount removed. */
    public float drain(int cellIndex, float amount) {
        if (cellIndex < 0 || cellIndex >= level.length) throw new IndexOutOfBoundsException();
        if (!Float.isFinite(amount) || amount < 0) throw new IllegalArgumentException("Invalid drain amount");
        float removed = Math.min(level[cellIndex], amount);
        level[cellIndex] -= removed;
        if (removed > 0) revision++;
        return removed;
    }

    /** Takes water from the lowest cells first, as the foot of a pump does. Returns the amount removed. */
    public float bail(float amount) {
        if (!Float.isFinite(amount) || amount <= 0 || totalVolume() <= 0) return 0;
        float left = amount;
        for (int k = 0; k < inside.length && left > 0; k++) {
            int i = inside[k];
            if (level[i] <= 0) continue;
            float taken = Math.min(level[i], left);
            level[i] -= taken;
            left -= taken;
        }
        if (left < amount) revision++;
        return amount - left;
    }

    public void load(float[] data) {
        Objects.requireNonNull(data, "data");
        if (data.length != level.length) throw new IllegalArgumentException("Incorrect grid size");
        for (int y = interior.minY(); y <= interior.maxY(); y++)
            for (int z = interior.minZ(); z <= interior.maxZ(); z++)
                for (int x = interior.minX(); x <= interior.maxX(); x++) {
                    float value = data[index(x, y, z)];
                    if (!Float.isFinite(value) || value < 0 || value > 1
                            || (value != 0 && !interior.isInterior(x, y, z)))
                        throw new IllegalArgumentException("Invalid water level");
                }
        System.arraycopy(data, 0, level, 0, level.length);
        revision++;
    }

    public boolean step(HullInteriorMap.SolidQuery solid, InflowSource sea, double dt, double k) {
        return step(solid, sea, dt, k, true);
    }

    public boolean step(HullInteriorMap.SolidQuery solid, InflowSource sea, double dt, double k, boolean openTop) {
        Objects.requireNonNull(solid, "solid");
        Objects.requireNonNull(sea, "sea");
        if (!Double.isFinite(dt) || !Double.isFinite(k) || dt < 0 || k < 0)
            throw new IllegalArgumentException("Invalid step parameters");
        var net = topology(solid);
        boolean wet = contents()[0] > 0;
        if (!wet && net.openings.length == 0) return false;
        for (int i : inside) before[i] = available[i] = level[i]; // A received parcel advances only one face in this step.
        int layer = sx * sz;
        boolean entered = false;
        for (int opening : net.openings) {
            int face = opening % 6;
            if (!openTop && face == 4) continue; // Overtopping arrives as bounded spray parcels instead.
            int i = net.cells[opening / 6];
            int x = interior.minX() + i % sx, y = interior.minY() + i / layer, z = interior.minZ() + i / sx % sz;
            int ny = y + FACES[face][1];
            double head = sea.headAt(x + FACES[face][0], ny, z + FACES[face][2]);
            double difference = ny + head - (y + level[i]);
            if (difference < 0) {
                level[i] -= (float) Math.min(level[i], k * Math.sqrt(-difference) * dt);
            } else if (head > 0 && difference > 0) {
                // Pressure at a submerged breach can feed the next layer through a full column.
                // Admit at most one face's flow, stopping at a closed deck or the sea surface.
                double remaining = k * Math.sqrt(head) * dt;
                entered = true;
                for (int top = y, target = i; remaining > 0 && top <= interior.maxY() && top < ny + head; top++, target += layer) {
                    if (top > y && (!interior.isInterior(x, top, z) || solid.isSolid(x, top, z))) break;
                    double room = Math.min(1, ny + head - top) - level[target];
                    if (room > 0) {
                        float admitted = (float) Math.min(room, remaining);
                        level[target] += admitted;
                        remaining -= admitted;
                    }
                    if (level[target] < 1) break;
                }
            }
        }
        if (!wet && !entered) return false;
        for (int n = 0; n < net.cells.length; n++) {
            int i = net.cells[n], below = net.near[n * 6 + 5];
            if (below < 0) continue;
            float move = Math.min(Math.min(available[i], Math.min(level[i], 1 - level[below])), 0.5f);
            level[i] -= move;
            available[i] -= move;
            level[below] += move;
        }
        // All horizontal transfers use the same state; scale competing transfers
        // to keep sources nonnegative and destinations within their capacity.
        if (delta == null) { outgoing = new double[level.length]; incoming = new double[level.length]; delta = new double[level.length]; }
        for (int i : inside) outgoing[i] = incoming[i] = delta[i] = 0;
        for (int n = 0; n < net.cells.length; n++) {
            int i = net.cells[n];
            if (level[i] <= 0.02 || !net.supported(n)) continue;
            for (int f = 0; f < 4; f++) {
                int j = net.near[n * 6 + f];
                if (j < 0) continue;
                double diff = level[i] - level[j];
                if (diff > 0.02) { outgoing[i] += diff * 0.25; incoming[j] += diff * 0.25; }
            }
        }
        for (int n = 0; n < net.cells.length; n++) {
            int i = net.cells[n];
            if (outgoing[i] == 0) continue;
            for (int f = 0; f < 4; f++) {
                int j = net.near[n * 6 + f];
                if (j < 0) continue;
                double diff = level[i] - level[j];
                if (diff <= 0.02) continue;
                double scale = Math.min(1, Math.min(Math.min(available[i], level[i]) / outgoing[i], (1 - level[j]) / incoming[j]));
                double move = diff * 0.25 * scale;
                delta[i] -= move;
                delta[j] += move;
            }
        }
        boolean changed = false, moved = false;
        for (int i : inside) {
            level[i] = (float) (level[i] + delta[i]);
            moved |= level[i] != before[i];
            if (Math.abs(level[i] - before[i]) > 0.001f) changed = true;
        }
        if (moved) revision++;
        return changed;
    }

    /** Equalize gravitational head along each shared face, including inverted hulls. */
    public void tilt(HullInteriorMap.SolidQuery solid,double gx,double gy,double gz){
        if(gy>.99999 || contents()[0]<=0)return;
        double[] slope={gx,gz,gy};
        var net=topology(solid);
        boolean moved=false;
        for(int n=0;n<net.cells.length;n++){
            int i=net.cells[n];
            for(int k=0;k<3;k++){
                int j=net.near[n*6+k*2];
                if(j<0 || level[i]==0 && level[j]==0)continue;
                double head=level[i]-level[j]-slope[k];
                float flow=(float)Math.clamp(head*.25,-Math.min(level[j],1-level[i]),Math.min(level[i],1-level[j]));
                if(Math.abs(flow)<1e-5f)continue;
                level[i]-=flow;level[j]+=flow;
                moved=true;
            }
        }
        if(moved)revision++;
    }
}
