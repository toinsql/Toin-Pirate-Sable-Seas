# Sable Seas - Progress

## Current state
Gerstner ocean wave rendering and simulation mod on NeoForge 1.21.1 with Sable and Aeronautics compatibility. Added `sampleWaterLight` helper in `OceanRenderer` to prevent pitch-black water vertices at shorelines and avoid nocturnal torch glow. Shoreline light sampling and alpha blending in render rings remain to be fully wired up.

## Done
- M0.1: Added `sampleWaterLight` helper method to avoid pitch-black shoreline vertices (`OceanRenderer.java`).

## Known problems
- Shoreline water vertices in Ring 0, 1, and 2 still need to call `sampleWaterLight` and apply alpha smoothing.
- Underside faces of ocean water are rendered even when camera is above water.

## Next step
M0.2
