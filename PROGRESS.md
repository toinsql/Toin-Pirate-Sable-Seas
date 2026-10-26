# Sable Seas - Progress

## Current state
Gerstner ocean wave simulation and multi-ring LOD rendering mod on NeoForge 1.21.1 with Iris shaders, Sable sublevel physics, and vanilla boat sync support. LOD Ring 0 now uses safe water light sampling and smooth alpha boundary fading at shorelines. Outer rings (Ring 1 and 2) still require shoreline lighting and alpha smoothing updates.

## Done
- M0.1: Added `sampleWaterLight` helper method to avoid pitch-black shoreline vertices (`OceanRenderer.java`).
- M0.2: Shoreline lighting & alpha fade in Ring 0 (`OceanRenderer.java`).

## Known problems
- Shoreline water vertices in Ring 1 and 2 still need to call `sampleWaterLight` and apply alpha smoothing.
- Underside faces of ocean water are rendered even when camera is above water.

## Next step
M0.3
