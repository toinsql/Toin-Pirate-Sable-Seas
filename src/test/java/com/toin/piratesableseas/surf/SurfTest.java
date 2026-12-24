package com.toin.piratesableseas.surf;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class SurfTest {
    /** Depth of water, or minus the height of the ground above the sea plane in sixteenths, or null without a chunk. */
    private interface Land { Integer at(int x, int z); }

    /** Sea towards -z that deepens by one block every five, and a beach that rises by one every eight. */
    private static final Land BEACH = (x, z) -> z < 0 ? Math.min(15, 1 + -z / 5) : -(z / 8) * 16;

    private static SurfTile solve(Land land, int tx, int tz) {
        return solve(land, tx, tz, true);
    }

    private static SurfTile solve(Land land, int tx, int tz, boolean ocean) {
        var in = new SurfTerrain(SurfSolver.W);
        for (int x = 0; x < in.size; x++) for (int z = 0; z < in.size; z++) {
            int i = in.index(x, z);
            var here = land.at(tx - SurfSolver.MARGIN + x, tz - SurfSolver.MARGIN + z);
            in.ocean[i] = ocean;
            if (here == null) in.depth[i] = SurfTerrain.UNLOADED;
            else if (here > 0) in.depth[i] = (byte) (int) here;
            else in.top[i] = (byte) Math.min(-here, SurfTerrain.BLOCKED);
        }
        return new SurfSolver().solve(in, tx, tz);
    }

    private static float at(float[] field, SurfTile tile, int x, int z) {
        return field[SurfTile.corner(x - tile.x, z - tile.z)];
    }

    @Test void crestsComeStraightInAndArriveInOrder() {
        var tile = solve(BEACH, 0, -64);
        assertTrue(tile.hasWaves);
        for (int z = -40; z < -2; z++) {
            assertTrue(at(tile.time, tile, 32, z) > at(tile.time, tile, 32, z + 1), "time at " + z);
            assertEquals(1, at(tile.toZ, tile, 32, z), 0.01);
            assertEquals(1, at(tile.energy, tile, 32, z), 0.01);
            assertTrue(at(tile.shoaling, tile, 32, z) <= at(tile.shoaling, tile, 32, z + 1) + 1e-4, "shoaling at " + z);
        }
        assertEquals(20, at(tile.distance, tile, 32, -20), 0.6);
    }

    @Test void aBiggerWaveBreaksFartherOut() {
        var tile = solve(BEACH, 0, -64);
        int small = 0, big = 0;
        for (int z = -45; z < 0; z++) {
            if (0.8 * at(tile.shoaling, tile, 32, z) < 1) small = z;
            if (2.0 * at(tile.shoaling, tile, 32, z) < 1) big = z;
        }
        assertTrue(big < small - 2, big + " " + small);
        assertTrue(big > -30 && small < 0, big + " " + small);
    }

    @Test void aCoastThatDropsOffStillHasSurfUnlessItIsAWall() {
        var beach = solve((x, z) -> z < 0 ? Math.min(15, -z) : -(z / 7) * 16, 0, -64);
        var wall = solve((x, z) -> z < 0 ? Math.min(15, -z) : -SurfTerrain.BLOCKED, 0, -64);
        for (int x = 4; x < 60; x += 4) {
            assertTrue(1.6 * at(beach.shoaling, beach, x, -7) > 1, "beach at " + x);
            assertTrue(1.6 * at(beach.shoaling, beach, x, -25) < 1, "open water at " + x);
            assertTrue(1.6 * at(wall.shoaling, wall, x, -7) < 1, "wall at " + x);
        }
    }

    @Test void theWaterNeverOutrunsTheCrestThatCarriesIt() {
        for (double depth = 0.3; depth < 12; depth += 0.7) {
            double crest = SurfMath.speed(depth);
            for (double after = -3; after < 9; after += 0.05)
                assertTrue(Math.abs(SurfMath.current(after)) * SurfMath.slosh(4, crest) < 0.85 * crest, depth + " " + after);
        }
    }

    /** Rides crests in over a seabed full of holes and looks at their outline every twentieth of a second. */
    @Test void aBumpySeabedDoesNotMakeTheWaveFlicker() {
        Land bumps = (x, z) -> z >= 0 ? -(z / 8) * 16 : (int) Math.clamp(1.5 - z * 0.11
                + 1.6 * Math.sin(x * 0.45 + z * 0.3) * Math.sin(z * 0.52 - x * 0.2) + Math.sin(x * 0.21 + 2) * Math.sin(z * 0.17), 1, 15);
        var tile = solve(bumps, 0, -64);
        var shape = SurfShape.NEAR;
        int broke = 0;
        for (double height = 0.6; height < 2.4; height += 0.15) for (double start = 4; start < 60; start += 0.6) {
            double x = start, z = 64 - 40, level = SurfTile.level(height);
            double[] last = null;
            while (true) {
                double time = along(tile, x, z, c -> tile.time[c]);
                if (!(time > 0.1)) break;
                double toX = along(tile, x, z, c -> tile.toX[c]), toZ = along(tile, x, z, c -> tile.toZ[c]), length = Math.hypot(toX, toZ);
                double fallen = along(tile, x, z, c -> tile.fell(c, level)), strain = height * along(tile, x, z, c -> tile.shoaling[c]);
                double left = fallen <= 0 ? 1 : along(tile, x, z, c -> tile.kept(c, level));
                int now = shape.row(SurfMesher.pose(fallen, strain)), calm = shape.row(SurfMesher.rising(-Math.abs(fallen), strain));
                double[] outline = new double[shape.points * 2];
                for (int p = 0; p < shape.points; p++) {
                    outline[p * 2] = shape.front[calm + p] + (shape.front[now + p] - shape.front[calm + p]) * left;
                    outline[p * 2 + 1] = shape.up[calm + p] + (shape.up[now + p] - shape.up[calm + p]) * left;
                    if (last != null) for (int k = p * 2; k < p * 2 + 2; k++)
                        assertEquals(last[k], outline[k], 0.65, "height " + height + " at " + x + " " + z);
                }
                last = outline;
                if (fallen > 1) broke++;
                double step = 0.05 * along(tile, x, z, c -> tile.speed[c]) / length;
                x += toX * step;
                z += toZ * step;
                if (x < 1 || x > 63 || z > 63) break;
            }
        }
        assertTrue(broke > 1000, "waves that broke: " + broke);
    }

    private static double along(SurfTile tile, double x, double z, java.util.function.IntToDoubleFunction field) {
        int ix = (int) x, iz = (int) z, c = SurfTile.corner(ix, iz);
        double fx = x - ix, fz = z - iz;
        return (1 - fx) * ((1 - fz) * field.applyAsDouble(c) + fz * field.applyAsDouble(c + 1))
                + fx * ((1 - fz) * field.applyAsDouble(c + SurfTile.N) + fz * field.applyAsDouble(c + SurfTile.N + 1));
    }

    @Test void neighbouringTilesMeetWithoutASeam() {
        Land bay = (x, z) -> {
            double shore = 9 * Math.sin(x * 0.06) + 5 * Math.sin(x * 0.15 + 1);
            return z < shore ? Math.min(15, 1 + (int) ((shore - z) / 4)) : -(int) ((z - shore) / 7) * 16;
        };
        var a = solve(bay, 0, -64);
        var b = solve(bay, 64, -64);
        for (int z = -30; z < 0; z++) {
            float t = at(a.time, a, 64, z);
            assertEquals(t, at(b.time, b, 64, z), 0.06, "time at " + z);
            assertEquals(at(a.shoaling, a, 64, z), at(b.shoaling, b, 64, z), 0.05, "shoaling at " + z);
            assertEquals(at(a.energy, a, 64, z), at(b.energy, b, 64, z), 0.05, "energy at " + z);
        }
    }

    @Test void stillWatersStayStill() {
        Land pond = (x, z) -> Math.hypot(x - 32, z - 32) < 9 ? 3 : 0;
        assertFalse(solve(pond, 0, 0).hasWaves);
        assertFalse(solve(BEACH, 0, -64, false).hasWaves, "a lake as wide as the sea has no swell");
        assertFalse(solve((x, z) -> 15, 0, 0).hasWaves);
        assertFalse(solve((x, z) -> 0, 0, 0).hasWaves);
        assertFalse(solve((x, z) -> null, 0, 0).hasWaves);
    }

    @Test void aPostDoesNotBendTheWave() {
        var free = solve(BEACH, 0, -64);
        var post = solve((x, z) -> x == 32 && z == -12 ? Integer.valueOf(-32) : BEACH.at(x, z), 0, -64);
        for (int z = -40; z < -1; z++) assertEquals(at(free.time, free, 36, z), at(post.time, post, 36, z), 0.35, "time at " + z);
        assertEquals(0, post.cliffCount);
    }

    @Test void theSwashClimbsStepsButNotWalls() {
        var beach = solve(BEACH, 0, -8);
        int wet = 0;
        for (int i = 0; i < beach.shoreCount; i++) {
            if (beach.shoreWater[i]) continue;
            wet++;
            float least = Float.MAX_VALUE;
            for (int k = 0; k < 4; k++) least = Math.min(least, beach.shoreRun[i * 4 + k]);
            assertTrue(least < 16, "run " + least);
            if (beach.shoreTop[i] > 0.5f) assertTrue(least > 8, "the step costs run: " + least);
        }
        assertTrue(wet > 64 * 8, "cells " + wet);
        var wall = solve((x, z) -> z < 0 ? 12 : -127, 0, -32);
        for (int i = 0; i < wall.shoreCount; i++) assertTrue(wall.shoreWater[i], "no water stands on a cliff");
        assertTrue(wall.cliffCount >= 64);
        for (int c = 0; c < wall.cliffCount; c++) assertEquals(-1, wall.cliffOut[c * 2 + 1]);
    }

    @Test void everyoneSeesTheSameWave() {
        var one = new SurfTrain();
        var two = new SurfTrain();
        one.set(12345.6, 1.8, 0, 1);
        two.set(1, 1, 1, 0);
        two.set(12345.6 + 3, 1.8, 0, 1);
        for (int i = 0; i < SurfTrain.SLOTS; i++) for (int j = 0; j < SurfTrain.SLOTS; j++) {
            if (one.newest - i != two.newest - j) continue;
            assertEquals(one.age[i] + 3, two.age[j], 1e-6);
            assertEquals(one.height[i], two.height[j], 1e-9);
            assertEquals(one.seed[i], two.seed[j], 1e-9);
        }
        for (int i = 1; i < SurfTrain.SLOTS; i++) assertTrue(one.age[i] > one.age[i - 1] + 5);
    }

    @Test void theMeshIsFiniteAndStandsOnTheSea() {
        var field = new SurfField();
        for (int x = -64; x <= 64; x += 64) field.put(solve(BEACH, x, -64));
        var train = new SurfTrain();
        var mesh = new SurfMesher();
        int broken = 0, tubes = 0;
        for (double t = 5000; t < 5060; t += 0.35) {
            train.set(t, 2.0, 0, 1);
            mesh.build(field, train, 20, 66, 4, 96, 63, (x, z) -> 62.9, (a, b, c, d, e, f) -> false);
            assertTrue(mesh.frames > 0 && mesh.frames < SurfMesher.MAX_FRAMES);
            for (int s = 0; s < mesh.slices; s++) for (int f : new int[] {mesh.sliceA[s], mesh.sliceB[s]}) {
                for (int p : SurfMesher.SKIN[mesh.sliceDetail[s]]) {
                    int i = f * SurfMesher.P + p;
                    float y = mesh.y[i] + 66;
                    assertTrue(y > 62.7 && y < 67.5, "height " + y);
                    assertTrue(Math.abs(mesh.x[i]) < 120 && Math.abs(mesh.z[i]) < 120);
                    assertTrue(mesh.u[i] == mesh.u[i] && mesh.alpha[i] >= 0 && mesh.alpha[i] <= 1);
                }
                if (mesh.framePose[f] > 3) broken++;
                if (mesh.framePose[f] > 1.8 && mesh.framePose[f] < 3) tubes++;
            }
            for (int q = 0; q < mesh.quads * 4; q++) {
                assertTrue(mesh.foamA[q] >= 0 && mesh.foamA[q] <= 1);
                assertTrue(mesh.foamZ[q] + 4 < 1, "foam stays on the water");
            }
        }
        assertTrue(broken > 0 && tubes > 0);
    }

    @Test void aSmallSeaDoesNotBreakFarOut() {
        var field = new SurfField();
        field.put(solve(BEACH, 0, -64));
        var train = new SurfTrain();
        var mesh = new SurfMesher();
        for (double t = 900; t < 960; t += 0.5) {
            train.set(t, 0.5, 0, 1);
            mesh.build(field, train, 32, 66, 0, 96, 63, (x, z) -> 62.9, (a, b, c, d, e, f) -> false);
            for (int f = 0; f < mesh.frames; f++) assertFalse(mesh.framePose[f] > 1.01 && mesh.frameZ[f] < -9);
        }
    }

    @Test void theWaterGoesOutAndInAndEndsWhereItBegan() {
        double least = 0, most = 0, sum = 0, step = 0.001;
        for (double t = -4; t < 10; t += step) {
            double here = SurfMath.carry(t);
            least = Math.min(least, here);
            most = Math.max(most, here);
            sum += SurfMath.current(t) * step;
            assertEquals(here, sum, 0.01, "the current adds up to the distance at " + t);
        }
        assertEquals(0, sum, 0.01);
        assertTrue(least < -0.3 && most > 0.95);
        assertTrue(SurfMath.current(-1.5) < 0, "it pulls out to sea before the crest");
        assertTrue(SurfMath.current(0) > 0.8, "and shoves in under it");
        assertTrue(SurfMath.current(4) < 0, "and drains back after it");
    }

    @Test void theShadersUseTheSameNumbers() throws Exception {
        var glsl = Files.readString(Path.of("src/main/resources/assets/sableseas/shaders/include/surf.glsl"));
        assertTrue(glsl.contains("SURF_UP = " + SurfMath.UP));
        assertTrue(glsl.contains("SURF_DOWN = " + SurfMath.DOWN));
        assertTrue(glsl.contains("SURF_SPAN = " + SurfMesher.FOAM_SPAN));
        assertTrue(glsl.contains("height <= 0.12 ? 0.0 : 0.6 + 3.6 * height"));
        assertEquals(0.6 + 3.6, SurfMath.reach(1), 1e-9);
        assertTrue(Files.readString(Path.of("src/main/resources/assets/sableseas/shaders/core/surf_shore.vsh"))
                .contains("(0.79 + 0.21 * dot(inland, Swell.xy))"));
        assertEquals(1, SurfMath.exposure(0, 1, 0, 1), 1e-9);
        assertEquals(0.58, SurfMath.exposure(0, 1, 0, -1), 1e-9);
        // Every pattern of the shore shader has to repeat inside the wrap.
        for (double span : new double[] {24, 5, 2.4, 7.5, 7.5 / 2.7}) assertEquals(0, Math.IEEEremainder(SurfMesher.WRAP / span, 1), 1e-9);
    }
}
