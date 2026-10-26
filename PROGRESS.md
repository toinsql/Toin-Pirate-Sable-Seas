# Sable Seas - Progress

## Current state
Gerstner ocean wave simulation and multi-ring LOD rendering mod on NeoForge 1.21.1 with Iris shaders, Sable sublevel physics, and vanilla boat sync support. LOD Rings 0, 1, and 2 now use safe water light sampling at shorelines. Shoreline alpha smoothing for outer rings remains to be finalized.

## Done
- M0.1: Added `sampleWaterLight` helper method to avoid pitch-black shoreline vertices (`OceanRenderer.java`).
- M0.2: Shoreline lighting & alpha fade in Ring 0 (`OceanRenderer.java`).
- M0.3: Shoreline light sampling in LOD Ring 1 and Ring 2 (`OceanRenderer.java`).
- M0.4: Prevent underwater bottom faces from rendering above water in Ring 0 (`OceanRenderer.java`).

## Known problems
- Shoreline water vertices in Ring 1 and 2 still need alpha smoothing updates.

## Next step
M0.5
