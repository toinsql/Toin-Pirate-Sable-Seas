package com.toin.calmaria.water;

/** What the mixin adds to Sable's physics pipeline. */
public interface SeaPipeline {
    /** Null when the water still goes through the engine. */
    WaterMirror calmaria$water();
    SectionScan calmaria$scan();
}
