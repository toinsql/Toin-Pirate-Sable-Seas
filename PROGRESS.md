# Sable Seas - Progress

## Current state
Gerstner ocean waves with peaked crests, water tinting, enclosure dampening, multi-ring foam, storm whitecaps, wave transparency, persistent boat tilt/touchdown hydrodynamics, and deterministic macro ocean currents aligned with wave propagation.
Currents synchronize across clients and gently drift vanilla boats, swimming entities, surface foam, and idle Sable ship sublevels (gated by a 2s external force check), with full physics/render parity on NeoForge 1.21.1.

## Done
- M0 (M0.1-M0.4) Shoreline light sampling, bottom culling & wake suppression: OceanRenderer.java, SableClientWakeHelper.java, SableSubLevelHandler.java, M0_manual_qa.md
- M1 (M1.1-M1.3) Shoreline decay & water culling: OceanEnvironment.java, OceanRenderer.java
- M2 (M2.1-M2.4) Client presets, dynamic rings, octave LOD & GUI: OceanRenderer.java, OceanMeshMath.java, SableSeasConfig.java
- M10 (M10.1-M10.4) Peaked wave crest math, octave sharpness & config: WaveProfileMath.java, WaveOctave.java, GerstnerOcean.java, WaveCommands.java
- M9 (M9.1-M9.2) Biome water color blending & coarse grid sampling: WaterColorBlend.java, WaterColorBlendTest.java, OceanRenderer.java
- M12 (M12.1-M12.4) Water enclosure dampening, sync & strait detection: EnclosureMath.java, WaterEnclosureDetector.java, LakeEnclosureSyncPayload.java, OceanEnvironment.java
- M3 (M3.1-M3.4) Analytic crest foam, distant textured foam quads & anti-aliasing: GerstnerOcean.java, FoamAndWakeTest.java, OceanRenderer.java, ocean_foam.fsh
- M11 (M11.1-M11.4) High-energy storm foam whitecaps & surge advection: StormFoamMath.java, StormFoamMathTest.java, OceanRenderer.java, WaveCommands.java
- M13 (M13.1-M13.4) Wave transparency, back-to-front rendering & Fresnel opacity: OceanRenderer.java, OceanWaterRenderType.java, OceanMeshMath.java
- M4 (M4.1-M4.3) Boat tilt holding, airborne persistence & touchdown blend: BoatTiltMath.java, BoatWaveMixin.java, BoatRenderMixin.java, BoatRiderRenderMixin.java
- M5 (M5.1-M5.6) Deterministic ocean currents, networking sync, boat/entity drift, foam advection & Sable ship idle drift: OceanCurrents.java, CurrentConfigSyncPayload.java, BoatWaveMixin.java, PlayerWaveMixin.java, SableSubLevelHandler.java, FoamField.java
- M14 (M14.1-M14.5) Refined ambient ocean whitecaps with concentrated core & satellite flecks, zero-allocation buffers, configs & QA notes: OceanFoamRenderType.java, OceanFoamMath.java, OceanRenderer.java, SableSeasConfig.java, WaveCommands.java, M14_manual_qa.md
- M16 (M16.1-M16.2) Wave undertow & crest surge hydrodynamics for swimming players and boats, config toggles & QA checklist: WaveSurgeMath.java, WaveSurgeMathTest.java, PlayerWaveMixin.java, BoatWaveMixin.java, SableSeasConfig.java, M16_manual_qa.md

## Known problems
none

## Next step
M6.0
