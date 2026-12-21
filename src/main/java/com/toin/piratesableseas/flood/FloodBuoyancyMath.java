package com.toin.piratesableseas.flood;

/** Flood load and hydrostatic reserve, expressed relative to dry hull weight. */
public final class FloodBuoyancyMath {
    private static final double DRY_RESERVE = 2.25;
    private static final double FLOODED_RESERVE = 0.20;
    private static final double MAX_WATER_LOAD = 1.25;
    public static final Hydrostatics DRY = new Hydrostatics(DRY_RESERVE, 1);

    public record Hydrostatics(double reserve, double retainedLift) {}

    private FloodBuoyancyMath() {}

    public static double waterLoad(double volume, double massScale) {
        // At the default scale, 100 cell-volumes add half the dry hull's weight.
        double load = volume * massScale / 200000.0;
        if (load <= 0.5) return load;
        // Approach the safety limit smoothly so another bucket always adds load.
        double headroom = MAX_WATER_LOAD - 0.5;
        return MAX_WATER_LOAD - headroom / (1 + (load - 0.5) / headroom);
    }

    public static Hydrostatics hydrostatics(double volume, int capacity, double massScale, double waterLoad) {
        return hydrostatics(volume,capacity,massScale,waterLoad,0);
    }

    static Hydrostatics hydrostatics(double volume, int capacity, double massScale, double waterLoad,int submergedFaces) {
        if (capacity <= 0 || massScale <= 0 || volume <= 0) return DRY;
        // Free communication with the sea reduces reserve once a large breach is under water.
        // Keep isolated leaks repairable and let plugging the breach restore the normal curve.
        double breach=Math.clamp((submergedFaces-4.)/Math.max(8,capacity*.15),0,1);
        double t = Math.clamp((volume / capacity - 0.65 + .25*breach) / 0.35, 0, 1);
        double loss = t * t * (3 - 2 * t) * Math.min(1, massScale / 1000);
        double reserve = DRY_RESERVE + (FLOODED_RESERVE - DRY_RESERVE) * loss;
        // Once saturated compartments lose reserve, trapped air also stops
        // supporting the hull. Retain some lift for the structure and keep drag.
        double overload = Math.clamp((waterLoad - reserve) / 0.20, 0, 1);
        return new Hydrostatics(reserve, 1 - 0.9 * overload * overload * (3 - 2 * overload));
    }

    public static double restoringSupport(double immersionInDrafts, double reserve) {
        return Math.clamp((immersionInDrafts - 1) * 1.5, 0, reserve);
    }

    public static double sinkingAcceleration(double verticalSpeed, Hydrostatics hydrostatics) {
        double severity = (1 - hydrostatics.retainedLift()) / 0.9;
        double descentSpeed = 2.5 * severity;
        // Offset the support from Sable's native water physics with a bounded
        // force that tapers as the hull picks up downward speed.
        return Math.clamp(12 * (verticalSpeed + descentSpeed), 0, 22) * severity;
    }
}
