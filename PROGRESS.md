# Sable Seas - Progress

## Current state
Gerstner ocean wave simulation with dynamic 3-ring LOD mesh (1m, 4m, 16m), continuous geomorphic blending, selective peaked wave crest sharpening, and dry-land wake/splash suppression on NeoForge 1.21.1.
Supports runtime graphics presets (Low to Ultra), octave LOD distance scaling, seamless C0 border closure across all 4 boundaries, /sableseas wave sharpness control, Iris shaders, and in-game config GUI.
Physics syncs seamlessly with Sable sublevels and vanilla boats, with shoreline wave decay, exact render/physics crest parity, zero water tears, and full wake/splash suppression on dry terrain.

## Done
- M0 (M0.1-M0.4) Shoreline light sampling & underwater bottom face culling: OceanRenderer.java
- M0 (M0.1-M0.2) Dry-land ship wake, bow splash cloud, and impact audio suppression: SableClientWakeHelper.java, SableSubLevelHandler.java, M0_manual_qa.md
- M1 (M1.1-M1.3) Shoreline decay & water culling: OceanEnvironment.java, OceanRenderer.java
- M2 (M2.1-M2.4 + Fix) Client graphics presets, dynamic ring radii, octave LOD, config GUI, geomorphic blending & C0 seams: OceanRenderer.java, OceanMeshMath.java, SableSeasConfig.java
- M10 (M10.1-M10.4) Peaked wave crest math, selective octave sharpness, config & QA: WaveProfileMath.java, WaveOctave.java, GerstnerOcean.java, OceanConfig.java, WaveCommands.java, M10_manual_qa.md
- M9 (M9.1-M9.2) Biome water color blending, coarse grid sampling & manual QA: WaterColorBlend.java, WaterColorBlendTest.java, OceanRenderer.java, M9_manual_qa.md

## Known problems
none

## Next step
M3 (or M11)
