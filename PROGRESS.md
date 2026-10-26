# Sable Seas - Progress

## Current state
Gerstner ocean wave simulation and multi-ring LOD rendering mod on NeoForge 1.21.1.
Features custom vertex wave displacement, Iris shader support, and Sable sublevel physics.
Includes vanilla boat wave synchronization and shoreline light sampling with bottom face culling.

## Done
- M0.1 Safe light sampling helper: OceanRenderer.java
- M0.2 Shoreline lighting & alpha fade in Ring 0: OceanRenderer.java
- M0.3 Shoreline light sampling in LOD Ring 1 and Ring 2: OceanRenderer.java
- M0.4 Underwater bottom face culling above surface: OceanRenderer.java

## Known problems
- Shoreline water vertices in LOD Rings 1 and 2 still lack alpha smoothing.

## Next step
M2.1
