package com.toin.piratesableseas.surf;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** What the surf does to things in the water. The beach of {@link SurfTest}: sea towards -z, sand from z = 0. */
class SurfMotionTest {
    private static final SurfTile SEA = SurfTest.solve(SurfTest.BEACH, 0, -64), SAND = SurfTest.solve(SurfTest.BEACH, 0, 0);
    private static final double START = 50_000;

    private static SurfMotion.Sample at(double seconds, double height, double x, double z) {
        var train = new SurfTrain();
        train.set(seconds, height, 0, 1);
        var out = new SurfMotion.Sample();
        assertTrue(SurfMotion.sample(SEA, train, x, z, 1, out), "no surf at " + z);
        return out;
    }

    @Test void theWaterThatPushesIsTheWaterThatIsDrawn() {
        var field = new SurfField();
        field.put(SEA);
        field.put(SAND);
        var train = new SurfTrain();
        var mesh = new SurfMesher();
        var out = new SurfMotion.Sample();
        int crests = 0, points = 0;
        double worst = 0, sum = 0;
        for (double t = START; t < START + 60; t += 0.35) {
            train.set(t, 1.8, 0, 1);
            mesh.build(field, train, 32, 66, -10, 96, 63, (x, z) -> 62.9, (a, b, c, d, e, f) -> false);
            for (int f = 0; f < mesh.frames; f++) {
                double x = 32 + mesh.frameX[f], z = -10 + mesh.frameZ[f];
                if (x < 1 || x > 63 || z > -1 || z < -30 || mesh.frameHeight[f] < 0.3 || !SurfMotion.sample(SEA, train, x, z, 1, out)) continue;
                assertEquals(mesh.y[f * SurfMesher.P + 6] + 66 - 62.9, out.height, 0.3, "crest at " + z + " pose " + mesh.framePose[f]);
                crests++;
                // The back and the crest, and the foot in front. In between hangs the lip.
                for (int p : SurfMesher.SKIN[mesh.frameDetail[f]]) {
                    int i = f * SurfMesher.P + p;
                    double pz = -10 + mesh.z[i], px = 32 + mesh.x[i];
                    boolean lip = mesh.framePose[f] > 1.2 && mesh.framePose[f] < 4.6 && pz > z - 0.2;
                    if (lip || pz > -1 || px < 1 || px > 63 || !SurfMotion.sample(SEA, train, px, pz, 1, out)) continue;
                    double miss = Math.abs(out.height - (mesh.y[i] + 66 - 62.9));
                    worst = Math.max(worst, miss);
                    sum += miss;
                    points++;
                }
            }
        }
        assertTrue(crests > 1000 && points > 10000, crests + " " + points);
        System.out.printf("SURF desenho e empurrao: media %.3f, pior %.3f blocos em %d pontos%n", sum / points, worst, points);
        assertTrue(sum / points < 0.12, "mean " + sum / points);
        assertTrue(worst < 0.9, "worst " + worst); // on the steep front, softened on purpose
    }

    /** {@code SurfRenderer} tells the far side of a wave by this winding. */
    @Test void everyFaceOfTheSkinTurnsTheSameWay() {
        var field = new SurfField();
        field.put(SEA);
        field.put(SAND);
        var train = new SurfTrain();
        var mesh = new SurfMesher();
        int faces = 0;
        for (double t = START; t < START + 30; t += 0.7) {
            train.set(t, 1.8, 0, 1);
            mesh.build(field, train, 32, 66, -10, 96, 63, (x, z) -> 62.9, (a, b, c, d, e, f) -> false);
            for (int s = 0; s < mesh.slices; s++) {
                int a = mesh.sliceA[s], b = mesh.sliceB[s];
                if (mesh.framePose[a] > 0.8 || mesh.framePose[b] > 0.8) continue;
                int[] points = SurfMesher.SKIN[mesh.sliceDetail[s]];
                for (int k = 1; k < points.length; k++) {
                    int i0 = a * SurfMesher.P + points[k - 1], i1 = b * SurfMesher.P + points[k - 1];
                    int i2 = b * SurfMesher.P + points[k], i3 = a * SurfMesher.P + points[k];
                    double ex = mesh.x[i2] - mesh.x[i0], ez = mesh.z[i2] - mesh.z[i0], fx = mesh.x[i3] - mesh.x[i1], fz = mesh.z[i3] - mesh.z[i1];
                    assertTrue(ez * fx - ex * fz < 1e-3, "a swell seen from above shows its outside");
                    faces++;
                }
            }
        }
        assertTrue(faces > 1000, "faces " + faces);
    }

