package com.toin.piratesableseas.flood;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FloodBuoyancyMathTest {
    @Test void floodedHullWithOpenBottomLosesReserveUntilPatched() {
        double load=FloodBuoyancyMath.waterLoad(280,1000);
        assertEquals(1,FloodBuoyancyMath.hydrostatics(280,367,1000,load,2).retainedLift());
        assertTrue(FloodBuoyancyMath.hydrostatics(280,367,1000,load,77).retainedLift()<.2);
        assertEquals(1,FloodBuoyancyMath.hydrostatics(40,367,1000,.2,77).retainedLift());
        assertEquals(FloodBuoyancyMath.DRY,FloodBuoyancyMath.hydrostatics(280,367,0,0,77));
    }

    @Test void moreWaterRequiresMoreDraftBeforeTheReserveRunsOut() {
        double previousDraft = 1;
        for (int volume = 10; volume <= 80; volume += 10) {
            double load = FloodBuoyancyMath.waterLoad(volume, 1000);
            var hydrostatics = FloodBuoyancyMath.hydrostatics(volume, 100, 1000, load);
            double draft = 1 + load / 1.5;
            assertTrue(draft > previousDraft);
            assertEquals(load, FloodBuoyancyMath.restoringSupport(draft, hydrostatics.reserve()), 1e-9);
            assertEquals(1, hydrostatics.retainedLift());
            previousDraft = draft;
        }
    }

    @Test void saturatedLargeCompartmentExceedsItsReserveButSmallOneCanFloat() {
        for (int capacity : new int[]{35, 86, 108}) {
            double load = FloodBuoyancyMath.waterLoad(capacity, 1000);
            var hydrostatics = FloodBuoyancyMath.hydrostatics(capacity, capacity, 1000, load);
            double maximumSupport = (1 + FloodBuoyancyMath.restoringSupport(8, hydrostatics.reserve())) * hydrostatics.retainedLift();
            assertEquals(capacity > 35, 1 + load > maximumSupport);
            assertEquals(capacity > 35 ? 0.1 : 1, hydrostatics.retainedLift(), 1e-9);
        }
        assertEquals(0.5, FloodBuoyancyMath.waterLoad(100, 1000));
        double largeLoad = FloodBuoyancyMath.waterLoad(65536, 1000);
        assertTrue(largeLoad > FloodBuoyancyMath.waterLoad(32768, 1000));
        assertTrue(largeLoad < 1.25);
    }

    @Test void removingWaterRecoversReserveAndZeroWeightPreservesDryPhysics() {
        var full = FloodBuoyancyMath.hydrostatics(100, 100, 1000, 0.5);
        var partlyDrained = FloodBuoyancyMath.hydrostatics(90, 100, 1000, 0.45);
        assertTrue(partlyDrained.reserve() > full.reserve());
        assertTrue(partlyDrained.retainedLift() > full.retainedLift());
        assertEquals(FloodBuoyancyMath.DRY, FloodBuoyancyMath.hydrostatics(100, 100, 0, 0));
        assertEquals(0, FloodBuoyancyMath.waterLoad(100, 0));
        for (double immersion : new double[]{0, 0.5, 1, 1.5, 2.5, 5}) {
            double oldSupport = Math.clamp(immersion - 1, 0, 1.5) * 1.5;
            assertEquals(oldSupport, FloodBuoyancyMath.restoringSupport(immersion, FloodBuoyancyMath.DRY.reserve()));
        }
    }

    @Test void sinkingForceTapersWithSpeedAndOnlyActsWhenOverloaded() {
        var full = FloodBuoyancyMath.hydrostatics(86, 86, 1000, 0.43);
        var small = FloodBuoyancyMath.hydrostatics(35, 35, 1000, 0.175);
        assertEquals(0, FloodBuoyancyMath.sinkingAcceleration(1, small));
        assertEquals(0, FloodBuoyancyMath.sinkingAcceleration(1, FloodBuoyancyMath.DRY));
        assertEquals(22, FloodBuoyancyMath.sinkingAcceleration(1, full), 1e-9);
        assertTrue(FloodBuoyancyMath.sinkingAcceleration(-1, full) < FloodBuoyancyMath.sinkingAcceleration(0, full));
        assertEquals(0, FloodBuoyancyMath.sinkingAcceleration(-2.5, full), 1e-9);
    }
}
