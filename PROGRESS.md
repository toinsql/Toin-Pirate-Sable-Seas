# Sable Seas - Progress

## Current state
Gerstner ocean wave simulation with dynamic 3-ring LOD mesh rendering (1m, 4m, 16m) and continuous geomorphic blending on NeoForge 1.21.1.
Supports runtime graphics quality presets (Low to Ultra), octave LOD distance scaling, seamless C0 border closure across all 4 boundaries, Iris shaders, and in-game config GUI.
Physics syncs seamlessly with Sable sublevels and vanilla boats, with shoreline wave decay and zero water tears.

## Done
- M0 (M0.1-M0.4) Shoreline light sampling & underwater bottom face culling: OceanRenderer.java
- M1 (M1.1-M1.3) Shoreline decay & water culling: OceanEnvironment.java, OceanRenderer.java
- M2 (M2.1-M2.4) Client graphics presets, dynamic ring radii, octave LOD & config GUI: GraphicsPreset.java, SableSeasConfig.java, OceanRenderer.java, GerstnerOcean.java, SableSeasClient.java
- M2-Fix Continuous LOD geomorphic face blending & C0 border seam closure across all boundaries: OceanMeshMath.java, OceanRenderer.java, OceanMeshMathTest.java

## Known problems
none

## Next step
M10.1
