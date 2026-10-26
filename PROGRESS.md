# Sable Seas - Progress

## Current state
Gerstner ocean wave simulation and multi-ring LOD mesh rendering mod on NeoForge 1.21.1.
Features custom vertex displacement, Iris shader support, and Sable physics sublevel integration.
Includes vanilla boat wave synchronization, seamless shoreline culling, and contact-based calm falloff right at coasts with zero double water layer.

## Done
- M0.1 Safe light sampling helper: OceanRenderer.java
- M0.2 Shoreline lighting & alpha fade in Ring 0: OceanRenderer.java
- M0.3 Shoreline light sampling in LOD Ring 1 and Ring 2: OceanRenderer.java
- M0.4 Underwater bottom face culling above surface: OceanRenderer.java
- M1.1 Shore factor helper and tests: OceanEnvironment.java, ShoreFactorTest.java
- M1.2 Chunk factor contact column rule & chamfer distance transform: OceanEnvironment.java
- M1.3 Shoreline seamless culling & open ocean wave consistency: OceanRenderer.java, OceanEnvironment.java
- Sodium LevelSlice thread-safe biome & chunk loading resolution: OceanEnvironment.java
- Continuous shoreline wave attenuation without abrupt cutoff: OceanRenderer.java, OceanEnvironment.java

## Known problems
none

## Next step
M1.4