    @Test void aBuoyIsPulledOutAndPushedInAndStaysAround() {
        var buoy = new SurfMotion.Sample();
        for (double start : new double[] {-40, -34, -28}) {
            double z = start, out = 0, in = 0, last = start;
            for (int i = 0; i < 20 * 84; i++) {
                var train = new SurfTrain();
                train.set(START + i / 20.0, 1.8, 0, 1);
                double v = SurfMotion.sample(SEA, train, 32, z, 1, buoy) ? buoy.flowZ : 0;
                out = Math.min(out, v);
                in = Math.max(in, v);
                z += v / 20;
                last = z;
            }
            System.out.printf("SURF boia a %.0f blocos: puxa ate %.2f, empurra ate %.2f blocos/s, acaba a %.1f%n", -start, -out, in, -last);
            assertTrue(out < 0 && in > 0, "it moves both ways at " + start);
            assertEquals(start, last, 5, "drift from " + start);
        }
        assertTrue(at(START, 1.8, 32, -30).toZ > 0.99);
    }

    @Test void thePullComesBeforeTheWaveAndThePushWithIt() {
        double z = -30, before = 0, with = 0, top = 0;
        for (int i = 0; i < 20 * 84; i++) {
            var here = at(START + i / 20.0, 1.8, 32, z);
            if (here.height > 0.7 * SurfMath.growth(6)) with = Math.max(with, here.flowZ);
            if (here.height < 0.02 && at(START + i / 20.0 + 1.6, 1.8, 32, z).height > 0.5) before = Math.min(before, here.flowZ);
            top = Math.max(top, here.height);
        }
        assertTrue(before < -0.2, "pull " + before);
        assertTrue(with > 0.8, "push " + with);
        assertTrue(top > 1, "crest " + top);
    }

    @Test void nothingIsThrownFasterThanSixBlocksASecondNorJumps() {
        double fastest = 0, jump = 0, breaking = 0;
        String where = "";
        for (double z = -42; z < -0.5; z += 1.3) {
            double last = Double.NaN;
            for (int i = 0; i < 20 * 60; i++) {
                var here = at(START + i / 20.0, 3.6, 32.4, z);
                double v = here.flowZ + here.boreZ;
                assertTrue(here.height >= 0 && here.height < 6 && v == v && here.slopeZ == here.slopeZ);
                fastest = Math.max(fastest, Math.abs(v));
                breaking = Math.max(breaking, here.breaking);
                if (last == last && Math.abs(here.height - last) > jump) {
                    jump = Math.abs(here.height - last);
                    where = String.format("%.1f de %.2f para %.2f, crista %.2f", z, last, here.height, here.crest);
                }
                last = here.height;
            }
        }
        System.out.printf("SURF temporal: agua ate %.2f blocos/s, superficie muda ate %.2f por tick em %s%n", fastest, jump, where);
        assertTrue(fastest < 6, "speed " + fastest);
        assertTrue(jump < 1.2, "jump " + jump);
        assertTrue(breaking > 0.9);
    }

    @Test void theSwashPushesUpTheSandAndThenPullsBack() {
        var train = new SurfTrain();
        var film = new SurfMotion.Film();
        double up = 0, back = 0, deepest = 0;
        int wet = 0, all = 0;
        for (int i = 0; i < 20 * 84; i++) {
            train.set(START + i / 20.0, 1.8, 0, 1);
            all++;
            if (!SurfMotion.film(SAND, train, 32.5, 0, 1.5, 1, film)) continue;
            wet++;
            up = Math.max(up, film.flowZ);
            back = Math.min(back, film.flowZ);
            deepest = Math.max(deepest, film.thickness);
        }
        assertTrue(wet > all / 10 && wet < all * 9 / 10, wet + " of " + all);
        assertTrue(up > 1 && back < -0.5, up + " " + back);
        assertTrue(deepest > 0.05 && deepest <= 0.4, "film " + deepest);
        assertFalse(SurfMotion.film(SAND, train, 32.5, 3, 1.5, 1, film), "in the air");
        train.set(START, 1.8, 0, 1);
        assertFalse(SurfMotion.film(SAND, train, 32.5, 2, 40, 1, film), "far inland");
    }

    @Test void awayFromTheBeachThereIsNothingToAdd() {
        var train = new SurfTrain();
        train.set(START, 1.8, 0, 1);
        assertFalse(SurfMotion.sample(SEA, train, 32, -60, 1, new SurfMotion.Sample()));
    }
}
