package com.toin.piratesableseas.ocean;

import java.util.TreeMap;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CoastalWaveMathTest {

    private static CoastalWaveMath.GridQuery straightShore(int type) {
        return (x, z, tick) -> CoastalWaveMath.readyNode(CoastalWaveMath.pack(x + 0.5, type, 1.0), 1.0f);
    }

    private static double[] sample(CoastalWaveMath.GridQuery grid, double x, double z, double tick) {
        double[] out = new double[CoastalWaveMath.SAMPLE_SIZE];
        CoastalWaveMath.sample(grid, x, z, tick, 1.0, 1.0, out);
        return out;
    }

    @Test
    void missingLowShoreLeavesRenderScratchUntouched() {
        double[] out = new double[CoastalWaveMath.SAMPLE_SIZE];
        out[13] = CoastalWaveMath.LOW_SHORE;
        assertFalse(CoastalWaveField.sampleLowShore(null, 10, -30, 12, out));
        assertEquals(CoastalWaveMath.LOW_SHORE, out[13]);
        CoastalWaveField.sampleShore(null, 10, -30, 12, out);
        assertArrayEquals(new double[CoastalWaveMath.SAMPLE_SIZE], out);
    }

    @Test
    void lowShoreIsConfinedToTwentyThroughFiftyWithAnInwardBirthBlend() {
        for (double d : new double[]{0.0, 19.99, 20.0, 50.0, 50.01, 100.0}) {
            assertEquals(0.0, CoastalWaveMath.envelope(d, 0.0), 0.0);
        }
        double previous = 1.0;
        for (double d = 48.0; d >= 20.0; d -= 0.125) {
            double size = CoastalWaveMath.envelope(d, 0.0);
            assertTrue(size <= previous + 1e-12, "Waves must shrink on the way to shore");
            previous = size;
        }
        assertTrue(CoastalWaveMath.envelope(49.0, 0.0) > 0.0);
        assertTrue(CoastalWaveMath.envelope(48.0, 0.0) > 0.98);
    }

    @Test
    void highWallHasTwentyFiveBlockBirthAndNoLowShoreFade() {
        assertEquals(0.0, CoastalWaveMath.envelope(25.0, 1.0));
        assertEquals(0.0, CoastalWaveMath.envelope(25.01, 1.0));
        assertTrue(CoastalWaveMath.envelope(24.0, 1.0) > 0.0);
        for (double d = 0.0; d <= 23.0; d += 0.125) {
            assertEquals(1.0, CoastalWaveMath.envelope(d, 1.0), 1e-12);
        }
    }

    @Test
    void formationAndDisappearanceAreContinuousWithZeroBoundarySlope() {
        double eps = 1e-4;
        for (double high : new double[]{0.0, 1.0}) {
            for (double boundary : new double[]{20.0, 23.0, 25.0, 48.0, 50.0}) {
                double center = CoastalWaveMath.envelope(boundary, high);
                double left = CoastalWaveMath.envelope(boundary - eps, high);
                double right = CoastalWaveMath.envelope(boundary + eps, high);
                assertTrue(Math.abs(left - right) < 1e-4);
                if ((high == 0.0 && (boundary == 20.0 || boundary == 50.0))
                        || (high == 1.0 && (boundary == 23.0 || boundary == 25.0))) {
                    assertEquals(0.0, (right - center) / eps, 1e-3);
                    assertEquals(0.0, (center - left) / eps, 1e-3);
                }
            }
        }
    }

    @Test
    void fourContiguousBlocksAboveSeaMakeAWallWithoutMaterialInputs() {
        for (int mask : new int[]{0, 1, 3, 7}) {
            assertEquals(CoastalWaveMath.LOW_SHORE, CoastalWaveMath.classify(true, true, true, mask));
        }
        assertEquals(CoastalWaveMath.HIGH_WALL, CoastalWaveMath.classify(true, true, true, 15));
        for (int mask : new int[]{2, 4, 5, 8, 10, 12, 14}) {
            assertEquals(CoastalWaveMath.UNKNOWN, CoastalWaveMath.classify(true, true, true, mask));
        }
        assertEquals(CoastalWaveMath.UNKNOWN, CoastalWaveMath.classify(false, true, true, 15));
        assertEquals(CoastalWaveMath.NONE, CoastalWaveMath.classify(true, false, true, 15));
        assertEquals(CoastalWaveMath.NONE, CoastalWaveMath.classify(true, true, false, 15));
    }

    @Test
    void connectedGroundUsesCardinalNineColumnThreshold() {
        assertFalse(EnclosureMath.hasConnectedCluster((x, z) -> x >= 0 && x < 8 && z == 0, 0, 0, 9));
        assertTrue(EnclosureMath.hasConnectedCluster((x, z) -> x >= 0 && x < 9 && z == 0, 0, 0, 9));
        assertFalse(EnclosureMath.hasConnectedCluster((x, z) -> x == z, 0, 0, 9));
    }

    @Test
    void floatingPlatformDoesNotBecomeGroundMerelyBecauseItHasTwoSolidLayers() {
        assertFalse(CoastalWaveMath.isSupported(2, 10));
        assertFalse(CoastalWaveMath.isSupported(8, 0));
        assertTrue(CoastalWaveMath.isSupported(10, 10));
        assertTrue(CoastalWaveMath.isSupported(32, 32));
    }

    @Test
    void distancesAreHorizontalToTheWaterFacingColumnNotItsCenter() {
        assertEquals(20.0, CoastalWaveMath.distanceToColumn(21.0, 0.5, 0, 0));
        assertEquals(50.0, CoastalWaveMath.distanceToColumn(51.0, 0.5, 0, 0));
        assertEquals(Math.sqrt(8.0), CoastalWaveMath.distanceToColumn(-2.0, -2.0, 0, 0));
        assertEquals(0.0, CoastalWaveMath.distanceToColumn(0.5, 0.5, 0, 0));
    }

    @Test
    void nearestShorePreservesRowOrderAndAmbiguityAtEqualDistances() {
        var shores = new CoastalShoreCandidates();
        int x = -1024;
        int z = 2048;
        for (int addedRows : new int[]{0, 16}) {
            shores.clear();
            for (int row = 0; row < addedRows; row++) {
                for (int col = 7; col <= 10; col++) {
                    shores.add(x + col, z - 45 + row, CoastalWaveMath.LOW_SHORE);
                }
            }
            shores.add(x + 1, z - 2, CoastalWaveMath.HIGH_WALL);
            shores.add(x - 2, z + 1, CoastalWaveMath.LOW_SHORE);

            assertTrue(shores.find(x, z));
            assertTrue(shores.ambiguous());
            assertEquals(x + 1, shores.x());
            assertEquals(z - 2, shores.z());
            assertEquals(CoastalWaveMath.HIGH_WALL, shores.type());
        }

        shores.clear();
        shores.add(x + 53, z, CoastalWaveMath.LOW_SHORE);
        assertFalse(shores.find(x, z));
        assertTrue(shores.find(x + 1, z));
        assertFalse(shores.ambiguous());
    }

    @Test
    void squaredColumnDistancesPreserveSearchOrderTiesAndRadius() {
        int radius = CoastalWaveMath.SEARCH_RADIUS;
        int maxOffset = radius + 15;
        int x = -14_300;
        int z = 21_470;
        var ordered = new TreeMap<Integer, Double>();
        ordered.put(4 * radius * radius, (double) radius);
        for (int dx = -maxOffset; dx <= maxOffset; dx++) {
            for (int dz = -maxOffset; dz <= maxOffset; dz++) {
                int landX = x + dx;
                int landZ = z + dz;
                double distance = CoastalWaveMath.distanceToColumn(x + 0.5, z + 0.5, landX, landZ);
                int squared = CoastalWaveMath.squaredHalfBlockDistance(x, z, landX, landZ);
                assertEquals(4 * distance * distance, squared, 1e-10);
                Double tied = ordered.putIfAbsent(squared, distance);
                if (tied != null) assertEquals(tied, distance, 1e-6);
            }
        }
        double previous = -1.0;
        for (double distance : ordered.values()) {
            assertTrue(distance - previous > 1e-6);
            previous = distance;
        }
    }

    @Test
    void corridorRejectsInterveningObstaclesAndDiagonalCornerLeaks() {
        assertTrue(CoastalWaveMath.clearWaterPath((x, z) -> x < 5, 0, 0, 5, 0));
        assertFalse(CoastalWaveMath.clearWaterPath((x, z) -> x < 5 && x != 2, 0, 0, 5, 0));
        assertFalse(CoastalWaveMath.clearWaterPath((x, z) -> !(x == 1 && z == 0), 0, 0, 3, 3));
        assertFalse(CoastalWaveMath.clearWaterPath((x, z) -> x < 2, 0, 0, 5, 0));
    }

    @Test
    void phaseAndTravelDirectionMoveTowardsLandOnBothAxes() {
        var wall = straightShore(CoastalWaveMath.HIGH_WALL);
        assertEquals(-1.0, sample(wall, 16.0, 3.0, 0.0)[5], 1e-12);
        assertEquals(0.0, sample(wall, 16.0, 3.0, 0.0)[6], 1e-12);
        assertEquals(1.0, sample(wall, 16.0, 3.0, 0.0)[0], 1e-12);
        assertEquals(1.0, sample(wall, 14.0, 3.0, 15.0)[0], 1e-12);
        assertTrue(sample(wall, 18.0, 3.0, 15.0)[0] < 0.6);
        CoastalWaveMath.GridQuery south = (x, z, tick) -> CoastalWaveMath.readyNode(
                CoastalWaveMath.pack(20.0 - z - 0.5, CoastalWaveMath.HIGH_WALL, 1.0), 1.0f);
        assertEquals(0.0, sample(south, 3.0, 10.0, 0.0)[5], 1e-12);
        assertEquals(1.0, sample(south, 3.0, 10.0, 0.0)[6], 1e-12);
    }

    @Test
    void normalsAndVerticalVelocityDifferentiateTheSharedHeight() {
        var shore = straightShore(CoastalWaveMath.LOW_SHORE);
        double x = 34.25;
        double z = 5.2;
        double tick = 31.0;
        double eps = 1e-4;
        double[] value = sample(shore, x, z, tick);
        assertEquals((sample(shore, x + eps, z, tick)[0] - sample(shore, x - eps, z, tick)[0]) / (2.0 * eps), value[1], 1e-8);
        assertEquals((sample(shore, x, z + eps, tick)[0] - sample(shore, x, z - eps, tick)[0]) / (2.0 * eps), value[2], 1e-8);
        assertEquals((sample(shore, x, z, tick + eps * 20)[0] - sample(shore, x, z, tick - eps * 20)[0]) / (2.0 * eps), value[3], 1e-8);
    }

    @Test
    void heightIsContinuousAcrossChunkAndClassificationBoundaries() {
        CoastalWaveMath.GridQuery mixed = (x, z, tick) -> CoastalWaveMath.readyNode(CoastalWaveMath.pack(
                22.0 + z * 0.25, x < 16 ? CoastalWaveMath.LOW_SHORE : CoastalWaveMath.HIGH_WALL, 1.0), 1.0f);
        for (double boundary : new double[]{15.5, 16.0, 16.5}) {
            assertEquals(sample(mixed, boundary - 1e-7, 1.0, 20.0)[0],
                    sample(mixed, boundary + 1e-7, 1.0, 20.0)[0], 1e-6);
        }
        double[] value = sample(mixed, 16.0, 1.0, 20.0);
        assertEquals((sample(mixed, 16.0 + 1e-4, 1.0, 20.0)[0] - sample(mixed, 16.0 - 1e-4, 1.0, 20.0)[0]) / 2e-4, value[1], 1e-8);
    }

    @Test
    void changingTheNearestShoreDoesNotResetWavePhase() {
        CoastalWaveMath.GridQuery channel = (x, z, tick) -> CoastalWaveMath.readyNode(CoastalWaveMath.pack(
                Math.min(x + 0.5, 40.0 - x - 0.5), CoastalWaveMath.HIGH_WALL, 1.0), 1.0f);
        assertEquals(-1.0, sample(channel, 18.0, 2.0, 11.0)[5], 1e-12);
        assertEquals(1.0, sample(channel, 22.0, 2.0, 11.0)[5], 1e-12);
        assertEquals(sample(channel, 20.0 - 1e-6, 2.0, 11.0)[0],
                sample(channel, 20.0 + 1e-6, 2.0, 11.0)[0], 1e-6);
    }

    @Test
    void lookupOnlySamplingUsesFourCachedCornersAndReusesItsOutput() {
        int[] lookups = new int[1];
        CoastalWaveMath.GridQuery grid = (x, z, tick) -> {
            lookups[0]++;
            return CoastalWaveMath.readyNode(CoastalWaveMath.pack(x + 0.5, CoastalWaveMath.LOW_SHORE, 1.0), 1.0f);
        };
        double[] out = new double[CoastalWaveMath.SAMPLE_SIZE];
        for (int i = 0; i < 100; i++) {
            CoastalWaveMath.sample(grid, 30.2, 4.9, i, 1.0, 1.0, out);
            assertTrue(Double.isFinite(out[0]));
        }
        assertEquals(400, lookups[0]);
    }

    @Test
    void shoreGeometryRetainsFoamInputsWithoutReadingWaveDerivatives() {
        int[] derivativeLookups = new int[1];
        CoastalWaveMath.GridQuery grid = new CoastalWaveMath.GridQuery() {
            @Override
            public long node(int x, int z, double tick) {
                int type = x < 16 ? CoastalWaveMath.LOW_SHORE : CoastalWaveMath.HIGH_WALL;
                return CoastalWaveMath.readyNode(CoastalWaveMath.pack(26.0 + z * 0.5, type, 0.8),
                        (float) CoastalWaveMath.smooth(0, 8, tick));
            }

            @Override
            public double readinessDerivative(int x, int z, double tick) {
                derivativeLookups[0]++;
                return 20.0 * CoastalWaveMath.slope(0, 8, tick);
            }
        };
        double[] shore = new double[CoastalWaveMath.SAMPLE_SIZE];
        for (double tick : new double[]{0.0, 3.4, 8.0, 17.1}) {
            double[] wave = sample(grid, 16.15, -2.9, tick);
            int before = derivativeLookups[0];
            CoastalWaveMath.sampleShore(grid, 16.15, -2.9, tick, shore);
            for (int slot : new int[]{5, 6, 10, 11, 12}) {
                assertEquals(wave[slot], shore[slot]);
            }
            assertEquals(before, derivativeLookups[0]);
            assertEquals(0.0, shore[4]);
        }
        assertEquals(16, derivativeLookups[0]);
    }

    @Test
    void unknownAndUnreadySamplesAreNeutralAndEnclosureRemainsMultiplicative() {
        for (int type : new int[]{CoastalWaveMath.UNKNOWN, CoastalWaveMath.NONE}) {
            var unknown = (CoastalWaveMath.GridQuery) (x, z, tick) -> CoastalWaveMath.readyNode(CoastalWaveMath.pack(10.0, type, 1.0), 1.0f);
            assertEquals(0.0, sample(unknown, 10.0, 5.0, 0.0)[0]);
        }
        var missing = (CoastalWaveMath.GridQuery) (x, z, tick) -> CoastalWaveMath.readyNode(CoastalWaveMath.pack(10.0, CoastalWaveMath.HIGH_WALL, 1.0), 0.0f);
        assertEquals(0.0, sample(missing, 10.0, 5.0, 0.0)[0]);
        var lake = (CoastalWaveMath.GridQuery) (x, z, tick) -> CoastalWaveMath.readyNode(CoastalWaveMath.pack(x + 0.5, CoastalWaveMath.HIGH_WALL, 0.2), 1.0f);
        assertEquals(sample(straightShore(CoastalWaveMath.HIGH_WALL), 10.0, 5.0, 0.0)[0] * 0.2,
                sample(lake, 10.0, 5.0, 0.0)[0], 1e-12);
    }

    @Test
    void activationVelocityIncludesTheReadinessRamp() {
        CoastalWaveMath.GridQuery ramp = new CoastalWaveMath.GridQuery() {
            public long node(int x, int z, double tick) {
                return CoastalWaveMath.readyNode(CoastalWaveMath.pack(x + 0.5, CoastalWaveMath.HIGH_WALL, 1.0),
                        (float) CoastalWaveMath.smooth(0, 8, tick));
            }
            public double readinessDerivative(int x, int z, double tick) {
                return 20.0 * CoastalWaveMath.slope(0, 8, tick);
            }
        };
        double delta = 0.01;
        assertEquals((sample(ramp, 10.0, 4.0, 4.0 + delta)[0] - sample(ramp, 10.0, 4.0, 4.0 - delta)[0]) / (2.0 * delta / 20.0),
                sample(ramp, 10.0, 4.0, 4.0)[3], 1e-4);
    }
}
