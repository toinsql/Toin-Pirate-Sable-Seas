package com.toin.piratesableseas.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HullLeakMathTest {
    @Test void nozzleDropsHaveIrregularReleasesWithoutChangingCourseBetweenFrames() {
        var releases = new java.util.TreeSet<Double>();
        boolean left = false, right = false;
        for (double tick = 100; tick < 170; tick += 0.25) {
            var drop = HullLeakMath.nozzleDrop(324987654321L, 0, tick);
            if (drop == null) continue;
            releases.add(Math.round((tick - drop.age() * 20) * 1e6) / 1e6);
            left |= drop.sideways() < 0;
            right |= drop.sideways() > 0;
            if (drop.age() + 0.001 < drop.life()) {
                var next = HullLeakMath.nozzleDrop(324987654321L, 0, tick + 0.02);
                assertNotNull(next);
                assertEquals(drop.sideways(), next.sideways());
                assertEquals(drop.inward(), next.inward());
                assertEquals(drop.age() + 0.001, next.age(), 1e-9);
            }
        }
        assertTrue(left && right);
        assertTrue(releases.size() >= 4);
        double[] gaps = releases.stream().mapToDouble(Double::doubleValue).toArray();
        assertNotEquals(gaps[1] - gaps[0], gaps[2] - gaps[1], 1e-5);
    }

    @Test void detectsThePoolBeforeTheFloorAndDoesNotSplashPastAnObstacle() {
        double floor = Math.sqrt(2 * 0.9 / 11);
        double water = HullLeakMath.waterContact(floor, time -> 0.9 + HullLeakMath.height(time) <= 0.55);
        assertEquals(Math.sqrt(2 * (0.9 - 0.55) / 11), water, 0.0002);
        assertTrue(water < floor);
        assertEquals(Double.POSITIVE_INFINITY, HullLeakMath.waterContact(water * 0.5,
                time -> 0.9 + HullLeakMath.height(time) <= 0.55));
    }

    @Test void submergedMouthHasNoAirborneImpact() {
        assertEquals(0, HullLeakMath.waterContact(0.55, time -> 0.5 + HullLeakMath.height(time) <= 0.5));
        assertEquals(Double.POSITIVE_INFINITY, HullLeakMath.waterContact(0.15, time -> false));
    }

    @Test void pressureStaysContinuousBetweenSixTickSamplesAndAcrossADelayedSample() {
        var pressure = new HullLeakMath.Pressure(0, 0, 1);
        double now = 6;
        for (int sample = 0; sample < 100; sample++) {
            double before = pressure.at(now);
            pressure = pressure.refresh(now, sample % 3 == 0 ? 0.12 : 1.5);
            assertEquals(before, pressure.at(now), 1e-9);
            double interval = sample == 2 ? 13 : 6;
            for (double elapsed = 0; elapsed < interval; elapsed += 0.1) {
                assertTrue(pressure.at(now + elapsed) > 0, "The jet must not restart between messages");
            }
            now += interval;
        }
    }

    @Test void stoppedPressureFadesInsteadOfLeavingAStaleJet() {
        var pressure = new HullLeakMath.Pressure(5, 1, 1);
        assertEquals(1, pressure.at(17), 1e-9);
        assertEquals(0.5, pressure.at(20), 1e-9);
        assertEquals(0, pressure.at(23), 1e-9);
        assertTrue(pressure.expired(23));
    }
}
