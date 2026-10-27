# Sable Seas - Progress

## Current state
Gerstner ocean wave simulation with 3-ring LOD mesh rendering (1m, 4m, 16m) on NeoForge 1.21.1.
Supports Iris shaders (custom G-buffer material IDs), Sable physics sublevels, and vanilla boat wave sync.
Features smooth coastal wave attenuation decaying gradually to resting sea level with seamless block culling.
Open ocean renders purely dynamic waves with zero double water layer or shoreline mesh tears.

## Done
- M0.1 Safe light sampling helper: OceanRenderer.java
- M0.2 Shoreline lighting & alpha fade in Ring 0: OceanRenderer.java
- M0.3 Shoreline light sampling in LOD Ring 1 and Ring 2: OceanRenderer.java
- M0.4 Underwater bottom face culling above surface: OceanRenderer.java
- M1.1 Shore factor helper and tests: OceanEnvironment.java, ShoreFactorTest.java
- M1.2 Chunk factor contact column rule & chamfer distance transform: OceanEnvironment.java
- M1.3 Smooth shoreline wave decay & seamless water culling: OceanRenderer.java, OceanEnvironment.java
- M2.1 Graphics quality presets & client configuration: GraphicsPreset.java, SableSeasConfig.java, SableSeasMod.java, GraphicsPresetTest.java
- M2.2 Runtime-configurable Ring 0 radius: OceanRenderer.java
- M2.3 Runtime-configurable Ring 1 & Ring 2 distance with octave LOD: OceanRenderer.java, GerstnerOcean.java, GerstnerOceanTest.java
- M2.4 In-game configuration screen & live client command: SableSeasClient.java, SableSeasMod.java, WaveCommands.java, en_us.json

## Known problems
none

## Next step
M3.1
