# Sable Seas - Progress

## Current state
Gerstner ocean waves with peaked crests, water tinting, enclosure dampening, multi-ring foam, storm and ambient whitecaps, wave transparency, persistent boat tilt/touchdown hydrodynamics, and deterministic macro ocean currents aligned with wave propagation.
Currents synchronize across clients and gently drift vanilla boats, swimming entities, surface foam, and idle Sable ship sublevels. Large waves now also apply horizontal undertow (pull against wave travel while a swell rises 8 blocks ahead) and crest surge (push along wave travel, stronger on higher waves) to swimmers (1.0x) and boats (0.75x), never touching motion.y. Toggles live in the common config (enableWaveSurge, waveSurgeMultiplier 0-2). NeoForge 1.21.1.
The M18 coastal wave contribution was removed after runtime review. A low-shore foam band now moves towards geometrically valid land using the existing foam texture; ambient ocean waves remain unchanged.
Beach foam now uses sparse moving patches with varied lifetimes and smoothly fading edges. Foam opacity and brightness are adjustable through synchronized commands; see docs/notes/M18_runtime_fix.md.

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
- M16 follow-up: surge sampled 8 blocks ahead, MAX_SURGE_SPEED 0.18, crest-height boost, push direction fixed to true wave travel (-windDir): WaveSurgeMath.java, WaveSurgeMathTest.java, PlayerWaveMixin.java, BoatWaveMixin.java
- M18.1-M18.2: coastal investigation, geometry-only shore/wall classification, bounded server preparation and geometry sync, shared additive surface and analytic derivatives, allocation-free near-ring ambient height, boat/Sable activity integration, pure math tests and implementation/QA notes: CoastalWaveMath.java, CoastalWaveField.java, CoastalWaveSyncPayload.java, GerstnerOcean.java, OceanRenderer.java, M18_coastal_waves_findings.md, M18_coastal_waves_implementation.md (compile and full unit suite pass; not verified in game).
- M18.3: near-ring low-shore foam follows the cached coastal distance field from 20 blocks, with stable shoreline-varying dissipation and water-corner clipping: ShoreFoamMath.java, CoastalWaveMath.java, OceanRenderer.java, ShoreFoamMathTest.java, M18_3_manual_qa.md (manual QA pending).
- M18.4: server-side low-shore return impulse for eligible living entities, dropped items and boats, plus submerged idle Sable hull response through its existing global damping force; M17 is tapered over 30..25 blocks as explicitly authorized. The M17/return components are seaward inside 25; macro currents, surge and propulsion remain separate. ReturnCurrentMath.java and ReturnCurrentMathTest.java; M18_manual_qa.md (manual/multiplayer/performance QA pending).
- M18 runtime follow-up: fixed player-near field queue starvation and conservative partial-loaded coverage, made coastal-only waves visible in shallows while retaining geometric enclosure attenuation, increased bounded return strength, and added server/client diagnostic commands and regression tests. Server-side results observed in a separate dev world; see M18_runtime_fix.md for evidence and remaining QA.

## Known problems
- M16 surge/undertow is not verified in game (docs/notes/M16_manual_qa.md checklist not run); strengths and the 8-block range are untuned.
- Last full ./gradlew test (all passing) ran before the direction fix; the fix only changed mixin arguments and was checked with compileJava only. Mixins have no unit tests.
- GEMINI.md does not exist in the repo root (was referenced in the task prompt).
- M18.2 manual gameplay/performance/multiplayer QA is pending. Late geometry packets and preparation backlog can temporarily suppress the coastal contribution; distant 16-block mesh sampling can undersample its wavelength. Existing M1 render cache-miss scans and M14's attenuation-independent whitecaps remain. See docs/notes/M18_coastal_waves_implementation.md for integration adjustments and limits.

## Next step
M18 manual QA

- M17 (M17.1) Coastal wave refraction within 35 blocks of valid land (cluster >= 9) steering swimmers and boats ashore: CoastalRefractionMath.java, CoastalRefractionMathTest.java, OceanEnvironment.java, PlayerWaveMixin.java, BoatWaveMixin.java, SableSeasConfig.java, M17_manual_qa.md (not verified in game; drift strengths 0.005/0.004 untuned)
