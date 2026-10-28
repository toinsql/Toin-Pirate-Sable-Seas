# Sable Seas - Progress

## Current state
Gerstner ocean wave simulation with dynamic 3-ring LOD mesh, peaked crest sharpening, smooth biome water tinting, water enclosure dampening (lakes, bays, straits, and shallow water), multi-ring textured foam, and high-energy storm whitecaps on NeoForge 1.21.1.
Features selective hydrodynamic wave breaking on sharp peaked crests during storms (height >= 2.5x), surge-advected high-opacity foam quads with shader fallback, runtime tuning commands (/sableseas foam storm, /sableseas lake), distance anti-aliased foam, shoreline decay, shallow water dampening (<=10m seabed ground blocks), and full render/physics parity.

## Done
- M0 (M0.1-M0.4) Shoreline light sampling, bottom culling, and dry-land wake/splash/sound suppression: OceanRenderer.java, SableClientWakeHelper.java, SableSubLevelHandler.java, M0_manual_qa.md
- M1 (M1.1-M1.3) Shoreline decay & water culling: OceanEnvironment.java, OceanRenderer.java
- M2 (M2.1-M2.4) Client graphics presets, dynamic ring radii, octave LOD, config GUI & C0 seams: OceanRenderer.java, OceanMeshMath.java, SableSeasConfig.java
- M10 (M10.1-M10.4) Peaked wave crest math, selective octave sharpness, config & QA: WaveProfileMath.java, WaveOctave.java, GerstnerOcean.java, WaveCommands.java, M10_manual_qa.md
- M9 (M9.1-M9.2) Biome water color blending, coarse grid sampling & manual QA: WaterColorBlend.java, WaterColorBlendTest.java, OceanRenderer.java, M9_manual_qa.md
- M12 (M12.1-M12.4) Water enclosure dampening (lakes/bays/straits), raycasting, sync, commands & QA: EnclosureMath.java, WaterEnclosureDetector.java, LakeEnclosureSyncPayload.java, OceanEnvironment.java, WaveCommands.java, M12_manual_qa.md
- M12 refinement: <=150m strait dampening, 10-block water depth & seabed ground whitelist: EnclosureMath.java, WaterEnclosureDetector.java, WaveCommands.java, EnclosureMathTest.java, M12_manual_qa.md
- M3 (M3.1-M3.4) Foam pipeline mapping, analytic crest foam, distant textured foam quads (Rings 1 & 2), and texture anti-aliasing: M3_foam_findings.md, GerstnerOcean.java, FoamAndWakeTest.java, OceanRenderer.java, ocean_foam.fsh
- M11 (M11.1-M11.4) High-energy storm foam whitecaps, selective sharpness gating, surge-advected quads, commands & QA: StormFoamMath.java, StormFoamMathTest.java, OceanRenderer.java, WaveCommands.java, M11_manual_qa.md
- M13 (M13.1-M13.4) Wave-through-wave transparency, back-to-front rendering order, OceanWaterRenderType COLOR_WRITE, grazing Fresnel opacity & color balancing: OceanRenderer.java, OceanWaterRenderType.java, OceanMeshMath.java, OceanMeshMathTest.java, M13_manual_qa.md
- M4 (M4.1-M4.3) Boat tilt holding, airborne tilt persistence, smooth water re-contact, visual tilt stabilization & boat speed boost: BoatTiltMath.java, BoatTiltMathTest.java, BoatWaveMixin.java, WaveBoatAccess.java, BoatRenderMixin.java, BoatRiderRenderMixin.java, M4_manual_qa.md

## Known problems
none

## Next step
M5.1
