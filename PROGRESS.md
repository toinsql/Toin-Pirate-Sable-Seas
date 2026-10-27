# Sable Seas - Progress

## Current state
Gerstner ocean wave simulation with dynamic 3-ring LOD mesh rendering (1m, 4m, 16m) on NeoForge 1.21.1.
Supports runtime graphics quality presets (Low to Ultra), octave LOD distance scaling, Iris shaders, and in-game config GUI.
Physics syncs seamlessly with Sable sublevels and vanilla boats, with shoreline wave decay and zero water tears.

## Done
- M0 (M0.1-M0.4) Shoreline light sampling & underwater bottom face culling: OceanRenderer.java
- M1 (M1.1-M1.3) Shoreline decay & water culling: OceanEnvironment.java, OceanRenderer.java
- M2.1 Graphics quality presets & client configuration: GraphicsPreset.java, SableSeasConfig.java, GraphicsPresetTest.java
- M2.2 Runtime-configurable Ring 0 radius: OceanRenderer.java
- M2.3 Runtime-configurable Ring 1 & Ring 2 distance with octave LOD: OceanRenderer.java, GerstnerOcean.java, GerstnerOceanTest.java
- M2.4 In-game config screen & /sableseas quality command: SableSeasClient.java, SableSeasMod.java, WaveCommands.java, en_us.json

## Known problems
none

## Next step
M10.1
