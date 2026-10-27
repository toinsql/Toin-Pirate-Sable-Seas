# Sable Seas - Progress

## Current state
Gerstner ocean wave simulation with dynamic 3-ring LOD mesh (1m, 4m, 16m), continuous geomorphic blending, selective peaked wave crest sharpening, and smooth biome water color blending on NeoForge 1.21.1.
Features coarse 8x8 grid biome water tinting with bilinear vertex interpolation, exact render/physics crest parity, dry-land wake/splash suppression, runtime graphics presets (Low to Ultra), and Iris shader support.
Physics syncs seamlessly with Sable sublevels and vanilla boats, with shoreline wave decay, zero water tears, and continuous color seams against vanilla shoreline water.

## Done
- M0 (M0.1-M0.4) Shoreline light sampling & underwater bottom face culling: OceanRenderer.java
- M0 (M0.1-M0.2) Dry-land ship wake, bow splash cloud, and impact audio suppression: SableClientWakeHelper.java, SableSubLevelHandler.java, M0_manual_qa.md
- M1 (M1.1-M1.3) Shoreline decay & water culling: OceanEnvironment.java, OceanRenderer.java
- M2 (M2.1-M2.4 + Fix) Client graphics presets, dynamic ring radii, octave LOD, config GUI, geomorphic blending & C0 seams: OceanRenderer.java, OceanMeshMath.java, SableSeasConfig.java
- M10 (M10.1-M10.4) Peaked wave crest math, selective octave sharpness, config & QA: WaveProfileMath.java, WaveOctave.java, GerstnerOcean.java, OceanConfig.java, WaveCommands.java, M10_manual_qa.md
- M9 (M9.1-M9.2) Biome water color blending, coarse grid sampling & manual QA: WaterColorBlend.java, WaterColorBlendTest.java, OceanRenderer.java, M9_manual_qa.md
- M12 (M12.1) Water enclosure pure static helper & unit tests: EnclosureMath.java, EnclosureMathTest.java
- M12 (M12.2) Server-side 4-direction land raycasting & enclosure detector: WaterEnclosureDetector.java
- M12 (M12.3) Lake enclosure network sync & bilinear dampening integration: LakeEnclosureSyncPayload.java, SableSeasMod.java, OceanEnvironment.java, LakeEnclosureSyncTest.java

## Known problems
none

## Next step
M12.4
