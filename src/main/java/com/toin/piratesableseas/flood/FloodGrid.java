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

    public FloodGrid(HullInteriorMap interior) {
        this.interior = Objects.requireNonNull(interior, "interior");
        sx = interior.maxX() - interior.minX() + 1;
        sz = interior.maxZ() - interior.minZ() + 1;
        level = new float[sx * sz * (interior.maxY() - interior.minY() + 1)];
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
        return accepted;
    }

    public void set(int x, int y, int z, float value) {
        if (!Float.isFinite(value) || value < 0 || value > 1 || (!interior.isInterior(x, y, z) && value != 0))
            throw new IllegalArgumentException("Invalid water level");
        level[index(x, y, z)] = value;
    }

    public float totalVolume() {
        double sum = 0;
        for (float value : level) sum += value;
        return (float) sum;
    }

    /** Sets all interior cells to the requested level. */
    public void fill(float value) {
        if (!Float.isFinite(value) || value < 0 || value > 1) throw new IllegalArgumentException("Invalid water level");
        for (int y = interior.minY(); y <= interior.maxY(); y++)
            for (int z = interior.minZ(); z <= interior.maxZ(); z++)
                for (int x = interior.minX(); x <= interior.maxX(); x++)
                    if (interior.isInterior(x, y, z)) level[index(x, y, z)] = value;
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
        return removed;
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
    }

    public boolean step(HullInteriorMap.SolidQuery solid, InflowSource sea, double dt, double k) {
        return step(solid, sea, dt, k, true);
    }

    public boolean step(HullInteriorMap.SolidQuery solid, InflowSource sea, double dt, double k, boolean openTop) {
        Objects.requireNonNull(solid, "solid");
        Objects.requireNonNull(sea, "sea");
        if (!Double.isFinite(dt) || !Double.isFinite(k) || dt < 0 || k < 0)
            throw new IllegalArgumentException("Invalid step parameters");
        float[] before = level.clone();
        float[] available = before.clone(); // A received parcel advances only one face in this step.
        for (int y = interior.minY(); y <= interior.maxY(); y++)
            for (int z = interior.minZ(); z <= interior.maxZ(); z++)
                for (int x = interior.minX(); x <= interior.maxX(); x++) {
                    if (!interior.isInterior(x, y, z) || solid.isSolid(x, y, z)) continue;
                    int i = index(x, y, z);
                    for (int[] d : FACES) {
                        if (!openTop && d[1] > 0) continue; // Overtopping arrives as bounded spray parcels instead.
                        int nx = x + d[0], ny = y + d[1], nz = z + d[2];
                        if (interior.isInterior(nx, ny, nz) || solid.isSolid(nx, ny, nz)) continue;
                        double head = sea.headAt(nx, ny, nz);
                        double difference = ny + head - (y + level[i]);
                        if (difference < 0) {
                            level[i] -= (float) Math.min(level[i], k * Math.sqrt(-difference) * dt);
                        } else if (head > 0 && difference > 0) {
                            // Pressure at a submerged breach can feed the next layer through a full column.
                            // Admit at most one face's flow, stopping at a closed deck or the sea surface.
                            double remaining=k*Math.sqrt(head)*dt;
                            for(int top=y;remaining>0 && top<=interior.maxY() && top<ny+head;top++) {
                                if(top>y && (!interior.isInterior(x,top,z) || solid.isSolid(x,top,z))) break;
                                int target=index(x,top,z);
                                double room=Math.min(1,ny+head-top)-level[target];
                                if(room>0) {
                                    float admitted=(float)Math.min(room,remaining);
                                    level[target]+=admitted;
                                    remaining-=admitted;
                                }
                                if(level[target]<1) break;
                            }
                        }
                    }
                }
        for (int y = interior.minY() + 1; y <= interior.maxY(); y++)
            for (int z = interior.minZ(); z <= interior.maxZ(); z++)
                for (int x = interior.minX(); x <= interior.maxX(); x++) {
                    if (!interior.isInterior(x, y, z) || !interior.isInterior(x, y - 1, z)
                            || solid.isSolid(x, y, z) || solid.isSolid(x, y - 1, z)) continue;
                    int i = index(x, y, z), below = index(x, y - 1, z);
                    float move = Math.min(Math.min(available[i], Math.min(level[i], 1 - level[below])), 0.5f);
                    level[i] -= move;
                    available[i] -= move;
                    level[below] += move;
                }
        // All horizontal transfers use the same state; scale competing transfers
        // to keep sources nonnegative and destinations within their capacity.
        double[] outgoing = new double[level.length], incoming = new double[level.length];
        for (int y = interior.minY(); y <= interior.maxY(); y++)
            for (int z = interior.minZ(); z <= interior.maxZ(); z++)
                for (int x = interior.minX(); x <= interior.maxX(); x++) {
                    if (!supported(solid, x, y, z)) continue;
                    int i = index(x, y, z);
                    for (int n = 0; n < 4; n++) {
                        int nx = x + FACES[n][0], nz = z + FACES[n][2];
                        if (!interior.isInterior(nx, y, nz) || solid.isSolid(nx, y, nz)) continue;
                        int j = index(nx, y, nz);
                        double diff = level[i] - level[j];
                        if (diff > 0.02) { outgoing[i] += diff * 0.25; incoming[j] += diff * 0.25; }
                    }
                }
        double[] delta = new double[level.length];
        for (int y = interior.minY(); y <= interior.maxY(); y++)
            for (int z = interior.minZ(); z <= interior.maxZ(); z++)
                for (int x = interior.minX(); x <= interior.maxX(); x++) {
                    if (!supported(solid, x, y, z)) continue;
                    int i = index(x, y, z);
                    for (int n = 0; n < 4; n++) {
                        int nx = x + FACES[n][0], nz = z + FACES[n][2];
                        if (!interior.isInterior(nx, y, nz) || solid.isSolid(nx, y, nz)) continue;
                        int j = index(nx, y, nz);
                        double diff = level[i] - level[j];
                        if (diff <= 0.02) continue;
                        double scale = Math.min(1, Math.min(Math.min(available[i], level[i]) / outgoing[i], (1 - level[j]) / incoming[j]));
                        double move = diff * 0.25 * scale;
                        delta[i] -= move;
                        delta[j] += move;
                    }
                }
        boolean changed = false;
        for (int i = 0; i < level.length; i++) {
            level[i] = (float) (level[i] + delta[i]);
            if (Math.abs(level[i] - before[i]) > 0.001f) changed = true;
        }
        return changed;
    }

    /** Equalize gravitational head along each shared face, including inverted hulls. */
    public void tilt(HullInteriorMap.SolidQuery solid,double gx,double gy,double gz){
        if(gy>.99999)return;
        double[] slope={gx,gz,gy};
        for(int y=interior.minY();y<=interior.maxY();y++)
            for(int z=interior.minZ();z<=interior.maxZ();z++)
                for(int x=interior.minX();x<=interior.maxX();x++){
                    if(!interior.isInterior(x,y,z)||solid.isSolid(x,y,z))continue;
                    int i=index(x,y,z);
                    for(int n=0;n<3;n++){
                        int[] d=FACES[n*2];
                        int a=x+d[0],b=y+d[1],c=z+d[2];
                        if(!interior.isInterior(a,b,c)||solid.isSolid(a,b,c))continue;
                        int j=index(a,b,c);
                        double head=level[i]-level[j]-slope[n];
                        float flow=(float)Math.clamp(head*.25,-Math.min(level[j],1-level[i]),Math.min(level[i],1-level[j]));
                        level[i]-=flow;level[j]+=flow;
                    }
                }
    }

    private boolean supported(HullInteriorMap.SolidQuery solid, int x, int y, int z) {
        if (!interior.isInterior(x, y, z) || solid.isSolid(x, y, z)) return false;
        if (solid.isSolid(x, y - 1, z)) return true;
        return interior.isInterior(x, y - 1, z) && get(x, y - 1, z) >= 1;
    }
}
