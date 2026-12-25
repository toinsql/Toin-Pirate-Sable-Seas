package com.toin.piratesableseas.client;

/** Read-only view of the current frame's final LOD triangles, before hull clipping. */
final class RenderedOceanSurface {
    private final Grid[] grids = {new Grid(), new Grid(), new Grid()};
    final HullWaveContact contact = new HullWaveContact();
    int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
    private static final class Grid {
        float[] heights; boolean[] water;
        int minX, minZ, step, steps, count;
    }
    double rimHeadAt(double[] pose, com.toin.piratesableseas.hull.HullCrestMask.Rim rim, double[] world) {
        double head = 0;
        for (int sample = -1; sample <= 1; sample++) {
            double side = sample * 0.49;
            double surface = localHeightAt(pose, rim.x() + rim.dx() * 0.04 + rim.dz() * side, rim.y(),
                    rim.z() + rim.dz() * 0.04 - rim.dx() * side, world, true);
            if (Double.isFinite(surface)) head = Math.max(head, surface - rim.y());
        }
        return head;
    }
    void clear() {
        for (Grid grid : grids) grid.steps = 0;
        minX = minZ = Integer.MAX_VALUE;
        maxX = maxZ = Integer.MIN_VALUE;
        contact.clear();
    }
    double localHeightAt(double[] pose, double x, double seedY, double z, double[] world) {
        return localHeightAt(pose, x, seedY, z, world, false);
    }
    private double localHeightAt(double[] pose, double x, double seedY, double z, double[] world, boolean incident) {
        double vertical = pose[8] * (1 - 2 * (pose[3] * pose[3] + pose[5] * pose[5]));
        if (vertical < 0.1) return Double.NaN;
        double y = seedY;
        for (int i = 0; i < 5; i++) {
            com.toin.piratesableseas.hull.HullTransformMath.localToWorld(x * pose[7], y * pose[8], z * pose[9],
                    pose[0], pose[1], pose[2], pose[3], pose[4], pose[5], pose[6], world);
            double surface = incident ? rawHeightAt(world[0], world[2]) : heightAt(world[0], world[2]);
            if (!Double.isFinite(surface)) break;
            double error = surface - world[1];
            if (Math.abs(error) < 0.001) return y;
            y += error / vertical;
        }
        // A steep crest can prevent fixed-point convergence on a rolled ship.
        // Bracket the intersection and bisect instead of dropping that frame.
        double previousY = seedY, previousError = errorAt(pose, x, seedY, z, world, incident);
        if (!Double.isFinite(previousError)) return Double.NaN;
        double direction = Math.signum(previousError);
        for (int step = 1; step <= 64; step++) {
            double nextY = seedY + direction * step / vertical;
            double nextError = errorAt(pose, x, nextY, z, world, incident);
            if (!Double.isFinite(nextError)) return Double.NaN;
            if (previousError * nextError <= 0) {
                double a = previousY, b = nextY, ea = previousError;
                for (int i = 0; i < 24; i++) {
                    double mid = (a + b) * 0.5, em = errorAt(pose, x, mid, z, world, incident);
                    if (!Double.isFinite(em)) return Double.NaN;
                    if (Math.abs(em) < 0.001) return mid;
                    if (ea * em <= 0) b = mid; else { a = mid; ea = em; }
                }
                return (a + b) * 0.5;
            }
            previousY = nextY; previousError = nextError;
        }
        return Double.NaN;
    }
    private double errorAt(double[] pose, double x, double y, double z, double[] world, boolean incident) {
        com.toin.piratesableseas.hull.HullTransformMath.localToWorld(x * pose[7], y * pose[8], z * pose[9],
                pose[0], pose[1], pose[2], pose[3], pose[4], pose[5], pose[6], world);
        return (incident ? rawHeightAt(world[0], world[2]) : heightAt(world[0], world[2])) - world[1];
    }
    void set(int ring, float[] heights, boolean[] water, int minX, int minZ, int step, int steps, int count) {
        Grid grid = grids[ring];
        grid.heights = heights; grid.water = water; grid.minX = minX; grid.minZ = minZ;
        grid.step = step; grid.steps = steps; grid.count = count;
        this.minX = Math.min(this.minX, minX);
        this.minZ = Math.min(this.minZ, minZ);
        maxX = Math.max(maxX, minX + step * steps);
        maxZ = Math.max(maxZ, minZ + step * steps);
    }
    /** At least as high as every point of the sea in this rectangle, before any contact with a hull. */
    double highest(double x0, double z0, double x1, double z1) {
        double top = Double.NEGATIVE_INFINITY;
        for (Grid g : grids) {
            if (g.steps <= 0 || x1 < g.minX || z1 < g.minZ || x0 > g.minX + g.step * g.steps || z0 > g.minZ + g.step * g.steps) continue;
            int i0 = Math.max(0, (int) Math.floor((x0 - g.minX) / g.step)), i1 = Math.min(g.steps, (int) Math.ceil((x1 - g.minX) / g.step));
            int j0 = Math.max(0, (int) Math.floor((z0 - g.minZ) / g.step)), j1 = Math.min(g.steps, (int) Math.ceil((z1 - g.minZ) / g.step));
            for (int i = i0; i <= i1; i++) for (int j = j0; j <= j1; j++) top = Math.max(top, g.heights[i * g.count + j]);
            // The finer meshes come first and hide the ones around them.
            if (x0 >= g.minX && z0 >= g.minZ && x1 <= g.minX + g.step * g.steps && z1 <= g.minZ + g.step * g.steps) break;
        }
        return top;
    }
    double heightAt(double x, double z) {
        return rawHeightAt(x, z) + contact.at(x, z);
    }
    double rawHeightAt(double x, double z) {
        for (Grid g : grids) {
            if (g.steps <= 0 || x < g.minX || z < g.minZ || x > g.minX + g.step * g.steps || z > g.minZ + g.step * g.steps) continue;
            double fx = x - g.minX, fz = z - g.minZ;
            if (g.step != 1) {
                fx /= g.step;
                fz /= g.step;
            }
            int i = Math.min(g.steps - 1, (int) fx);
            int j = Math.min(g.steps - 1, (int) fz);
            int a = i * g.count + j, b = (i + 1) * g.count + j;
            // Same whole-quad water rejection as OceanRenderer.
            if (!g.water[a] && !g.water[a + 1] && !g.water[b] && !g.water[b + 1]) return Double.NaN;
            return OceanMeshMath.interpolateFace(g.heights[a], g.heights[a + 1], g.heights[b], g.heights[b + 1],
                    (float) (fx - i), (float) (fz - j));
        }
        return Double.NaN;
    }
}
